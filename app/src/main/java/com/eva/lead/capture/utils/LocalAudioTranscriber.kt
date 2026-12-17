package com.eva.lead.capture.utils

import android.content.Context
import android.content.res.AssetManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipInputStream

object LocalAudioTranscriber {

    private const val TARGET_SAMPLE_RATE = 16_000
    private const val ASSET_MODEL_DIR = "model-en-us"
    private const val LOCAL_MODEL_DIR = "vosk-model"
    private const val MODEL_DOWNLOAD_URL =
        "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
    private const val CODEC_TIMEOUT_US = 10_000L

    private val preloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val modelMutex = Mutex()

    @Volatile
    private var cachedModel: Model? = null

    sealed interface Result {
        data class Success(val transcript: String, val summary: String) : Result
        data class Error(val message: String) : Result
    }

    fun preloadModelInBackground(context: Context) {
        val appContext = context.applicationContext
        preloadScope.launch {
            getOrLoadModel(appContext, onStatus = null)
        }
    }

    suspend fun transcribe(
        context: Context,
        audioFile: File,
        onStatus: ((String) -> Unit)? = null,
    ): Result = withContext(Dispatchers.IO) {
        if (!audioFile.exists()) {
            return@withContext Result.Error("Audio file not found")
        }

        val appContext = context.applicationContext
        val model = getOrLoadModel(appContext, onStatus)
            ?: return@withContext Result.Error(
                if (appContext.hasInternet()) {
                    "Failed to download offline speech model. Please try again."
                } else {
                    "Internet required once to download the offline speech model (~40 MB)."
                }
            )

        emitStatus(onStatus, "Transcribing audio...")
        return@withContext runCatching {
            val transcript = recognizeAudioFile(model, audioFile)
            val summary = buildLocalSummary(transcript)
            Result.Success(transcript = transcript, summary = summary)
        }.getOrElse { error ->
            Result.Error(error.message ?: "Failed to transcribe audio")
        }
    }

    private suspend fun emitStatus(onStatus: ((String) -> Unit)?, message: String) {
        if (onStatus == null) return
        withContext(Dispatchers.Main) {
            onStatus(message)
        }
    }

    private suspend fun getOrLoadModel(
        context: Context,
        onStatus: ((String) -> Unit)?,
    ): Model? = modelMutex.withLock {
        cachedModel?.let { return@withLock it }

        val existingDir = resolveExistingModelDirectory(context)
        if (existingDir != null) {
            return@withLock runCatching {
                Model(existingDir.absolutePath).also { cachedModel = it }
            }.getOrNull()
        }

        if (!context.hasInternet()) return@withLock null

        emitStatus(onStatus, "Downloading offline speech model (~40 MB)...")
        val downloadedDir = downloadAndUnpackModel(context, onStatus) ?: return@withLock null
        return@withLock runCatching {
            Model(downloadedDir.absolutePath).also { cachedModel = it }
        }.getOrNull()
    }

    private fun resolveExistingModelDirectory(context: Context): File? {
        val internalDir = File(context.filesDir, LOCAL_MODEL_DIR)
        if (isModelValid(internalDir)) return internalDir

        val externalDir = File(context.getExternalFilesDir(null), LOCAL_MODEL_DIR)
        if (isModelValid(externalDir)) return externalDir

        val assetEntries = runCatching { context.assets.list(ASSET_MODEL_DIR) }.getOrNull()
        if (!assetEntries.isNullOrEmpty()) {
            internalDir.deleteRecursively()
            copyAssetFolder(context.assets, ASSET_MODEL_DIR, internalDir)
            if (isModelValid(internalDir)) return internalDir
        }
        return null
    }

    private suspend fun downloadAndUnpackModel(
        context: Context,
        onStatus: ((String) -> Unit)?,
    ): File? {
        val zipFile = File(context.cacheDir, "vosk-model-download.zip")
        val tempDir = File(context.filesDir, "${LOCAL_MODEL_DIR}_tmp")
        val targetDir = File(context.filesDir, LOCAL_MODEL_DIR)

        return try {
            tempDir.deleteRecursively()
            zipFile.delete()

            downloadFile(MODEL_DOWNLOAD_URL, zipFile)
            emitStatus(onStatus, "Preparing offline speech model...")
            unzipFile(zipFile, tempDir)

            val extractedModelRoot = findValidModelRoot(tempDir) ?: return null
            targetDir.deleteRecursively()
            if (!extractedModelRoot.renameTo(targetDir)) {
                extractedModelRoot.copyRecursively(targetDir, overwrite = true)
            }
            targetDir.takeIf { isModelValid(it) }
        } catch (_: Exception) {
            targetDir.deleteRecursively()
            null
        } finally {
            zipFile.delete()
            tempDir.deleteRecursively()
        }
    }

