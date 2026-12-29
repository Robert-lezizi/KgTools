package com.mchx.kgtools.modules.auth.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.mchx.kgtools.R
import com.mchx.kgtools.data.Jwt
import com.mchx.kgtools.core.ApiException
import com.mchx.kgtools.modules.auth.api.AuthService
import com.mchx.kgtools.modules.setup.ui.SetupActivity
import com.mchx.kgtools.ui.MainActivity
import com.mchx.kgtools.data.Prefs
import com.mchx.kgtools.databinding.ActivityLoginBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 登录 */

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        if (prefs.account.isNotBlank()) {
            binding.etAccount.setText(prefs.account)
            binding.etPassword.requestFocus()
        }

        binding.btnLogin.setOnClickListener { submit() }
        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else {
                false
            }
        }
    }

    private fun submit() {
        val account = binding.etAccount.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()
        binding.tvError.visibility = View.GONE
        when {
            account.isBlank() -> return showError(getString(R.string.login_account) + "不能为空")
            password.isBlank() -> return showError(getString(R.string.login_password) + "不能为空")
        }

        setLoading(true)
        lifecycleScope.launch {
            try {
                val data = withContext(Dispatchers.IO) { AuthService(this@LoginActivity).login(account, password) }
                if (data.token.isBlank()) {
                    showError(getString(R.string.common_unknown_error))
                    return@launch
                }
                prefs.account = account
                prefs.password = password
                prefs.token = data.token
                prefs.tokenExp = Jwt.exp(data.token).takeIf { it > 0L }
                    ?: (System.currentTimeMillis() + 3600_000L)
                data.user?.let { prefs.saveUser(it) }

                val target = if (prefs.setupDone &&
                    prefs.classId.isNotBlank() &&
                    prefs.roomId.isNotBlank()
                ) {
                    MainActivity::class.java
                } else {
                    SetupActivity::class.java
                }
                startActivity(Intent(this@LoginActivity, target))
                finish()
            } catch (e: ApiException) {
                showError(e.info.ifBlank { getString(R.string.common_unknown_error) })
            } catch (e: Exception) {
                showError(getString(R.string.common_network_error))
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnLogin.isEnabled = !loading
        binding.btnLogin.text = if (loading) {
            getString(R.string.common_loading)
        } else {
            getString(R.string.login_action)
        }
        binding.etAccount.isEnabled = !loading
        binding.etPassword.isEnabled = !loading
    }

    private fun showError(message: String) {
        binding.tvError.text = message
        binding.tvError.visibility = View.VISIBLE
    }
}
