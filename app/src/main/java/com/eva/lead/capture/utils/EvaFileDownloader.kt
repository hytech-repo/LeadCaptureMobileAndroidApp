package com.eva.lead.capture.utils

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class EvaFileDownloader(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = unsafeOkHttpClient()

    // Async: runs download on background thread and delivers result on Main thread
    fun downloadFile(
        fileUrl: String,
        folderName: String,
        fileName: String,
        onError: ((Throwable) -> Unit)? = null,
        onComplete: ((File) -> Unit)? = null,
    ) {
        val folder = context.getExternalFolderPath(folderName)
        downloadFile(fileUrl, folder, fileName, onError, onComplete)
    }

    fun downloadFile(
        fileUrl: String,
        folder: File,
        fileName: String,
        onError: ((Throwable) -> Unit)? = null,
        onComplete: ((File) -> Unit)? = null,
    ) {
        scope.launch {
            try {
                val file = performDownload(fileUrl, folder, fileName)
                withContext(Dispatchers.Main) { onComplete?.invoke(file) }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { onError?.invoke(e) }
            }
        }
    }

    // Sync (suspend): runs network/file I/O on IO dispatcher and returns on caller's context
    suspend fun downloadFileSync(
        fileUrl: String,
        folderName: String,
        fileName: String,
    ): File? {
        val folder = context.getExternalFolderPath(folderName)
        return downloadFileSync(fileUrl, folder, fileName)
    }

    suspend fun downloadFileSync(
        fileUrl: String,
        folder: File,
        fileName: String,
    ): File? = withContext(Dispatchers.IO) {
        try {
            performDownload(fileUrl, folder, fileName)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun performDownload(fileUrl: String, folder: File, fileName: String): File {
        if (!folder.exists()) folder.mkdirs()

        val targetFile = File(folder, fileName)
        if (targetFile.exists()) return targetFile

        val request = Request.Builder().url(fileUrl).get().build()
        saveResponseToFile(request, targetFile)
        return targetFile
    }

    private fun saveResponseToFile(request: Request, targetFile: File) {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            response.body?.byteStream()?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }
        }
    }

    private fun unsafeOkHttpClient(): OkHttpClient {
        val trustManager = buildTrustAllManager()
        val sslContext = SSLContext.getInstance("SSL").apply {
            init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    private fun buildTrustAllManager(): X509TrustManager {
        return object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
    }

    fun cancel() {
        scope.cancel()
    }
}
