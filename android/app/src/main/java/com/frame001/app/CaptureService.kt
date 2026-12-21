package com.frame001.app

import android.app.*
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean

class CaptureService : Service() {
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private val running = AtomicBoolean(false)
    private var saved = 0
    private var lastShot = 0L
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = "frame_capture"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(channel, "FRAME capture", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = Notification.Builder(this, channel).setContentTitle("FRAME_001 is capturing").setContentText("Play the video; moments are being sampled for 25 seconds.").setSmallIcon(android.R.drawable.ic_menu_camera).build()
        startForeground(9, notification)
        val code = intent?.getIntExtra("resultCode", ActivityResult.RESULT_CANCELED) ?: ActivityResult.RESULT_CANCELED
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra("data", Intent::class.java) else @Suppress("DEPRECATION") intent?.getParcelableExtra("data")
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mgr.getMediaProjection(code, data)
        projection?.registerCallback(object : MediaProjection.Callback() { override fun onStop() { finishCapture() } }, Handler(Looper.getMainLooper()))
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        reader = ImageReader.newInstance(width, height, android.graphics.PixelFormat.RGBA_8888, 3)
        reader?.setOnImageAvailableListener({ source ->
            val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                val now = System.currentTimeMillis()
                if (now - lastShot >= 1000 && saved < 24) {
                    lastShot = now
                    val plane = image.planes[0]
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val bitmap = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
                    bitmap.copyPixelsFromBuffer(plane.buffer)
                    val cropped = Bitmap.createBitmap(bitmap, 0, 0, width, height)
                    val dir = File(getExternalFilesDir(null), "captures").apply { mkdirs() }
                    FileOutputStream(File(dir, "moment_${saved.toString().padStart(2,'0')}.jpg")).use { cropped.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                    bitmap.recycle(); cropped.recycle(); saved++
                }
            } finally { image.close() }
        }, Handler(Looper.getMainLooper()))
        display = projection?.createVirtualDisplay("FRAME001", width, height, metrics.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader?.surface, null, null)
        running.set(true)
        Handler(Looper.getMainLooper()).postDelayed({ finishCapture() }, 25_000)
        return START_NOT_STICKY
    }
    private fun finishCapture() {
        if (!running.compareAndSet(true, false)) return
        display?.release(); reader?.close(); projection?.stop()
        sendBroadcast(Intent("com.frame001.CAPTURE_DONE").setPackage(packageName).putExtra("count", saved))
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }
    override fun onDestroy() { finishCapture(); super.onDestroy() }
    private object ActivityResult { const val RESULT_CANCELED = 0 }
}
