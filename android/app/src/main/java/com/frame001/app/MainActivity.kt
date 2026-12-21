package com.frame001.app

import android.app.Activity
import android.content.*
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.webkit.*
import android.widget.*
import android.view.ViewGroup
import android.graphics.Color

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val requestCapture = 701
    private val done = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val count = intent?.getIntExtra("count", 0) ?: 0
            Toast.makeText(this@MainActivity, "Captured $count moments. Open the FRAME_001 editor to continue.", Toast.LENGTH_LONG).show()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(17,18,15)) }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(8,8,8,8) }
        val capture = Button(this).apply { text = "START AUTO CAPTURE"; setOnClickListener { requestScreenCapture() } }
        val openEditor = Button(this).apply { text = "FRAME EDITOR"; setOnClickListener { web.loadUrl("https://frame-0001.vercel.app") } }
        bar.addView(capture, LinearLayout.LayoutParams(0, -2, 1f)); bar.addView(openEditor, LinearLayout.LayoutParams(0, -2, 1f))
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            loadUrl("https://walzr.com/IMG_0001/")
        }
        root.addView(bar, LinearLayout.LayoutParams(-1,-2))
        root.addView(web, LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
        registerReceiver(done, IntentFilter("com.frame001.CAPTURE_DONE"), RECEIVER_NOT_EXPORTED)
    }
    private fun requestScreenCapture() {
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mgr.createScreenCaptureIntent(), requestCapture)
    }
    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestCapture && resultCode == Activity.RESULT_OK && data != null) {
            val svc = Intent(this, CaptureService::class.java).putExtra("resultCode", resultCode).putExtra("data", data)
            startForegroundService(svc)
            Toast.makeText(this, "Capturing the screen for 25 seconds. Play the video now.", Toast.LENGTH_LONG).show()
        }
    }
    override fun onDestroy() {
        try { unregisterReceiver(done) } catch (_: Exception) {}
        web.destroy()
        super.onDestroy()
    }
}
