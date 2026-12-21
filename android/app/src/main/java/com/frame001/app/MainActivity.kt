package com.frame001.app

import android.app.Activity
import android.content.*
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.webkit.*
import android.widget.*
import android.view.ViewGroup
import android.graphics.Color
import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val requestCapture = 701
    private val done = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val count = intent?.getIntExtra("count", 0) ?: 0
            Toast.makeText(this@MainActivity, "Captured $count moments. Starting AI photo edits…", Toast.LENGTH_LONG).show()
            processCapturedFrames(count)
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
    private fun processCapturedFrames(count: Int) {
        Thread {
            val dir = File(getExternalFilesDir(null), "captures")
            val frames = dir.listFiles { f -> f.name.startsWith("moment_") && f.extension == "jpg" }?.sortedBy { it.name }?.take(minOf(count, 5)) ?: emptyList()
            var completed = 0
            for (file in frames) {
                try {
                    val encoded = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                    val body = JSONObject().put("image", "data:image/jpeg;base64," + encoded)
                        .put("prompt", "Turn this captured video moment into a photorealistic nostalgic cinematic photograph. Preserve the exact scene, objects, action and camera angle. Remove interface elements and browser controls; reconstruct only the surrounding scene naturally. Use subtle organic film grain, gentle glow, warm amber highlights, muted teal and deep green shadows, soft contrast. Do not invent people or objects.")
                    val connection = URL("https://frame-0001.vercel.app/api/edit").openConnection() as HttpURLConnection
                    connection.requestMethod = "POST"
                    connection.connectTimeout = 30000
                    connection.readTimeout = 120000
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    val code = connection.responseCode
                    val responseText = (if (code in 200..299) connection.inputStream else connection.errorStream).bufferedReader().use { it.readText() }
                    if (code !in 200..299) throw Exception(JSONObject(responseText).optString("error", "AI edit failed"))
                    val image = JSONObject(responseText).getString("image")
                    File(dir, "edited_" + file.nameWithoutExtension + ".png").writeBytes(Base64.decode(image, Base64.DEFAULT))
                    completed++
                    connection.disconnect()
                } catch (_: Exception) { }
            }
            runOnUiThread {
                Toast.makeText(this, "Finished " + completed + " of " + frames.size + " AI photographs. Saved in FRAME_001 app storage.", Toast.LENGTH_LONG).show()
            }
        }.start()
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
