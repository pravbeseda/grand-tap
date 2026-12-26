package dev.kalugaman.grandtap.home

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val ANSWER_MILLIS = 1_000L

/**
 * The light next to the camera. It needs no permission, because no picture is taken. Open, so that a test can stand in for it:
 * not every emulator has one.
 */
open class Flashlight(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val cameras = context.getSystemService(CameraManager::class.java)

    suspend fun isThere(): Boolean = withContext(io) { lamp() != null }

    /** Says whether the light is on now, or null when it cannot be switched: there is none, or the camera is in use. */
    open suspend fun toggle(): Boolean? =
        withContext(io) {
            lamp()?.let { lamp ->
                val turnOn = isOn(lamp)?.not()
                turnOn?.takeIf { switch(lamp, turnOn) }
            }
        }

    private fun lamp(): String? =
        try {
            cameras.cameraIdList.firstOrNull { cameras.getCameraCharacteristics(it)[CameraCharacteristics.FLASH_INFO_AVAILABLE] == true }
        } catch (ignored: CameraAccessException) {
            null
        } catch (ignored: IllegalArgumentException) {
            // The camera has gone since it was listed. A crash here would come back at every start of a new phone.
            null
        }

    /** Asked anew every time, because the light can also be switched in the notification shade. */
    private suspend fun isOn(lamp: String): Boolean? =
        withTimeoutOrNull(ANSWER_MILLIS) {
            callbackFlow {
                val callback =
                    object : CameraManager.TorchCallback() {
                        override fun onTorchModeChanged(
                            cameraId: String,
                            enabled: Boolean,
                        ) {
                            if (cameraId == lamp) trySend(enabled)
                        }

                        override fun onTorchModeUnavailable(cameraId: String) {
                            if (cameraId == lamp) trySend(null)
                        }
                    }
                cameras.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
                awaitClose { cameras.unregisterTorchCallback(callback) }
            }.first()
        }

    private fun switch(
        lamp: String,
        turnOn: Boolean,
    ): Boolean =
        try {
            cameras.setTorchMode(lamp, turnOn)
            true
        } catch (ignored: CameraAccessException) {
            false
        } catch (ignored: IllegalArgumentException) {
            false
        }
}
