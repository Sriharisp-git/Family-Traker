package com.familytracker.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val permReqCode = 200

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }

        val title = TextView(this).apply {
            text = "Family Location Tracker"
            textSize = 22f
        }

        val startBtn = Button(this).apply {
            text = "Start Sharing My Location"
            setOnClickListener { checkAndStartService() }
        }

        val stopBtn = Button(this).apply {
            text = "Stop Sharing"
            setOnClickListener {
                stopService(Intent(this@MainActivity, LocationService::class.java))
            }
        }

        val adminBtn = Button(this).apply {
            text = "Open Admin View"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, AdminMapActivity::class.java))
            }
        }

        layout.addView(title)
        layout.addView(startBtn)
        layout.addView(stopBtn)
        layout.addView(adminBtn)
        setContentView(layout)
    }

    private fun checkAndStartService() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), permReqCode)
        } else {
            val intent = Intent(this, LocationService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
    }
}
