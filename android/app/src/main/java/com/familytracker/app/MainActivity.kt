package com.familytracker.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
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

    private lateinit var statusPill: TextView
    private lateinit var authCard: LinearLayout
    private lateinit var dashCard: LinearLayout
    private lateinit var emailInput: EditText
    private lateinit var passInput: EditText
    private lateinit var nameInput: EditText
    private lateinit var phoneInput: EditText
    private lateinit var roleBadge: TextView
    private lateinit var userEmailText: TextView
    private lateinit var submitBtn: Button
    private lateinit var toggleAuthText: TextView
    private lateinit var adminBtn: Button

    private var isSignUpMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor("#0F172A")

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F1F5F9"))
            isFillViewport = true
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Top Navy Header with Logo
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(42), dp(24), dp(48))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor("#0F172A"),
                    Color.parseColor("#0F766E")
                )
            )
        }

        val logoView = ImageView(this).apply {
            val resId = resources.getIdentifier("app_logo", "drawable", packageName)
            if (resId != 0) {
                setImageResource(resId)
            } else {
                setImageResource(android.R.drawable.ic_menu_mylocation)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(24).toFloat()
            }
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(dp(84), dp(84))
            elevation = dp(6).toFloat()
        }

        val appTitle = TextView(this).apply {
            text = "Family Tracker"
            textSize = 26f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(14), 0, dp(4))
        }

        val appSub = TextView(this).apply {
            text = "Safe, admin-controlled live location sharing"
            textSize = 13f
            setTextColor(Color.parseColor("#CCFBF1"))
        }

        hero.addView(logoView)
        hero.addView(appTitle)
        hero.addView(appSub)

        // Content container overlapping hero slightly
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(32))
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = -dp(26)
            layoutParams = lp
        }

        statusPill = TextView(this).apply {
            text = "Ready to connect"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F766E"))
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CCFBF1"))
                cornerRadius = dp(20).toFloat()
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.bottomMargin = dp(14)
            layoutParams = lp
        }

        authCard = buildAuthCard()
        dashCard = buildDashboardCard()

        body.addView(statusPill)
        body.addView(authCard)
        body.addView(dashCard)

        val footer = TextView(this).apply {
            text = "Protected by Firebase Authentication • End-to-end private"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#64748B"))
            setPadding(0, dp(20), 0, 0)
        }
        body.addView(footer)

        page.addView(hero)
        page.addView(body)
        scroll.addView(page)
        setContentView(scroll)

        refreshUi()
    }

    private fun buildAuthCard(): LinearLayout {
        val card = cardContainer()

        val heading = TextView(this).apply {
            text = "Welcome Back"
            textSize = 20f
            setTextColor(Color.parseColor("#0F172A"))
            setTypeface(null, Typeface.BOLD)
        }

        val sub = TextView(this).apply {
            text = "Sign in to manage or share live location"
            textSize = 13f
            setTextColor(Color.parseColor("#64748B"))
            setPadding(0, dp(2), 0, dp(18))
        }

        nameInput = EditText(this).apply {
            hint = "Full Name (for new account)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            styleInput()
            visibility = View.GONE
        }

        phoneInput = EditText(this).apply {
            hint = "Phone Number (e.g. +91 9876543210)"
            inputType = InputType.TYPE_CLASS_PHONE
            styleInput()
            visibility = View.GONE
        }

        emailInput = EditText(this).apply {
            hint = "Email address"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            styleInput()
        }

        passInput = EditText(this).apply {
            hint = "Password (min 6 characters)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            styleInput()
        }

        submitBtn = primaryButton("Sign In", "#0F172A") {
            handleAuthSubmit()
        }

        toggleAuthText = TextView(this).apply {
            text = "New family member? Create an account"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F766E"))
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(16), 0, dp(4))
            setOnClickListener {
                isSignUpMode = !isSignUpMode
                if (isSignUpMode) {
                    heading.text = "Create Account"
                    sub.text = "Register as a family member"
                    nameInput.visibility = View.VISIBLE
                    phoneInput.visibility = View.VISIBLE
                    submitBtn.text = "Create Account"
                    text = "Already have an account? Sign In"
                } else {
                    heading.text = "Welcome Back"
                    sub.text = "Sign in to manage or share live location"
                    nameInput.visibility = View.GONE
                    phoneInput.visibility = View.GONE
                    submitBtn.text = "Sign In"
                    text = "New family member? Create an account"
                }
            }
        }

        card.addView(heading)
        card.addView(sub)
        card.addView(nameInput)
        card.addView(spacer(10))
        card.addView(phoneInput)
        card.addView(spacer(10))
        card.addView(emailInput)
        card.addView(spacer(12))
        card.addView(passInput)
        card.addView(spacer(20))
        card.addView(submitBtn)
        card.addView(toggleAuthText)
        return card
    }

    private fun buildDashboardCard(): LinearLayout {
        val card = cardContainer()

        val profileRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(16))
        }

        val infoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val signedLabel = TextView(this).apply {
            text = "Signed in as"
            textSize = 11f
            setTextColor(Color.parseColor("#64748B"))
        }

        userEmailText = TextView(this).apply {
            text = "-"
            textSize = 15f
            setTextColor(Color.parseColor("#0F172A"))
            setTypeface(null, Typeface.BOLD)
        }

        infoCol.addView(signedLabel)
        infoCol.addView(userEmailText)

        roleBadge = TextView(this).apply {
            text = "MEMBER"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F766E"))
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CCFBF1"))
                cornerRadius = dp(16).toFloat()
            }
        }

        profileRow.addView(infoCol)
        profileRow.addView(roleBadge)

        val divider = View(this).apply {
            setBackgroundColor(Color.parseColor("#E2E8F0"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(1)
            ).apply { bottomMargin = dp(18) }
        }

        val startBtn = primaryButton("Start Live Location Sharing", "#0D9488") {
            checkAndStartService()
        }

        val stopBtn = outlineButton("Stop Sharing", "#DC2626") {
            stopService(Intent(this, LocationService::class.java))
            setStatus("Location sharing stopped", "#991B1B", "#FEE2E2")
        }

        adminBtn = primaryButton("Open Admin Live Map", "#0F172A") {
            startActivity(Intent(this, AdminMapActivity::class.java))
        }

        val logoutBtn = outlineButton("Sign Out", "#475569") {
            stopService(Intent(this, LocationService::class.java))
            auth.signOut()
            refreshUi()
            setStatus("Signed out successfully", "#334155", "#E2E8F0")
        }

        card.addView(profileRow)
        card.addView(divider)
        card.addView(startBtn)
        card.addView(spacer(10))
        card.addView(stopBtn)
        card.addView(spacer(12))
        card.addView(adminBtn)
        card.addView(spacer(12))
        card.addView(logoutBtn)
        return card
    }

    private fun handleAuthSubmit() {
        val email = emailInput.text.toString().trim()
        val pass = passInput.text.toString().trim()
        if (email.isEmpty() || pass.length < 6) {
            setStatus("Enter a valid email and 6+ character password", "#991B1B", "#FEE2E2")
            return
        }

        if (isSignUpMode) {
            val name = nameInput.text.toString().trim()
            val phone = phoneInput.text.toString().trim()
            setStatus("Creating account...", "#1D4ED8", "#DBEAFE")
            auth.createUserWithEmailAndPassword(email, pass)
                .addOnSuccessListener { syncUserProfile(email, name, phone) }
                .addOnFailureListener {
                    setStatus("Signup failed: ${it.message}", "#991B1B", "#FEE2E2")
                }
        } else {
            setStatus("Signing in...", "#1D4ED8", "#DBEAFE")
            auth.signInWithEmailAndPassword(email, pass)
                .addOnSuccessListener { syncUserProfile(email, "", "") }
                .addOnFailureListener {
                    setStatus("Login failed: ${it.message}", "#991B1B", "#FEE2E2")
                }
        }
    }

    private fun syncUserProfile(email: String, name: String, phone: String) {
        val uid = auth.currentUser?.uid ?: return
        val role = if (email.equals(adminEmail, ignoreCase = true)) "admin" else "member"
        val profile = hashMapOf<String, Any>(
            "email" to email,
            "role" to role,
            "updatedAt" to System.currentTimeMillis()
        )
        if (name.isNotEmpty()) profile["name"] = name
        if (phone.isNotEmpty()) profile["phone"] = phone

        db.collection("users").document(uid)
            .set(profile, com.google.firebase.firestore.SetOptions.merge())
        refreshUi()
        setStatus("Welcome! Signed in as ${role.uppercase()}", "#0F766E", "#CCFBF1")
    }

    private fun refreshUi() {
        val user = auth.currentUser
        if (user == null) {
            authCard.visibility = View.VISIBLE
            dashCard.visibility = View.GONE
        } else {
            authCard.visibility = View.GONE
            dashCard.visibility = View.VISIBLE
            val isAdmin = user.email.equals(adminEmail, ignoreCase = true)
            userEmailText.text = user.email ?: user.uid
            roleBadge.text = if (isAdmin) "ADMIN" else "MEMBER"
            adminBtn.visibility = if (isAdmin) View.VISIBLE else View.GONE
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
            setStatus("Live location sharing is ACTIVE", "#166534", "#DCFCE7")
        }
    }

    private fun setStatus(msg: String, textHex: String, bgHex: String) {
        statusPill.text = msg
        statusPill.setTextColor(Color.parseColor(textHex))
        statusPill.background = GradientDrawable().apply {
            setColor(Color.parseColor(bgHex))
            cornerRadius = dp(20).toFloat()
        }
    }

    private fun cardContainer(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(24), dp(22), dp(24))
        elevation = dp(4).toFloat()
        background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dp(22).toFloat()
            setStroke(dp(1), Color.parseColor("#E2E8F0"))
        }
    }

    private fun EditText.styleInput() {
        textSize = 14f
        setPadding(dp(16), dp(14), dp(16), dp(14))
        setTextColor(Color.parseColor("#0F172A"))
        setHintTextColor(Color.parseColor("#94A3B8"))
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#F8FAFC"))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.parseColor("#CBD5E1"))
        }
    }

    private fun primaryButton(label: String, hexColor: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(0, dp(14), 0, dp(14))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(hexColor))
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener { onClick() }
        }

    private fun outlineButton(label: String, hexColor: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(hexColor))
            setPadding(0, dp(13), 0, dp(13))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor(hexColor))
            }
            setOnClickListener { onClick() }
        }

    private fun spacer(dpVal: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(dpVal)
        )
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
