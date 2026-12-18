package com.familytracker.app

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AdminMapActivity : AppCompatActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }
    private lateinit var membersContainer: LinearLayout
    private lateinit var timelineView: TextView
    private lateinit var dateInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F1F5F9"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 48, 36, 48)
        }

        val title = TextView(this).apply {
            text = "Admin Control & Timeline"
            textSize = 22f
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

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        dateInput = EditText(this).apply {
            setText(today)
            hint = "YYYY-MM-DD"
            setBackgroundColor(Color.WHITE)
            setPadding(24, 20, 24, 20)
        }

        membersContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 20, 0, 20)
        }

        timelineView = TextView(this).apply {
            text = "Member select pannunga — daily timeline inga varum."
            textSize = 14f
            setTextColor(Color.parseColor("#0F172A"))
            setBackgroundColor(Color.WHITE)
            setPadding(24, 24, 24, 24)
        }

        root.addView(title)
        root.addView(createUserBtn)
        root.addView(dateInput)
        root.addView(membersContainer)
        root.addView(timelineView)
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
                        setPadding(24, 20, 24, 20)
                        val lp = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = 16 }
                        layoutParams = lp
                    }

                    val tv = TextView(this).apply {
                        text = "$name (${role.uppercase()})\nLast Seen: $lastSeenStr\nLat: ${lat ?: "-"}, Lng: ${lng ?: "-"}"
                        setTextColor(Color.parseColor("#0F172A"))
                    }

                    val timelineBtn = Button(this).apply {
                        text = "View Daily Timeline"
                        isAllCaps = false
                        setOnClickListener { loadDailyTimeline(uid, name) }
                    }

                    card.addView(tv)
                    card.addView(timelineBtn)
                    membersContainer.addView(card)
                }
            }
        }
    }

    private fun loadDailyTimeline(uid: String, memberName: String) {
        val dateKey = dateInput.text.toString().trim()
        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())

        db.collection("timeline")
            .document(uid)
            .collection("points")
            .whereEqualTo("dateKey", dateKey)
            .orderBy("recordedAt", Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener { snaps ->
                if (snaps.isEmpty) {
                    timelineView.text = "$memberName — $dateKey timeline points illa."
                    return@addOnSuccessListener
                }
                val sb = StringBuilder("$memberName Timeline ($dateKey)\n\n")
                snaps.documents.forEach { d ->
                    val ts = d.getLong("recordedAt") ?: 0L
                    val lat = d.getDouble("lat")
                    val lng = d.getDouble("lng")
                    sb.append("${timeFmt.format(Date(ts))}  →  $lat, $lng\n")
                }
                timelineView.text = sb.toString()
            }
            .addOnFailureListener {
                timelineView.text = "Timeline load error: ${it.message}"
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
}
