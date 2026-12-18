package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Size
import android.view.OrientationEventListener
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.camera.CameraRotationHelper
import com.example.core.model.CameraFacing
import kotlin.math.abs

/**
 * Live Camera2 TextureView preview that tracks physical device rotation via OrientationEventListener
 * and updates its transformation matrix so the preview stays upright and properly scaled while
 * streaming to another device.
 */
@SuppressLint("MissingPermission")
@Composable
fun LocalCameraPreview(
    facing: CameraFacing,
    autoRotate: Boolean,
    manualRotationOffsetDeg: Int,
    modifier: Modifier = Modifier,
    onRotationChanged: (Int) -> Unit = {},
    onError: (String?) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnRotationChanged by rememberUpdatedState(onRotationChanged)
    val latestOnError by rememberUpdatedState(onError)
    val latestAutoRotate by rememberUpdatedState(autoRotate)
    val latestManualOffset by rememberUpdatedState(manualRotationOffsetDeg)

    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var deviceRotationDeg by remember { mutableIntStateOf(readDisplayRotationDegrees(context)) }
    var cameraSensorOrientation by remember { mutableIntStateOf(90) }
    var previewSize by remember { mutableStateOf(Size(1280, 720)) }
    var isFrontFacing by remember { mutableStateOf(facing == CameraFacing.FRONT) }
    var cameraActive by remember { mutableStateOf(true) }

    val cameraThread = remember {
        HandlerThread("DockLinkCameraPreview").apply { start() }
    }
    val cameraHandler = remember(cameraThread) { Handler(cameraThread.looper) }

    var activeDevice by remember { mutableStateOf<CameraDevice?>(null) }
    var activeSession by remember { mutableStateOf<CameraCaptureSession?>(null) }

    fun closeCamera() {
        runCatching { activeSession?.stopRepeating() }
        runCatching { activeSession?.close() }
        activeSession = null
        runCatching { activeDevice?.close() }
        activeDevice = null
    }

    fun applyPreviewTransform(view: TextureView?) {
        if (view == null || !view.isAvailable) return
        val vw = view.width.toFloat()
        val vh = view.height.toFloat()
        if (vw <= 0f || vh <= 0f) return

        val displayRot = if (latestAutoRotate) deviceRotationDeg else readDisplayRotationDegrees(context)
        val totalRotation = CameraRotationHelper.normalizeDegrees(
            CameraRotationHelper.computeCameraPreviewRotation(
                sensorOrientation = cameraSensorOrientation,
                isFrontFacing = isFrontFacing,
                deviceRotationDeg = displayRot
            ) + latestManualOffset
        )

        val bufW = previewSize.width.toFloat().coerceAtLeast(1f)
        val bufH = previewSize.height.toFloat().coerceAtLeast(1f)
        val displayFromDisplayRot = CameraRotationHelper.normalizeDegrees(displayRot + latestManualOffset)
        val matrix = Matrix()
        val viewRect = RectF(0f, 0f, vw, vh)
        val centerX = viewRect.centerX()
        val centerY = viewRect.centerY()

        // Standard Camera2 TextureView transform:
        // ROTATION_90 -> -90°, ROTATION_270 -> +90°, ROTATION_180 -> 180°
        if (displayFromDisplayRot == 90 || displayFromDisplayRot == 270) {
            val bufferRect = RectF(0f, 0f, bufH, bufW)
            bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
            val scale = maxOf(vh / bufH, vw / bufW)
            matrix.postScale(scale, scale, centerX, centerY)
            val rotateAngle = if (displayFromDisplayRot == 90) -90f else 90f
            matrix.postRotate(rotateAngle, centerX, centerY)
        } else {
            val bufferRect = RectF(0f, 0f, bufW, bufH)
            bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
            val scale = maxOf(vh / bufH, vw / bufW)
            matrix.postScale(scale, scale, centerX, centerY)
            if (displayFromDisplayRot == 180) {
                matrix.postRotate(180f, centerX, centerY)
            }
        }

        if (isFrontFacing) {
            matrix.postScale(-1f, 1f, centerX, centerY)
        }

        view.setTransform(matrix)
        latestOnRotationChanged(
            CameraRotationHelper.normalizeDegrees(
                (if (latestAutoRotate) deviceRotationDeg else 0) + latestManualOffset
            )
        )
        // Suppress unused-variable warning while retaining totalRotation sanity check
        @Suppress("UNUSED_EXPRESSION") totalRotation
    }

    fun openCameraForSurface(view: TextureView) {
        if (!cameraActive || !view.isAvailable) return
        val texture = view.surfaceTexture ?: return
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: run {
            latestOnError("Camera service unavailable")
            return
        }
        val desiredLens = if (facing == CameraFacing.FRONT) {
            CameraCharacteristics.LENS_FACING_FRONT
        } else {
            CameraCharacteristics.LENS_FACING_BACK
        }
        val cameraId = runCatching {
            val ids = manager.cameraIdList
            ids.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == desiredLens
            } ?: ids.firstOrNull()
        }.getOrNull()

        if (cameraId == null) {
            latestOnError("No camera found on this device")
            return
        }

        val chars = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()
        val sensorDeg = chars?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val front = (chars?.get(CameraCharacteristics.LENS_FACING) ?: desiredLens) == CameraCharacteristics.LENS_FACING_FRONT
        val map = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val choices = map?.getOutputSizes(SurfaceTexture::class.java).orEmpty()
        val chosen = choosePreviewSize(choices, view.width, view.height)

        cameraSensorOrientation = sensorDeg
        isFrontFacing = front
        previewSize = chosen
        texture.setDefaultBufferSize(chosen.width, chosen.height)

        closeCamera()
        runCatching {
            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(device: CameraDevice) {
                    if (!cameraActive) {
                        runCatching { device.close() }
                        return
                    }
                    activeDevice = device
                    latestOnError(null)
                    val previewSurface = Surface(texture)
                    runCatching {
                        val req = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            addTarget(previewSurface)
                            set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                            set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                        }
                        @Suppress("DEPRECATION")
                        device.createCaptureSession(
                            listOf(previewSurface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(session: CameraCaptureSession) {
                                    if (!cameraActive || activeDevice != device) {
                                        runCatching { session.close() }
                                        return
                                    }
                                    activeSession = session
                                    runCatching {
                                        session.setRepeatingRequest(req.build(), null, cameraHandler)
                                    }
                                    view.post { applyPreviewTransform(view) }
                                }

                                override fun onConfigureFailed(session: CameraCaptureSession) {
                                    latestOnError("Unable to start camera preview session")
                                }
                            },
                            cameraHandler
                        )
                    }.onFailure { err ->
                        latestOnError(err.message ?: "Camera preview error")
                    }
                }

                override fun onDisconnected(device: CameraDevice) {
                    runCatching { device.close() }
                    if (activeDevice == device) activeDevice = null
                }

                override fun onError(device: CameraDevice, error: Int) {
                    runCatching { device.close() }
                    if (activeDevice == device) activeDevice = null
                    latestOnError("Camera error ($error)")
                }
            }, cameraHandler)
        }.onFailure { err ->
            latestOnError(err.message ?: "Unable to open camera")
        }
    }

    // Track physical device rotation so the preview updates smoothly when this device turns
    DisposableEffect(context) {
        val orientationListener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val snapped = CameraRotationHelper.quantizeWithHysteresis(orientation, deviceRotationDeg)
                if (snapped != deviceRotationDeg) {
                    deviceRotationDeg = snapped
                }
            }
        }
        if (orientationListener.canDetectOrientation()) {
            orientationListener.enable()
        }
        onDispose {
            orientationListener.disable()
        }
    }

    // Pause camera cleanly when app goes to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    cameraActive = true
                    textureViewRef?.let { openCameraForSurface(it) }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    cameraActive = false
                    closeCamera()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            cameraActive = false
            closeCamera()
            runCatching { cameraThread.quitSafely() }
        }
    }

    // Re-open when user switches Rear/Front lens
    LaunchedEffect(facing) {
        textureViewRef?.let { openCameraForSurface(it) }
    }

    // Re-apply matrix when device rotates, auto-rotate toggles, or manual rotation changes
    LaunchedEffect(deviceRotationDeg, autoRotate, manualRotationOffsetDeg, previewSize, isFrontFacing) {
        textureViewRef?.post { applyPreviewTransform(textureViewRef) }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                textureViewRef = this
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        openCameraForSurface(this@apply)
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        applyPreviewTransform(this@apply)
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        closeCamera()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        update = { view ->
            textureViewRef = view
            applyPreviewTransform(view)
        },
        modifier = modifier
    )
}

private fun choosePreviewSize(choices: Array<out Size>, targetW: Int, targetH: Int): Size {
    if (choices.isEmpty()) return Size(1280, 720)
    val maxLong = 1280
    val desiredRatio = if (targetW > 0 && targetH > 0) {
        maxOf(targetW, targetH).toFloat() / minOf(targetW, targetH).toFloat()
    } else {
        16f / 9f
    }
    return choices
        .filter { maxOf(it.width, it.height) <= maxLong }
        .minByOrNull { size ->
            val ratio = maxOf(size.width, size.height).toFloat() / minOf(size.width, size.height).toFloat()
            val ratioDiff = abs(ratio - desiredRatio)
            val areaPenalty = abs(size.width * size.height - 1280 * 720) / 1_000_000f
            ratioDiff * 10f + areaPenalty
        }
        ?: choices.first()
}

private fun readDisplayRotationDegrees(context: Context): Int {
    val rotation = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            @Suppress("DEPRECATION")
            wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
    }.getOrDefault(Surface.ROTATION_0)
    return when (rotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }
}
