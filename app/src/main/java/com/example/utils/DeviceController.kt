package com.example.utils

import android.Manifest
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import com.example.permissions.PermissionHelper

interface DeviceControlApi {
    fun setFlashlight(enabled: Boolean): Boolean
    fun adjustVolume(increase: Boolean): Int
    fun placeCall(phoneNumber: String, useDirectCall: Boolean): Boolean
    fun canDirectCall(): Boolean
}

class DeviceController(private val context: Context) : DeviceControlApi {

    private var torchEnabled = false

    override fun setFlashlight(enabled: Boolean): Boolean {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return false

        return runCatching {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val characteristics = cameraManager.getCameraCharacteristics(id)
                val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false

            cameraManager.setTorchMode(cameraId, enabled)
            torchEnabled = enabled
            true
        }.getOrDefault(false)
    }

    override fun adjustVolume(increase: Boolean): Int {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return 0

        val stream = AudioManager.STREAM_MUSIC
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(stream)
        val step = (max / 8).coerceAtLeast(1)
        val target = if (increase) (current + step).coerceAtMost(max) else (current - step).coerceAtLeast(0)

        runCatching {
            audioManager.setStreamVolume(stream, target, AudioManager.FLAG_SHOW_UI)
        }
        return ((target.toFloat() / max.toFloat()) * 100f).toInt()
    }

    override fun canDirectCall(): Boolean {
        return PermissionHelper.isGranted(context, Manifest.permission.CALL_PHONE)
    }

    override fun placeCall(phoneNumber: String, useDirectCall: Boolean): Boolean {
        val sanitized = phoneNumber.filter { it.isDigit() || it == '+' }
        if (sanitized.isBlank()) return false

        val directAllowed = useDirectCall && canDirectCall()
        val action = if (directAllowed) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$sanitized")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
