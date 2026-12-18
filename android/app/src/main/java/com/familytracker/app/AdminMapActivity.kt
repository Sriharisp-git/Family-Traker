package com.familytracker.app

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore

class AdminMapActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val statusText = TextView(this).apply {
            text = "Loading family locations..."
            textSize = 16f
            setPadding(48, 96, 48, 48)
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(statusText)
        }
        setContentView(layout)

        db.collection("locations").addSnapshotListener { snapshots, e ->
            if (e != null) {
                statusText.text = "Error: ${e.message}"
                return@addSnapshotListener
            }
            val sb = StringBuilder("Live Family Locations:\n\n")
            snapshots?.documents?.forEach { doc ->
                val lat = doc.getDouble("lat")
                val lng = doc.getDouble("lng")
                sb.append("User: ${doc.id}\nLat: $lat, Lng: $lng\n\n")
            }
            statusText.text = sb.toString()
        }
    }
}
