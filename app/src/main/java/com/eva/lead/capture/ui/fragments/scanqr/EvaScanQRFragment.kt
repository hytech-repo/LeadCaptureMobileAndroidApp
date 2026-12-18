package com.eva.lead.capture.ui.fragments.scanqr

import android.Manifest
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.findNavController
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.databinding.FragmentEvaScanQrBinding
import com.eva.lead.capture.domain.model.LicenseVerificationData
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.handleFailure
import com.eva.lead.capture.utils.hasInternet
import com.eva.lead.capture.utils.observe
import com.eva.lead.capture.utils.showToast
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class EvaScanQRFragment :
    BaseFragment<FragmentEvaScanQrBinding, EvaScanQRViewModel>(EvaScanQRViewModel::class.java) {

    private lateinit var mContext: Context
    private lateinit var cameraExecutor: ExecutorService
    private var cameraProvider: ProcessCameraProvider? = null
    private var isFrontCamera = false
    private val scanCooldown = 2500L
    private val barcodePattern = Regex(AppConstants.BARCODE_REGEX)

    private val isVerifying = AtomicBoolean(false)

    @Volatile
    private var isVerified = false
    private var lastAttemptedQr: String? = null
    private var lastFailedTime = 0L
    private var pendingQrValue: String? = null

    private val qrScanner: BarcodeScanner by lazy {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    private val cameraPermissions = arrayOf(Manifest.permission.CAMERA)

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "EvaScanQRFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): FragmentEvaScanQrBinding {
        return FragmentEvaScanQrBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.init()
        this.initListener()
        this.checkCameraPermission()
    }

    private fun init() {
        cameraExecutor = Executors.newSingleThreadExecutor()
        this.initRepo()
        this.initObserver()
    }

    private fun initRepo() {
        val repository = AuthRepositoryImpl(RetrofitClient.apiService)
        viewModel.initRepository(repository)
    }

    private fun initObserver() {
        viewModel.apply {
            observe(loading) { showLoader(it) }
            observe(login) { handleUserLogin(it) }
            observe(failure) {
                lastAttemptedQr = pendingQrValue
                lastFailedTime = System.currentTimeMillis()
                isVerifying.set(false)
                handleFailure(it.exception)
            }
        }
    }

    private fun initListener() {
        binding.ivCameraIcon.setOnClickListener {
            isFrontCamera = !isFrontCamera
            val cameraSelector = if (isFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            startCamera(cameraSelector)
        }

        binding.ivCancel.setOnClickListener {
            findNavController().popBackStack()
        }
    }

    private fun checkCameraPermission() {
        if (!hasPermission(cameraPermissions)) {
            requestPermission(cameraPermissions, 10011)
        } else {
            this.startCamera(CameraSelector.DEFAULT_BACK_CAMERA)
        }
    }

    override fun onPermissionResult(permission: Map<String, Boolean>, requestCode: Int) {
        if (requestCode == 10011) {
            if (permission[Manifest.permission.CAMERA] == true) {
                this.startCamera(CameraSelector.DEFAULT_BACK_CAMERA)
            }
        }
    }

    private fun showLoader(show: Boolean) {
        if (show) showProgressDialog(false) else hideProgressDialog()
    }

    private fun handleUserLogin(response: LicenseVerificationData) {
        isVerified = true
        cameraProvider?.unbindAll()
        hideProgressDialog()
        val bundle = Bundle().apply {
            putParcelable("license_detail", response)
        }
        findNavController().navigate(R.id.action_evaScanQRFragment_to_eventActivationFragment, bundle)
    }

    private fun startCamera(cameraSelector: CameraSelector) {
        log.d(TAG, "starting camera isFrontCamera: $isFrontCamera")
        val cameraProviderFuture = ProcessCameraProvider.getInstance(mContext)
        cameraProviderFuture.addListener({
            if (!isAdded || view == null) return@addListener
            val provider: ProcessCameraProvider = cameraProviderFuture.get()
            cameraProvider = provider

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = binding.previewView.surfaceProvider
            }

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analyzer ->
                    analyzer.setAnalyzer(cameraExecutor) { imageProxy ->
                        processBarcodeImage(imageProxy)
                    }
                }

            try {
                provider.unbindAll()
                provider.bindToLifecycle(
                    this, cameraSelector, preview, imageAnalyzer
                )
            } catch (exc: Exception) {
                log.e(TAG, "Use case binding failed: ${exc.message}")
            }

        }, ContextCompat.getMainExecutor(mContext))
    }

    @OptIn(ExperimentalGetImage::class)
    private fun processBarcodeImage(imageProxy: ImageProxy) {
        if (isVerified || isVerifying.get()) {
            imageProxy.close()
            return
        }
        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            qrScanner.process(image)
                .addOnSuccessListener { barcodes ->
                    if (!barcodes.isNullOrEmpty()) {
                        processBarcode(barcodes)
                    }
                }
                .addOnFailureListener { e ->
                    log.e(TAG, "Barcode scanning failed: ${e.message}")
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        } else {
            imageProxy.close()
        }
    }

    private fun processBarcode(barcodes: MutableList<Barcode>) {
        if (isVerified || !isAdded || view == null) return

        val value = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf { v -> v.isNotEmpty() } }
            ?: return

        val now = System.currentTimeMillis()
        if (value == lastAttemptedQr && (now - lastFailedTime) < scanCooldown) {
            return
        }

        if (!barcodePattern.matches(value)) {
            lastAttemptedQr = value
            lastFailedTime = now
            mContext.showToast("Invalid QR code", ToastType.ERROR)
            return
        }

        if (!mContext.hasInternet()) {
            lastAttemptedQr = value
            lastFailedTime = now
            mContext.showToast(R.string.internet_not_available, ToastType.ERROR)
            return
        }

        if (!isVerifying.compareAndSet(false, true)) {
            return
        }

        log.d(TAG, "detected QrCode: $value")
        pendingQrValue = value
        viewModel.verifyLicenseCode(value)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        runCatching { qrScanner.close() }
        cameraExecutor.shutdown()
    }

    companion object {
        fun newInstance() = EvaScanQRFragment()
    }
}
