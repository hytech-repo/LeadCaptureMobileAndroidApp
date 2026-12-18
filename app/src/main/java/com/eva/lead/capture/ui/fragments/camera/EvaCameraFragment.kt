package com.eva.lead.capture.ui.fragments.camera

/**
 *
 * Created by Laxmi Kant Joshi on 19/08/2025
 *
 * */

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.eva.lead.capture.R
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.data.remote.RetrofitClient
import com.eva.lead.capture.data.repository.AuthRepositoryImpl
import com.eva.lead.capture.databinding.FragmentEvaCameraBinding
import com.eva.lead.capture.domain.model.AttendeeLookupDetail
import com.eva.lead.capture.ui.activities.EventHostActivity
import com.eva.lead.capture.ui.base.BaseFragment
import com.eva.lead.capture.utils.ToastType
import com.eva.lead.capture.utils.getExternalFolderPath
import com.eva.lead.capture.utils.hasInternet
import com.eva.lead.capture.utils.observe
import com.eva.lead.capture.utils.showToast
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [EvaCameraFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class EvaCameraFragment :
    BaseFragment<FragmentEvaCameraBinding, EvaCameraViewModel>(EvaCameraViewModel::class.java) {
    private lateinit var mContext: Context
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var imageCapture: ImageCapture
    private var cameraProvider: ProcessCameraProvider? = null
    private var isFrontCamera = false
    private val scanCooldown = 2500L
    private var mode: String = "manual"

    private val isQrProcessing = AtomicBoolean(false)

    @Volatile
    private var isQrResolved = false
    private var lastFailedQrValue: String? = null
    private var lastFailedScanTime = 0L
    private var pendingScannedQrValue: String? = null
    private var pendingScannedImagePath: String = ""

    private val qrScanner: BarcodeScanner by lazy {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        BarcodeScanning.getClient(options)
    }

    private val eventId by lazy {
        prefManager.get(AppConstants.EVENT_ID, "")
    }

    private val cameraPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        arrayOf(Manifest.permission.CAMERA)
    } else {
        arrayOf(Manifest.permission.CAMERA, Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        this.mContext = context
        this.TAG = "EvaCameraFragment"
    }

    override fun createView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): FragmentEvaCameraBinding {
        return FragmentEvaCameraBinding.inflate(inflater, container, false)
    }

    override fun startWorking(savedInstanceState: Bundle?) {
        this.init()
        this.initListener()
        this.checkCameraPermission()
    }

    override fun onResume() {
        super.onResume()
        (requireActivity() as EventHostActivity).showHideBottomNavBar(false)
    }

    private fun init() {
        cameraExecutor = Executors.newSingleThreadExecutor()
        this.initBundle()
        this.initRepo()
        this.initObserver()
    }

    private fun initBundle() {
        if (arguments != null) {
            mode = arguments!!.getString("mode", "manual")
        }
        binding.captureButton.visibility = if (mode == "qr") View.GONE else View.VISIBLE
    }

    private fun initRepo() {
        val token = prefManager.get(AppConstants.USER_TOKEN, "")
        val authRepository = AuthRepositoryImpl(RetrofitClient.apiService)
        RetrofitClient.setAuthTokenProvider { token }
        viewModel.initRepo(authRepository)
    }

    private fun initObserver() {
        viewModel.apply {
            observe(attendeeLookup) { response ->
                hideProgressDialog()
                val attendee = response?.attendee
                if (attendee != null) {
                    completeAttendeeLookup(attendee)
                } else {
                    markQrScanFailed(pendingScannedQrValue, "Attendee not found")
                }
            }
            observe(failure) { error ->
                if (error.serviceName == "attendee_lookup") {
                    hideProgressDialog()
                    markQrScanFailed(
                        pendingScannedQrValue,
                        error.exception.message ?: "Attendee not found"
                    )
                }
            }
        }
    }

    private fun showLoader() {
        showProgressDialog(false)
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
        binding.captureButton.setOnClickListener {
            captureBusinessCardImage()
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

            imageCapture =
                ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .build()

            try {
                provider.unbindAll()

                if (mode == "qr") {
                    val imageAnalyzer = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { analyzer ->
                            analyzer.setAnalyzer(cameraExecutor) { imageProxy ->
                                processBarcodeImage(imageProxy)
                            }
                        }
                    provider.bindToLifecycle(
                        this, cameraSelector, preview, imageCapture, imageAnalyzer
                    )
                } else {
                    provider.bindToLifecycle(
                        this, cameraSelector, preview, imageCapture
                    )
                }
            } catch (exc: Exception) {
                log.e(TAG, "Use case binding failed: ${exc.message}")
            }

        }, ContextCompat.getMainExecutor(mContext))
    }

    private fun captureBusinessCardImage() {
        showProgressDialog(false)

        val imageFile = mContext.getExternalFolderPath("clicked_image")
        if (!imageFile.exists()) {
            imageFile.mkdirs()
        }

        val fileName = "business_card_${System.currentTimeMillis()}.jpg"
        val outputFile = File(imageFile, fileName)

        val outputFileOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()

        imageCapture.takePicture(
            outputFileOptions,
            ContextCompat.getMainExecutor(requireContext()),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    log.d(TAG, "Image saved successfully: ${outputFile.absolutePath}")
                    processImageFile(outputFile)
                }

                override fun onError(exception: ImageCaptureException) {
                    hideProgressDialog()
                    log.e(TAG, "Image capture failed: ${exception.message}")
                    mContext.showToast("Failed to capture image", ToastType.ERROR)
                }
            }
        )
    }

    private fun loadOrientedBitmap(imageFile: File, maxDimension: Int = 2048): Bitmap {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imageFile.absolutePath, boundsOptions)

        var sampleSize = 1
        while (boundsOptions.outWidth / sampleSize > maxDimension ||
            boundsOptions.outHeight / sampleSize > maxDimension
        ) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath, decodeOptions)
            ?: throw IllegalStateException("Unable to decode captured image")

        val exif = ExifInterface(imageFile.absolutePath)
        val orientation = exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val rotationAngle = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (rotationAngle == 0f) return bitmap

        val rotated = rotateBitmap(bitmap, rotationAngle)
        if (rotated != bitmap) {
            bitmap.recycle()
        }
        return rotated
    }

    fun rotateBitmap(bitmap: Bitmap, angle: Float): Bitmap {
        val matrix = Matrix()
        matrix.postRotate(angle)
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun processImageFile(imageFile: File) {
        try {
            val orientedBitmap = loadOrientedBitmap(imageFile)
            val image = InputImage.fromBitmap(orientedBitmap, 0)

            when (mode) {
                "qr" -> {
                    processQRCodeFromImage(image, imageFile)
                }

                "card" -> {
                    processTextFromImage(image) { textResults ->
                        val results = mutableMapOf<String, Any>()
                        if (textResults.isNotEmpty()) {
                            results["businessCardInfo"] = textResults
                        }
                        handleAllResults(results, imageFile)
                    }
                }

                "manual" -> {
                    hideProgressDialog()
                    val combinedResult = CapturedBusinessCardData(
                        imagePath = imageFile.absolutePath,
                        qrCodes = emptyList(),
                        businessCardInfo = emptyMap(),
                        timestamp = System.currentTimeMillis()
                    )
                    handleCombinedResults(combinedResult)
                }

                else -> {
                    log.e(TAG, "Invalid mode: $mode")
                    hideProgressDialog()
                }
            }

        } catch (e: Exception) {
            hideProgressDialog()
            log.e(TAG, "Error processing image: ${e.message}")
            mContext.showToast("Error processing image", ToastType.ERROR)
        }
    }

    private fun processQRCodeFromImage(image: InputImage, imageFile: File) {
        if (isQrResolved || isQrProcessing.get()) return
        qrScanner.process(image)
            .addOnSuccessListener { barcodes ->
                val rawValue = barcodes.firstNotNullOfOrNull { it.rawValue?.trim()?.takeIf { v -> v.isNotEmpty() } }
                if (rawValue != null && isQrProcessing.compareAndSet(false, true)) {
                    handleDetectedQrCode(rawValue, imageFile.absolutePath)
                } else if (rawValue == null) {
                    hideProgressDialog()
                    mContext.showToast("Qr code not found", ToastType.ERROR)
                }
            }
            .addOnFailureListener { e ->
                hideProgressDialog()
                log.e(TAG, "QR code scanning failed: ${e.message}")
                mContext.showToast("QR code scanning failed", ToastType.ERROR)
            }
    }

    private fun processTextFromImage(image: InputImage, callback: (Map<String, String>) -> Unit) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                if (visionText.text.isNotEmpty()) {
                    val businessCardInfo = extractBusinessCardInfo(visionText.text, visionText)
                    log.d(TAG, "Detected text: ${visionText.text}")
                    callback(businessCardInfo)
                } else {
                    callback(emptyMap())
                }
            }
            .addOnFailureListener { e ->
                log.e(TAG, "Text recognition failed: ${e.message}")
                callback(emptyMap())
            }
    }

    private fun extractBusinessCardInfo(fullText: String, visionText: Text): Map<String, String> {
        val ocrLines = mutableListOf<OcrLine>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val lineText = line.text.trim()
                if (lineText.isEmpty()) continue
                val box = line.boundingBox
                ocrLines.add(
                    OcrLine(
                        text = lineText,
                        top = box?.top ?: 0,
                        left = box?.left ?: 0,
                        height = box?.height() ?: 0,
                        width = box?.width() ?: 0,
                    )
                )
            }
        }
        if (ocrLines.isEmpty() && fullText.isNotBlank()) {
            fullText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEachIndexed { idx, line ->
                ocrLines.add(OcrLine(text = line, top = idx * 10))
            }
        }
        return BusinessCardParser.parse(ocrLines)
    }

    private fun handleAllResults(results: Map<String, Any>, imageFile: File) {
        hideProgressDialog()

        val qrCodes = results["qrCodes"] as? List<String> ?: emptyList()
        val businessCardInfo = results["businessCardInfo"] as? Map<String, String> ?: emptyMap()

        if (qrCodes.isNotEmpty() || businessCardInfo.isNotEmpty()) {
            log.d(TAG, "Processing completed successfully")

            // Create combined result
            val combinedResult = CapturedBusinessCardData(
                imagePath = imageFile.absolutePath,
                qrCodes = qrCodes,
                businessCardInfo = businessCardInfo,
                timestamp = System.currentTimeMillis()
            )

            // Handle the results
            handleCombinedResults(combinedResult)

        } else {
            log.d(TAG, "No QR codes or business card information detected")
            mContext.showToast("No readable details found on card. Please try again.", ToastType.ERROR)
        }
    }

    private fun handleCombinedResults(data: CapturedBusinessCardData) {
        log.d(TAG, "Combined Results:")
        log.d(TAG, "Image saved at: ${data.imagePath}")

        if (data.qrCodes.isNotEmpty()) {
            log.d(TAG, "QR Codes found: ${data.qrCodes}")
        }

        if (data.businessCardInfo.isNotEmpty()) {
            log.d(TAG, "Business Card Info:")
            data.businessCardInfo.forEach { (key, value) ->
                log.d(TAG, "$key: $value")
            }
        }

        // You can now:
        // 1. Save to database with image path
        // 2. Navigate to result screen
        // 3. Show results dialog
        // 4. Pass results back to parent

        navigateToNextScreen(data)

//        print(data)
    }

    private fun handleDetectedQrCode(rawValue: String, imageFilePath: String) {
        val trimmed = rawValue.trim()
        val jsonFields = parseJsonQrObject(trimmed)
        if (jsonFields != null) {
            if (jsonFields.isEmpty()) {
                markQrScanFailed(trimmed, "QR code does not contain any lead fields")
                return
            }
            isQrResolved = true
            cameraProvider?.unbindAll()
            val data = CapturedBusinessCardData(
                imagePath = imageFilePath,
                qrCodes = listOf(trimmed),
                businessCardInfo = jsonFields,
                timestamp = System.currentTimeMillis()
            )
            navigateToNextScreen(data)
            return
        }

        // Plain-text ID: call API_ATTENDEE_LOOKUP
        if (!mContext.hasInternet()) {
            markQrScanFailed(trimmed, "Internet required for attendee lookup")
            return
        }

        pendingScannedQrValue = trimmed
        pendingScannedImagePath = imageFilePath
        showProgressDialog(false)
        viewModel.lookupAttendee(trimmed)
    }

    private fun parseJsonQrObject(rawValue: String): Map<String, String>? {
        if (!rawValue.startsWith("{") || !rawValue.endsWith("}")) return null
        return try {
            val jsonObject = JSONObject(rawValue)
            val result = linkedMapOf<String, String>()
            val keys = jsonObject.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (!jsonObject.isNull(key)) {
                    val value = jsonObject.opt(key)?.toString()?.trim().orEmpty()
                    if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                        result[key] = value
                    }
                }
            }
            result
        } catch (_: Exception) {
            null
        }
    }

    private fun completeAttendeeLookup(attendee: AttendeeLookupDetail) {
        val info = linkedMapOf<String, String>().apply {
            attendee.uniqueId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("unique_id", it) }
            attendee.firstName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("first_name", it) }
            attendee.lastName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("last_name", it) }
            attendee.email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it) }
            attendee.phone?.trim()?.takeIf { it.isNotEmpty() }?.let {
                put("phone", it)
                put("phone_number", it)
            }
            attendee.company?.trim()?.takeIf { it.isNotEmpty() }?.let {
                put("company", it)
                put("company_name", it)
            }
            attendee.jobTitle?.trim()?.takeIf { it.isNotEmpty() }?.let { put("job_title", it) }
            attendee.registrantId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("registrant_id", it) }
            attendee.externalId?.trim()?.takeIf { it.isNotEmpty() }?.let { put("external_id", it) }
        }

        val scannedId = pendingScannedQrValue ?: attendee.uniqueId.orEmpty()
        isQrResolved = true
        cameraProvider?.unbindAll()

        val data = CapturedBusinessCardData(
            imagePath = pendingScannedImagePath,
            qrCodes = if (scannedId.isNotEmpty()) listOf(scannedId) else emptyList(),
            businessCardInfo = info,
            timestamp = System.currentTimeMillis()
        )
        navigateToNextScreen(data)
    }

    private fun markQrScanFailed(qrValue: String?, message: String) {
        lastFailedQrValue = qrValue
        lastFailedScanTime = System.currentTimeMillis()
        isQrProcessing.set(false)
        if (isAdded) {
            mContext.showToast(message, ToastType.ERROR)
        }
    }

    private fun navigateToNextScreen(data: CapturedBusinessCardData) {
        val bundle = Bundle()
        bundle.putParcelable("user_info", data)
        val fragmentResult = requireArguments().getBoolean("send_fragment_result", false)
        if (fragmentResult) {
            parentFragmentManager.setFragmentResult("scan_result", bundle)
            findNavController().popBackStack()
        } else {
            bundle.putString("lead_mode", mode)
            findNavController().navigate(R.id.action_evaCameraFragment_to_evaAddManualLead, bundle)
        }
    }

    @OptIn(ExperimentalGetImage::class)
    private fun processBarcodeImage(imageProxy: ImageProxy) {
        if (isQrResolved || isQrProcessing.get()) {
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
        if (isQrResolved || !isAdded || view == null) return

        val rawValue = barcodes.firstNotNullOfOrNull { barcode ->
            barcode.rawValue?.trim()?.takeIf { it.isNotEmpty() }
        } ?: return

        val now = System.currentTimeMillis()
        if (rawValue == lastFailedQrValue && (now - lastFailedScanTime) < scanCooldown) {
            return
        }

        if (!isQrProcessing.compareAndSet(false, true)) {
            return
        }

        log.d(TAG, "detected QrCode: $rawValue")
        handleDetectedQrCode(rawValue, "")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        runCatching { qrScanner.close() }
        cameraExecutor.shutdown()
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment EvaCameraFragment.
         */
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            EvaCameraFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}