    private fun downloadFile(urlString: String, destFile: File) {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 30_000
            readTimeout = 60_000
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${connection.responseCode}")
            }
            connection.inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun unzipFile(zipFile: File, destDir: File) {
        destDir.mkdirs()
        val canonicalDestPath = destDir.canonicalPath
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val outFile = File(destDir, entry.name)
                if (!outFile.canonicalPath.startsWith(canonicalDestPath)) {
                    throw SecurityException("Invalid zip entry path: ${entry.name}")
                }
                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { output ->
                        zis.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun findValidModelRoot(dir: File): File? {
        if (isModelValid(dir)) return dir
        val subDirs = dir.listFiles()?.filter { it.isDirectory }.orEmpty()
        return subDirs.firstOrNull { isModelValid(it) }
    }

    private fun isModelValid(dir: File): Boolean {
        return dir.exists() && dir.isDirectory && (
            File(dir, "am/final.mdl").exists() ||
                File(dir, "conf/model.conf").exists() ||
                File(dir, "final.mdl").exists()
            )
    }

    private fun copyAssetFolder(assets: AssetManager, assetPath: String, destDir: File) {
        val children = assets.list(assetPath).orEmpty()
        if (children.isEmpty()) {
            destDir.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                FileOutputStream(destDir).use { output -> input.copyTo(output) }
            }
            return
        }
        destDir.mkdirs()
        for (child in children) {
            copyAssetFolder(assets, "$assetPath/$child", File(destDir, child))
        }
    }

    private fun recognizeAudioFile(model: Model, audioFile: File): String {
        val segments = mutableListOf<String>()
        Recognizer(model, TARGET_SAMPLE_RATE.toFloat()).use { recognizer ->
            decodeToMono16kHzPcm(audioFile) { pcmBytes, length ->
                if (recognizer.acceptWaveForm(pcmBytes, length)) {
                    extractText(recognizer.result)?.let(segments::add)
                }
            }
            extractText(recognizer.finalResult)?.let(segments::add)
        }
        return segments.joinToString(" ").trim()
    }

    private fun extractText(voskJson: String?): String? {
        if (voskJson.isNullOrBlank()) return null
        return runCatching {
            JSONObject(voskJson).optString("text").trim().ifBlank { null }
        }.getOrNull()
    }

    private fun decodeToMono16kHzPcm(
        audioFile: File,
        onPcmChunk: (ByteArray, Int) -> Unit,
    ) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(audioFile.absolutePath)
            val audioTrackIndex = findAudioTrackIndex(extractor)
                ?: throw IllegalStateException("No audio track found in file")
            extractor.selectTrack(audioTrackIndex)

            val inputFormat = extractor.getTrackFormat(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Missing audio MIME type")

            var sampleRate = inputFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, TARGET_SAMPLE_RATE)
            var channelCount = inputFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1)

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false

            while (!sawOutputEos) {
                if (!sawInputEos) {
                    sawInputEos = feedInputBuffer(extractor, codec)
                }
                val status = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                when {
                    status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = codec.outputFormat
                        sampleRate = outFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                        channelCount = outFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channelCount)
                    }
                    status >= 0 -> {
                        val outBuffer = codec.getOutputBuffer(status)
                        if (outBuffer != null && bufferInfo.size > 0) {
                            processPcmBuffer(outBuffer, bufferInfo, sampleRate, channelCount, onPcmChunk)
                        }
                        codec.releaseOutputBuffer(status, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                    }
                }
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun feedInputBuffer(extractor: MediaExtractor, codec: MediaCodec): Boolean {
        val inputIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
        if (inputIndex < 0) return false
        val inputBuffer = codec.getInputBuffer(inputIndex) ?: return false
        val sampleSize = extractor.readSampleData(inputBuffer, 0)
        return if (sampleSize < 0) {
            codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            true
        } else {
            codec.queueInputBuffer(inputIndex, 0, sampleSize, extractor.sampleTime, 0)
            extractor.advance()
            false
        }
    }

    private fun processPcmBuffer(
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo,
        sampleRate: Int,
        channelCount: Int,
        onPcmChunk: (ByteArray, Int) -> Unit,
    ) {
        buffer.position(info.offset)
        buffer.limit(info.offset + info.size)
        buffer.order(ByteOrder.LITTLE_ENDIAN)

        val totalShorts = info.size / 2
        if (totalShorts <= 0) return

        val rawShorts = ShortArray(totalShorts)
        buffer.asShortBuffer().get(rawShorts)

        val monoShorts = downmixToMono(rawShorts, channelCount)
        val resampled = resampleTo16k(monoShorts, sampleRate)
        if (resampled.isEmpty()) return

        val pcmBytes = ByteArray(resampled.size * 2)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(resampled)
        onPcmChunk(pcmBytes, pcmBytes.size)
    }

    private fun downmixToMono(samples: ShortArray, channelCount: Int): ShortArray {
        if (channelCount <= 1) return samples
        val frameCount = samples.size / channelCount
        val mono = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            var sum = 0
            val base = i * channelCount
            for (ch in 0 until channelCount) {
                sum += samples[base + ch]
            }
            mono[i] = (sum / channelCount).toShort()
        }
        return mono
    }

    private fun resampleTo16k(input: ShortArray, inputRate: Int): ShortArray {
        if (inputRate == TARGET_SAMPLE_RATE || input.isEmpty()) return input
        val ratio = inputRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
        val outLength = (input.size / ratio).toInt().coerceAtLeast(1)
        val output = ShortArray(outLength)
        for (i in 0 until outLength) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - idx0
            val sample = input[idx0] + (input[idx1] - input[idx0]) * frac
            output[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return output
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return null
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int {
        return if (containsKey(key)) getInteger(key) else default
    }

    fun buildLocalSummary(transcript: String): String {
        val cleaned = transcript.trim()
        if (cleaned.isEmpty()) return ""
        val words = cleaned.split(Regex("\\s+"))
        return if (words.size <= 35) {
            cleaned
        } else {
            "${words.take(35).joinToString(" ")}..."
        }
    }
}
