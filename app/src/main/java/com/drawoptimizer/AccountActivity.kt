package com.drawoptimizer

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.URL

/**
 * Perfil / Conta — LOGIN OPCIONAL. O app é grátis e funciona
 * sempre sem conta; quem quiser pode entrar com Google ou Apple ID.
 *
 * Google: Credential Manager (GetGoogleIdOption). Precisa do
 * Client ID Web OAuth 2.0 do Google Cloud para o pacote
 * com.drawoptimizer (com o SHA-1 do APK) — ver GOOGLE_SERVER_CLIENT_ID.
 * Sem ele, o botão mostra o que falta configurar.
 *
 * Apple: não há SDK nativo no Android — abre o fluxo web da Apple
 * no navegador (precisa de um Service ID da Apple para completar
 * o fluxo com token; sem ele, abre a página de início de sessão).
 */
class AccountActivity : AppCompatActivity() {

    companion object {
        private const val GOOGLE_SERVER_CLIENT_ID = "YOUR_GOOGLE_WEB_CLIENT_ID"
        private const val PREFS = "draw_optimizer_prefs"
        private const val KEY_NAME = "account_name"
        private const val KEY_EMAIL = "account_email"
        private const val KEY_PHOTO = "account_photo"
        private const val KEY_PROVIDER = "account_provider"
    }

    private lateinit var loggedOutView: View
    private lateinit var loggedInView: View
    private lateinit var avatarView: ImageView
    private lateinit var nameView: TextView
    private lateinit var emailView: TextView
    private lateinit var providerView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeHelper.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_account)

        loggedOutView = findViewById(R.id.account_logged_out)
        loggedInView = findViewById(R.id.account_logged_in)
        avatarView = findViewById(R.id.account_avatar)
        nameView = findViewById(R.id.account_name)
        emailView = findViewById(R.id.account_email)
        providerView = findViewById(R.id.account_provider)

        findViewById<Button>(R.id.btn_google).also { AnimHelper.attachPress(it) }.setOnClickListener { signInGoogle() }
        findViewById<Button>(R.id.btn_apple).also { AnimHelper.attachPress(it) }.setOnClickListener { signInApple() }
        findViewById<Button>(R.id.btn_logout).also { AnimHelper.attachPress(it) }.setOnClickListener { signOut() }
        refreshUI()
    }

    private fun signInGoogle() {
        if (GOOGLE_SERVER_CLIENT_ID == "YOUR_GOOGLE_WEB_CLIENT_ID" ||
            GOOGLE_SERVER_CLIENT_ID.isBlank()
        ) {
            Toast.makeText(this, R.string.account_google_not_configured, Toast.LENGTH_LONG).show()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(GOOGLE_SERVER_CLIENT_ID)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val result = CredentialManager.create(this@AccountActivity)
                    .getCredential(request = request, context = this@AccountActivity)
                val credential = result.credential
                if (credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val google = GoogleIdTokenCredential.createFrom(credential.data)
                    saveAccount(
                        name = google.displayName ?: google.id,
                        email = google.id,
                        photo = google.profilePictureUri?.toString(),
                        provider = "Google",
                    )
                    Toast.makeText(
                        this@AccountActivity,
                        getString(R.string.account_welcome, google.displayName ?: google.id),
                        Toast.LENGTH_LONG,
                    ).show()
                    refreshUI()
                }
            } catch (e: GetCredentialException) {
                Toast.makeText(this@AccountActivity, R.string.account_google_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun signInApple() {
        // Fluxo web da Apple (sem SDK nativo no Android).
        Toast.makeText(this, R.string.account_apple_web, Toast.LENGTH_LONG).show()
        startActivity(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://appleid.apple.com/"),
            ),
        )
    }

    private fun signOut() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .remove(KEY_NAME).remove(KEY_EMAIL).remove(KEY_PHOTO).remove(KEY_PROVIDER)
            .apply()
        Toast.makeText(this, R.string.account_logged_out, Toast.LENGTH_SHORT).show()
        refreshUI()
    }

    private fun saveAccount(name: String, email: String, photo: String?, provider: String) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putString(KEY_NAME, name)
            .putString(KEY_EMAIL, email)
            .putString(KEY_PHOTO, photo)
            .putString(KEY_PROVIDER, provider)
            .apply()
    }

    private fun refreshUI() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val name = prefs.getString(KEY_NAME, null)
        val email = prefs.getString(KEY_EMAIL, null)
        val photo = prefs.getString(KEY_PHOTO, null)
        val provider = prefs.getString(KEY_PROVIDER, null)
        if (name.isNullOrBlank() || email.isNullOrBlank()) {
            loggedOutView.visibility = View.VISIBLE
            loggedInView.visibility = View.GONE
            return
        }
        loggedOutView.visibility = View.GONE
        loggedInView.visibility = View.VISIBLE
        nameView.text = name
        emailView.text = email
        providerView.text = provider ?: ""
        avatarView.setImageResource(R.drawable.ic_launcher_foreground)
        if (!photo.isNullOrBlank()) {
            Thread {
                try {
                    val bitmap = BitmapFactory.decodeStream(URL(photo).openStream())
                    runOnUiThread { bitmap?.let { avatarView.setImageBitmap(it) } }
                } catch (e: Exception) {
                    // Mantém o ícone do app como avatar.
                }
            }.start()
        }
    }
}
