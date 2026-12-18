package com.familytracker.app

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.preference.PreferenceManager
import android.text.InputType
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AdminMapActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private lateinit var mapView: MapView
    private lateinit var membersContainer: LinearLayout
    private lateinit var timelineSummary: TextView
    private lateinit var dateInput: EditText

    private var selectedUid: String? = null
    private var selectedName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // OpenStreetMap config (Free, no API key needed)
        Configuration.getInstance().load(
            applicationContext,
            PreferenceManager.getDefaultSharedPreferences(applicationContext)
        )
        Configuration.getInstance().userAgentValue = packageName

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F1F5F9"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 40)
        }

        val title = TextView(this).apply {
            text = "Admin Route & Timeline (Free Map)"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        }

        val createUserBtn = Button(this).apply {
            text = "+ Create Family User"
            isAllCaps = false
            setBackgroundColor(Color.parseColor("#0F766E"))
            setTextColor(Color.WHITE)
            setOnClickListener { showCreateMemberDialog() }
        }

        val dateRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 12)
        }

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        dateInput = EditText(this).apply {
            setText(today)
            hint = "YYYY-MM-DD"
            setBackgroundColor(Color.WHITE)
            setPadding(20, 16, 20, 16)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val reloadRouteBtn = Button(this).apply {
            text = "Load Route"
            isAllCaps = false
            setOnClickListener {
                val uid = selectedUid ?: return@setOnClickListener
                loadDailyPolyline(uid, selectedName)
            }
        }

        dateRow.addView(dateInput)
        dateRow.addView(reloadRouteBtn)

        mapView = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(14.0)
            // Default center (Tamil Nadu)
            controller.setCenter(GeoPoint(11.1085, 77.3411))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (300 * resources.displayMetrics.density).toInt()
            )
        }

        timelineSummary = TextView(this).apply {
            text = "Oru family member-ai select pannunga — free route map-la varum."
            textSize = 13f
            setTextColor(Color.parseColor("#0F172A"))
            setBackgroundColor(Color.WHITE)
            setPadding(20, 16, 20, 16)
        }

        membersContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 0)
        }

        root.addView(title)
        root.addView(createUserBtn)
        root.addView(dateRow)
        root.addView(mapView)
        root.addView(timelineSummary)
        root.addView(membersContainer)
        scroll.addView(root)
        setContentView(scroll)

        observeMembersAndLastSeen()
    }

    private fun observeMembersAndLastSeen() {
        db.collection("users").addSnapshotListener { userSnaps, _ ->
            db.collection("locations").addSnapshotListener { locSnaps, _ ->
                membersContainer.removeAllViews()
                val locMap = locSnaps?.documents?.associateBy { it.id }.orEmpty()
                val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())

                userSnaps?.documents?.forEach { doc ->
                    val uid = doc.id
                    val name = doc.getString("name").orEmpty().ifEmpty { doc.getString("email") ?: uid }
                    val role = doc.getString("role") ?: "member"
                    val locDoc = locMap[uid]
                    val lat = locDoc?.getDouble("lat")
                    val lng = locDoc?.getDouble("lng")
                    val updatedAt = locDoc?.getLong("updatedAt") ?: 0L
                    val lastSeenStr = if (updatedAt > 0L) fmt.format(Date(updatedAt)) else "Never"

                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setBackgroundColor(Color.WHITE)
                        setPadding(20, 16, 20, 16)
                        val lp = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = 12 }
                        layoutParams = lp
                    }

                    val tv = TextView(this).apply {
                        text = "$name (${role.uppercase()})\nLast Seen: $lastSeenStr\nLat: ${lat ?: "-"}, Lng: ${lng ?: "-"}"
                        setTextColor(Color.parseColor("#0F172A"))
                    }

                    val routeBtn = Button(this).apply {
                        text = "Show Free Route Map"
                        isAllCaps = false
                        setOnClickListener {
                            selectedUid = uid
                            selectedName = name
                            loadDailyPolyline(uid, name)
                        }
                    }

                    card.addView(tv)
                    card.addView(routeBtn)
                    membersContainer.addView(card)
                }
            }
        }
    }

    private fun loadDailyPolyline(uid: String, memberName: String) {
        val dateKey = dateInput.text.toString().trim()
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.getDefault())

        db.collection("timeline")
            .document(uid)
            .collection("points")
            .whereEqualTo("dateKey", dateKey)
            .orderBy("recordedAt", Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener { snaps ->
                mapView.overlays.clear()

                val points = snaps.documents.mapNotNull { d ->
                    val lat = d.getDouble("lat")
                    val lng = d.getDouble("lng")
                    val ts = d.getLong("recordedAt") ?: 0L
                    if (lat != null && lng != null) Pair(GeoPoint(lat, lng), ts) else null
                }

                if (points.isEmpty()) {
                    timelineSummary.text = "$memberName — $dateKey route points illa."
                    mapView.invalidate()
                    return@addOnSuccessListener
                }

                val geoPoints = points.map { it.first }

                val line = Polyline().apply {
                    setPoints(geoPoints)
                    outlinePaint.color = Color.parseColor("#0F766E")
                    outlinePaint.strokeWidth = 10f
                }
                mapView.overlays.add(line)

                val start = points.first()
                val end = points.last()

                val startMarker = Marker(mapView).apply {
                    position = start.first
                    title = "Start: $memberName (${timeFmt.format(Date(start.second))})"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                }
                mapView.overlays.add(startMarker)

                val endMarker = Marker(mapView).apply {
                    position = end.first
                    title = "Last Seen: $memberName (${timeFmt.format(Date(end.second))})"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                }
                mapView.overlays.add(endMarker)

                if (geoPoints.size > 1) {
                    val box = BoundingBox.fromGeoPoints(geoPoints)
                    mapView.zoomToBoundingBox(box, true, 80)
                } else {
                    mapView.controller.setZoom(16.0)
                    mapView.controller.setCenter(start.first)
                }

                mapView.invalidate()
                timelineSummary.text =
                    "$memberName ($dateKey) • ${points.size} points • " +
                    "Start ${timeFmt.format(Date(start.second))} → Last ${timeFmt.format(Date(end.second))}"
            }
            .addOnFailureListener {
                timelineSummary.text = "Route error: ${it.message}"
            }
    }

    private fun showCreateMemberDialog() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 10)
        }
        val nameEt = EditText(this).apply { hint = "Member Name" }
        val emailEt = EditText(this).apply {
            hint = "Member Email"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        val passEt = EditText(this).apply {
            hint = "Password (min 6 chars)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        box.addView(nameEt)
        box.addView(emailEt)
        box.addView(passEt)

        AlertDialog.Builder(this)
            .setTitle("Create Family User")
            .setView(box)
            .setPositiveButton("Create") { _, _ ->
                val name = nameEt.text.toString().trim()
                val email = emailEt.text.toString().trim()
                val pass = passEt.text.toString().trim()
                if (email.isEmpty() || pass.length < 6) {
                    Toast.makeText(this, "Valid email & 6+ char password podunga", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                createMemberWithSecondaryApp(name, email, pass)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun createMemberWithSecondaryApp(name: String, email: String, pass: String) {
        val primaryApp = FirebaseApp.getInstance()
        val secondaryApp = try {
            FirebaseApp.getInstance("SecondaryAdminCreator")
        } catch (_: IllegalStateException) {
            FirebaseApp.initializeApp(this, primaryApp.options, "SecondaryAdminCreator")
        }

        val secondaryAuth = FirebaseAuth.getInstance(secondaryApp)
        secondaryAuth.createUserWithEmailAndPassword(email, pass)
            .addOnSuccessListener { result ->
                val newUid = result.user?.uid ?: return@addOnSuccessListener
                val adminUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                val doc = hashMapOf<String, Any>(
                    "name" to name,
                    "email" to email,
                    "role" to "member",
                    "createdByAdminUid" to adminUid,
                    "createdAt" to System.currentTimeMillis()
                )
                db.collection("users").document(newUid).set(doc)
                secondaryAuth.signOut()
                Toast.makeText(this, "Family user created: $email", Toast.LENGTH_LONG).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Create failed: ${it.message}", Toast.LENGTH_LONG).show()
            }
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        mapView.onPause()
    }
}
