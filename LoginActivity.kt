package com.example.leaf.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.leaf.MainActivity
import com.example.leaf.R
import com.example.leaf.data.db.AppDatabase
import com.example.leaf.data.db.UserEntity
import com.example.leaf.data.prefs.SessionManager
import com.example.leaf.databinding.ActivityLoginBinding
import com.example.leaf.ml.SupportedCropCatalog
import com.example.leaf.utils.UiFormatters
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var session: SessionManager
    private lateinit var db: AppDatabase
    private var isRegisterMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        session = SessionManager(this)
        if (session.isLoggedIn()) {
            goToMain()
            return
        }

        enableEdgeToEdge()
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left + 20, bars.top + 20, bars.right + 20, bars.bottom + 20)
            insets
        }

        db = AppDatabase.getInstance(this)
        binding.tvBrandTitle.text = UiFormatters.styledBrandTitle(this)

        lifecycleScope.launch(Dispatchers.IO) {
            AppDatabase.ensureSeeded(db)
        }

        setupStateSpinner()
        setupTabs()
        setupButtons()
    }

    private fun setupStateSpinner() {
        val adapter = ArrayAdapter(
            this,
            R.layout.item_spinner_dark,
            SupportedCropCatalog.states
        )
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown_dark)
        binding.spinnerRegState.adapter = adapter
    }

    private fun setupTabs() {
        binding.tabAuthMode.addTab(binding.tabAuthMode.newTab().setText(getString(R.string.tab_sign_in)))
        binding.tabAuthMode.addTab(binding.tabAuthMode.newTab().setText(getString(R.string.tab_register)))

        binding.tabAuthMode.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                isRegisterMode = tab.position == 1
                val regVisibility = if (isRegisterMode) View.VISIBLE else View.GONE
                binding.tilFullName.visibility = regVisibility
                binding.tvRegStateLabel.visibility = regVisibility
                binding.spinnerRegState.visibility = regVisibility
                binding.btnSubmitAuth.setText(
                    if (isRegisterMode) R.string.action_register else R.string.action_sign_in
                )
                binding.etEmail.text?.clear()
                binding.etPassword.text?.clear()
                binding.etFullName.text?.clear()
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun setupButtons() {
        binding.btnDemoAdmin.setOnClickListener {
            binding.tabAuthMode.getTabAt(0)?.select()
            binding.etEmail.setText("priyanshupatro1710@gmail.com")
            binding.etPassword.setText("priyanshu")
        }

        binding.btnSubmitAuth.setOnClickListener {
            if (isRegisterMode) handleRegister() else handleSignIn()
        }
    }

    private fun handleSignIn() {
        val email = binding.etEmail.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Enter email and password", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            AppDatabase.ensureSeeded(db)
            val user = db.userDao().findByEmail(email)
            val hash = AppDatabase.hashPassword(password)
            withContext(Dispatchers.Main) {
                if (user == null || user.passwordHash != hash) {
                    Toast.makeText(this@LoginActivity, "Invalid email or password", Toast.LENGTH_SHORT).show()
                } else {
                    session.saveSession(
                        userId = user.id,
                        fullName = user.fullName,
                        email = user.email,
                        role = user.role,
                        state = user.preferredState,
                        language = user.preferredLanguage
                    )
                    goToMain()
                }
            }
        }
    }

    private fun handleRegister() {
        val fullName = binding.etFullName.text?.toString()?.trim().orEmpty()
        val email = binding.etEmail.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()
        val state = binding.spinnerRegState.selectedItem?.toString() ?: "Maharashtra"

        if (fullName.isEmpty() || email.isEmpty() || password.length < 4) {
            Toast.makeText(this, "Fill name, email, and password (4+ chars)", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            AppDatabase.ensureSeeded(db)
            val existing = db.userDao().findByEmail(email)
            if (existing != null) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@LoginActivity, "Account already exists for $email", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }

            val newUser = UserEntity(
                fullName = fullName,
                email = email,
                passwordHash = AppDatabase.hashPassword(password),
                role = SessionManager.ROLE_USER,
                preferredState = state
            )
            val newId = db.userDao().insert(newUser)
            withContext(Dispatchers.Main) {
                session.saveSession(
                    userId = newId,
                    fullName = newUser.fullName,
                    email = newUser.email,
                    role = newUser.role,
                    state = newUser.preferredState,
                    language = newUser.preferredLanguage
                )
                goToMain()
            }
        }
    }

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
