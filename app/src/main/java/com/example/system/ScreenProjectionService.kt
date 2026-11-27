package com.example.system

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface ScreenCaptureEvent {
    data class Captured(val bitmap: Bitmap) : ScreenCaptureEvent
    data class Failed(val messageTr: String) : ScreenCaptureEvent
}

class ScreenProjectionService : Service() {

    companion object {
        private const val TAG = "ScreenProjectionService"
        private const val CHANNEL_ID = "jarvis_screen_capture_channel"
        private const val NOTIFICATION_ID = 7401
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_DATA = "projection_data"

        private val _events = MutableSharedFlow<ScreenCaptureEvent>(extraBufferCapacity = 1)
        val events: SharedFlow<ScreenCaptureEvent> = _events.asSharedFlow()

        fun startOneShotCapture(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenProjectionService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var hasCapturedFrame = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureNotificationChannel()
        val notification = buildNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_DATA)
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            _events.tryEmit(ScreenCaptureEvent.Failed("Ekran yakalama izni verilmedi."))
            cleanupAndStop()
            return START_NOT_STICKY
        }

        mainHandler.postDelayed({
            captureSingleFrame(resultCode, data)
        }, 280L)

        return START_NOT_STICKY
    }

    private fun captureSingleFrame(resultCode: Int, data: Intent) {
        try {
            val projectionManager =
                getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = projectionManager.getMediaProjection(resultCode, data)
            if (projection == null) {
                _events.tryEmit(ScreenCaptureEvent.Failed("Ekran yakalama oturumu başlatılamadı."))
                cleanupAndStop()
                return
            }
            mediaProjection = projection
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    cleanupAndStop()
                }
            }, mainHandler)

            val metrics = resources.displayMetrics
            val width = metrics.widthPixels.coerceAtLeast(1)
            val height = metrics.heightPixels.coerceAtLeast(1)
            val density = metrics.densityDpi

            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader

            reader.setOnImageAvailableListener({ r ->
                if (hasCapturedFrame) return@setOnImageAvailableListener
                val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                hasCapturedFrame = true
                try {
                    val plane = image.planes[0]
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val rawBitmap = Bitmap.createBitmap(
                        width + rowPadding / pixelStride,
                        height,
                        Bitmap.Config.ARGB_8888
                    )
                    rawBitmap.copyPixelsFromBuffer(buffer)
                    val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, width, height)
                    if (rawBitmap != cropped) rawBitmap.recycle()
                    val scaled = ScreenCaptureManager.scaleBitmapIfNeeded(cropped)
                    if (scaled != cropped) cropped.recycle()
                    _events.tryEmit(ScreenCaptureEvent.Captured(scaled))
                } catch (e: Exception) {
                    Log.e(TAG, "Error processing screen frame", e)
                    _events.tryEmit(ScreenCaptureEvent.Failed("Ekran görüntüsü işlenirken hata oluştu."))
                } finally {
                    image.close()
                    cleanupAndStop()
                }
            }, mainHandler)

            virtualDisplay = projection.createVirtualDisplay(
                "JarvisSingleFrameCapture",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )

            // Safety timeout so service never lingers if frame fails
            mainHandler.postDelayed({
                if (!hasCapturedFrame) {
                    _events.tryEmit(ScreenCaptureEvent.Failed("Ekran yakalama zaman aşımına uğradı."))
                    cleanupAndStop()
                }
            }, 4000L)
        } catch (e: Exception) {
            Log.e(TAG, "Screen capture failed", e)
            _events.tryEmit(ScreenCaptureEvent.Failed("Ekran yakalama başarısız oldu: ${e.localizedMessage ?: "Hata"}"))
            cleanupAndStop()
        }
    }

    private fun cleanupAndStop() {
        try {
            virtualDisplay?.release()
            virtualDisplay = null
            imageReader?.close()
            imageReader = null
            mediaProjection?.stop()
            mediaProjection = null
        } catch (_: Exception) {
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "JARVIS Ekran Analizi",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Yalnızca sizin onayınızla tek kare ekran analizi yapıldığında gösterilir."
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("JARVIS Ekran Analizi")
            .setContentText("Onayınızla tek bir ekran karesi analiz ediliyor...")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
