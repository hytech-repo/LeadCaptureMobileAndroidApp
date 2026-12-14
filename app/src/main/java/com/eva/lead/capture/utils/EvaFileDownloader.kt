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
    private val maxParallelDownloads: Int = 3 // Limit parallel downloads (useful for future bulk downloads)
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = unsafeOkHttpClient()

    fun downloadFile(
        fileUrl: String,
        folderName: String,
        fileName: String,
        onError: ((Throwable) -> Unit)? = null,
        onComplete: ((File) -> Unit)? = null
    ) {
        val folder = context.getExternalFolderPath(folderName)
        downloadFile(fileUrl, folder, fileName, onError, onComplete)
    }

    fun downloadFile(
        fileUrl: String,
        folder: File,
        fileName: String,
        onError: ((Throwable) -> Unit)? = null,
        onComplete: ((File) -> Unit)? = null
    ) {
        scope.launch {
            try {
                if (!folder.exists()) folder.mkdirs()

                val file = File(folder, fileName)
                if (file.exists()) {
                    withContext(Dispatchers.Main) { onComplete?.invoke(file) }
                    return@launch
                }

                val request = Request.Builder()
                    .url(fileUrl)
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw Exception("HTTP ${response.code}")
                    }

                    response.body?.byteStream()?.use { input ->
                        FileOutputStream(file).use { output ->
                            input.copyTo(output)
                        }
                    }
                }

                withContext(Dispatchers.Main) { onComplete?.invoke(file) }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { onError?.invoke(e) }
            }
        }
    }

    private fun unsafeOkHttpClient(): OkHttpClient {
        val trustAllCerts = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            }
        )

        val sslContext = SSLContext.getInstance("SSL")
        sslContext.init(null, trustAllCerts, SecureRandom())

        return OkHttpClient.Builder()
            .sslSocketFactory(
                sslContext.socketFactory,
                trustAllCerts[0] as X509TrustManager
            )
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    // Cancel the current download task
    fun cancel() {
        scope.cancel()
    }

}