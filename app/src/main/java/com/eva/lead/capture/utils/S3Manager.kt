package com.eva.lead.capture.utils

import android.content.Context
import android.util.Base64
import com.amazonaws.auth.BasicAWSCredentials
import com.amazonaws.mobileconnectors.s3.transferutility.TransferListener
import com.amazonaws.mobileconnectors.s3.transferutility.TransferState
import com.amazonaws.mobileconnectors.s3.transferutility.TransferUtility
import com.amazonaws.regions.Region
import com.amazonaws.services.s3.AmazonS3Client
import com.eva.lead.capture.domain.model.S3ConfigModel
import com.eva.lead.capture.domain.model.S3StoragePath
import java.io.File
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class S3Manager private constructor(val context: Context) {
    private var bucketName: String? = null
    private var regionName: String? = null
    private var accessKey: String? = null
    private var secretKey: String? = null
    private var cloudUrl: String? = null
    private var s3Path: S3StoragePath? = null
    private lateinit var s3Client: AmazonS3Client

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
                    if (state == TransferState.COMPLETED) {
                        val fileUrl = "$cloudUrl$key"
                        onResult(true, fileUrl)
                    }
                    if (state == TransferState.FAILED) {
                        onResult(false, "uploading failed")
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

    fun getS3StoragePath(): S3StoragePath {
        return s3Path!!
    }

    companion object {
        private var instance: S3Manager? = null

        fun getInstance(context: Context): S3Manager {
            if (instance == null) {
                instance = S3Manager(context)
            }
            return instance!!
        }
    }
}