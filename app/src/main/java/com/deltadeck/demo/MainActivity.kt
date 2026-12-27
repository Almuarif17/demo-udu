package com.deltadeck.demo

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import com.deltadeck.demo.updater.Updater
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val info = packageManager.getPackageInfo(packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        val title = TextView(this).apply {
            text = "UDU demo v${info.versionName} ($code)"
            textSize = 22f
            gravity = Gravity.CENTER
        }
        val status = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
        }
        val button = Button(this).apply {
            text = "Check for updates"
        }
        val progress = ProgressBar(this).apply {
            visibility = View.GONE
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(title)
            addView(status)
            addView(button)
            addView(progress)
        }

        button.setOnClickListener {
            button.isEnabled = false
            progress.visibility = View.VISIBLE
            val updater = Updater(this)
            executor.execute {
                updater.checkAndUpdate(
                    onStatus = { text -> runOnUiThread { status.text = text } },
                    onFinished = {
                        runOnUiThread {
                            button.isEnabled = true
                            progress.visibility = View.GONE
                        }
                    }
                )
            }
        }

        setContentView(layout)
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
