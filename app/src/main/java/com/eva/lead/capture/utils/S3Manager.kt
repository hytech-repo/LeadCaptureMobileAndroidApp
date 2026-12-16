package com.eva.lead.capture.utils

import android.content.Context
import android.util.Base64
import com.amazonaws.auth.BasicAWSCredentials
import com.amazonaws.mobileconnectors.s3.transferutility.TransferListener
import com.amazonaws.mobileconnectors.s3.transferutility.TransferState
import com.amazonaws.mobileconnectors.s3.transferutility.TransferUtility
import com.amazonaws.regions.Region
import com.amazonaws.services.s3.AmazonS3Client
import com.eva.lead.capture.domain.model.CredS3Response
import com.eva.lead.capture.domain.model.S3ConfigModel
import com.eva.lead.capture.domain.model.S3StoragePath
import com.google.gson.Gson
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.resume

class S3Manager private constructor(val context: Context) {
    private var bucketName: String? = null
    private var regionName: String? = null
    private var accessKey: String? = null
    private var secretKey: String? = null
    private var cloudUrl: String? = null
    private var s3Path: S3StoragePath? = null
    private lateinit var s3Client: AmazonS3Client

    fun isConfigured(): Boolean = ::s3Client.isInitialized && s3Path != null && !bucketName.isNullOrBlank()

    fun configureFromResponse(response: CredS3Response, userToken: String): Boolean {
        if (response.data.isBlank() || userToken.isBlank()) return false
        return runCatching {
            val decrypted = decryptS3Data(response.data, userToken)
            val config = Gson().fromJson(decrypted, S3ConfigModel::class.java) ?: return false
            configure(config, response.paths)
            true
        }.getOrDefault(false)
    }

    fun configure(config: S3ConfigModel, path: S3StoragePath?) {
        accessKey = config.key
        secretKey = config.secret
        regionName = config.region
        bucketName = config.bucket
        cloudUrl = config.cloudFrontUrl
        this.s3Path = path

        val credentialsProvider = BasicAWSCredentials(accessKey, secretKey)
        s3Client = AmazonS3Client(credentialsProvider, Region.getRegion(regionName))
    }

    fun decryptS3Data(data: String, userToken: String): String {
        val keyBytes = MessageDigest.getInstance("SHA-256")
            .digest(userToken.toByteArray(Charsets.UTF_8))
        val fullBytes = Base64.decode(data, Base64.DEFAULT)

        val iv = fullBytes.copyOfRange(0, 16)
        val cipherBytes = fullBytes.copyOfRange(16, fullBytes.size)

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")

        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            IvParameterSpec(iv)
        )
        val decrypted = cipher.doFinal(cipherBytes)
        return String(decrypted, Charsets.UTF_8)
    }

    suspend fun uploadFileSync(file: File, key: String): String? {
        if (!isConfigured() || !file.exists()) return null
        return suspendCancellableCoroutine { continuation ->
            val resumed = AtomicBoolean(false)
            uploadFileToS3(
                file = file,
                key = key,
                onResult = { success, url ->
                    if (resumed.compareAndSet(false, true) && continuation.isActive) {
                        continuation.resume(if (success) url else null)
                    }
                },
                onProgress = {}
            )
        }
    }

    fun uploadFileToS3(
        file: File,
        key: String,
        onResult: (Boolean, String?) -> Unit,
        onProgress: (Int) -> Unit
    ) {
        try {
            val transferUtility = TransferUtility.builder()
                .context(context)
                .s3Client(s3Client)
                .build()

            val uploadObserver = transferUtility.upload(bucketName, key, file)

            uploadObserver.setTransferListener(object : TransferListener {
                override fun onStateChanged(
                    id: Int,
                    state: TransferState?
                ) {
                    when (state) {
                        TransferState.COMPLETED -> onResult(true, buildFileUrl(key))
                        TransferState.FAILED, TransferState.CANCELED -> onResult(false, "uploading failed")
                        else -> Unit
                    }
                }

                override fun onProgressChanged(
                    id: Int,
                    bytesCurrent: Long,
                    bytesTotal: Long
                ) {
                    if (bytesTotal > 0) {
                        val percent =
                            ((bytesCurrent.toDouble() / bytesTotal.toDouble()) * 100).toInt()
                        onProgress(percent)
                    }
                }

                override fun onError(id: Int, ex: Exception?) {
                    onResult(false, ex?.message)
                }
            })
        } catch (et: Exception) {
            onResult(false, et.message)
        }
    }

    private fun buildFileUrl(key: String): String {
        val base = cloudUrl?.trimEnd('/').orEmpty()
        val cleanKey = key.trimStart('/')
        return if (base.isEmpty()) cleanKey else "$base/$cleanKey"
    }

    fun getS3StoragePath(): S3StoragePath? {
        return s3Path
    }

    companion object {
        @Volatile
        private var instance: S3Manager? = null

        fun getInstance(context: Context): S3Manager {
            return instance ?: synchronized(this) {
                instance ?: S3Manager(context.applicationContext).also { instance = it }
            }
        }
    }
}