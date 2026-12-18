package com.familytracker.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    private val permReqCode = 200
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    // Ungal admin email-ai inga maathikonga
    private val adminEmail = "admin@familytracker.local"

    private lateinit var statusView: TextView
    private lateinit var authCard: LinearLayout
    private lateinit var dashCard: LinearLayout
    private lateinit var emailInput: EditText
    private lateinit var passInput: EditText
    private lateinit var roleBadge: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F1F5F9"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 64, 40, 64)
        }

        val header = TextView(this).apply {
            text = "Family Tracker"
            textSize = 26f
            setTextColor(Color.parseColor("#0F172A"))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

        val subHeader = TextView(this).apply {
            text = "Admin-controlled live sharing"
            textSize = 14f
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, 4, 0, 28)
        }

        statusView = TextView(this).apply {
            text = "Ready"
            textSize = 13f
            setTextColor(Color.parseColor("#0F766E"))
            setPadding(0, 0, 0, 16)
        }

        authCard = buildAuthCard()
        dashCard = buildDashboardCard()

        root.addView(header)
        root.addView(subHeader)
        root.addView(statusView)
        root.addView(authCard)
        root.addView(dashCard)

        scroll.addView(root)
        setContentView(scroll)

        refreshUi()
    }

    private fun buildAuthCard(): LinearLayout {
        val card = cardContainer()

        val title = TextView(this).apply {
            text = "Sign In / Create Account"
            textSize = 18f
            setTextColor(Color.parseColor("#0F172A"))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        }

        emailInput = EditText(this).apply {
            hint = "Email address"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            styleInput()
        }

        passInput = EditText(this).apply {
            hint = "Password (min 6 chars)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            styleInput()
        }

        val loginBtn = actionButton("Login", "#0F172A") {
            val email = emailInput.text.toString().trim()
            val pass = passInput.text.toString().trim()
            if (email.isEmpty() || pass.length < 6) {
                statusView.text = "Valid email and 6+ char password podunga."
                return@actionButton
            }
            statusView.text = "Signing in..."
            auth.signInWithEmailAndPassword(email, pass)
                .addOnSuccessListener { syncUserProfile(email) }
                .addOnFailureListener { statusView.text = "Login failed: ${it.message}" }
        }

        val registerBtn = actionButton("Create Member Account", "#2563EB") {
            val email = emailInput.text.toString().trim()
            val pass = passInput.text.toString().trim()
            if (email.isEmpty() || pass.length < 6) {
                statusView.text = "Valid email and 6+ char password podunga."
                return@actionButton
            }
            statusView.text = "Creating account..."
            auth.createUserWithEmailAndPassword(email, pass)
                .addOnSuccessListener { syncUserProfile(email) }
                .addOnFailureListener { statusView.text = "Signup failed: ${it.message}" }
        }

        card.addView(title)
        card.addView(emailInput)
        card.addView(spacer(12))
        card.addView(passInput)
        card.addView(spacer(20))
        card.addView(loginBtn)
        card.addView(spacer(10))
        card.addView(registerBtn)
        return card
    }

    private fun buildDashboardCard(): LinearLayout {
        val card = cardContainer()

        roleBadge = TextView(this).apply {
            text = "Logged in"
            textSize = 16f
            setTextColor(Color.parseColor("#0F172A"))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        }

        val startBtn = actionButton("Start Sharing Location", "#16A34A") {
            checkAndStartService()
        }

        val stopBtn = actionButton("Stop Sharing", "#DC2626") {
            stopService(Intent(this, LocationService::class.java))
            statusView.text = "Location sharing stopped."
        }

        val adminBtn = actionButton("Open Admin Live View", "#0F172A") {
            val currentEmail = auth.currentUser?.email.orEmpty()
            if (currentEmail.equals(adminEmail, ignoreCase = true)) {
                startActivity(Intent(this, AdminMapActivity::class.java))
            } else {
                statusView.text = "Admin access only ($adminEmail)."
            }
        }

        val logoutBtn = actionButton("Logout", "#64748B") {
            stopService(Intent(this, LocationService::class.java))
            auth.signOut()
            refreshUi()
            statusView.text = "Logged out."
        }

        card.addView(roleBadge)
        card.addView(startBtn)
        card.addView(spacer(10))
        card.addView(stopBtn)
        card.addView(spacer(10))
        card.addView(adminBtn)
        card.addView(spacer(16))
        card.addView(logoutBtn)
        return card
    }

    private fun syncUserProfile(email: String) {
        val uid = auth.currentUser?.uid ?: return
        val role = if (email.equals(adminEmail, ignoreCase = true)) "admin" else "member"
        val profile = hashMapOf(
            "email" to email,
            "role" to role,
            "updatedAt" to System.currentTimeMillis()
        )
        db.collection("users").document(uid).set(profile)
        refreshUi()
        statusView.text = "Signed in as $role."
    }

    private fun refreshUi() {
        val user = auth.currentUser
        if (user == null) {
            authCard.visibility = android.view.View.VISIBLE
            dashCard.visibility = android.view.View.GONE
        } else {
            authCard.visibility = android.view.View.GONE
            dashCard.visibility = android.view.View.VISIBLE
            val isAdmin = user.email.equals(adminEmail, ignoreCase = true)
            roleBadge.text = "${user.email ?: user.uid} (${if (isAdmin) "ADMIN" else "MEMBER"})"
        }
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
            statusView.text = "Live sharing started."
        }
    }

    private fun cardContainer(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(32, 32, 32, 32)
        background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = 28f
            setStroke(2, Color.parseColor("#E2E8F0"))
        }
    }

    private fun EditText.styleInput() {
        setPadding(24, 22, 24, 22)
        setTextColor(Color.parseColor("#0F172A"))
        setHintTextColor(Color.parseColor("#94A3B8"))
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#F8FAFC"))
            cornerRadius = 18f
            setStroke(2, Color.parseColor("#CBD5E1"))
        }
    }

    private fun actionButton(label: String, hexColor: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(0, 24, 0, 24)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(hexColor))
                cornerRadius = 20f
            }
            setOnClickListener { onClick() }
        }

    private fun spacer(dp: Int): android.view.View = android.view.View(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            (dp * resources.displayMetrics.density).toInt()
        )
    }
}
