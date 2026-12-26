package com.example.core.scrcpy

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle

/**
 * Lightweight transparent launcher activity for DockLink's embedded `sndcpy` host.
 * Can be opened directly from Link / Wi-Fi Audio UI or remotely over ADB (`am start -n <pkg>/...`)
 * to obtain `RECORD_AUDIO` + `MediaProjection` consent and start [SndcpyHostService].
 */
class SndcpyCaptureActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            SndcpyHostRuntime.resetIdle("Embedded sndcpy host requires Android 10 (API 29+)")
            finish()
            return
        }

        val hasAudioPerm = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasAudioPerm) {
            requestProjectionConsent()
        } else {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_RECORD_AUDIO)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_RECORD_AUDIO) return
        val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        if (granted) {
            requestProjectionConsent()
        } else {
            SndcpyHostRuntime.resetIdle("Microphone permission required for sndcpy capture")
            finish()
        }
    }

    @Suppress("DEPRECATION")
    private fun requestProjectionConsent() {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mpm == null) {
            SndcpyHostRuntime.resetIdle("MediaProjection unavailable on this device")
            finish()
            return
        }
        startActivityForResult(mpm.createScreenCaptureIntent(), REQ_MEDIA_PROJECTION)
    }

    @Deprecated("Uses Activity.onActivityResult for zero-dependency library module compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_MEDIA_PROJECTION) return
        if (resultCode == RESULT_OK && data != null) {
            SndcpyHostService.start(applicationContext, resultCode, data)
        } else {
            SndcpyHostRuntime.resetIdle("Screen/audio capture consent cancelled")
        }
        finish()
    }

    companion object {
        private const val REQ_RECORD_AUDIO = 3101
        private const val REQ_MEDIA_PROJECTION = 3102

        fun launch(context: Context) {
            val intent = Intent(context, SndcpyCaptureActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
