package co.swipey.claudewidget.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class AuthRepository(private val context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs by lazy {
        EncryptedSharedPreferences.create(
            context,
            "claude_auth",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveKey(key: String) {
        prefs.edit().putString(KEY_API_KEY, key).apply()
    }

    fun getKey(): String? = prefs.getString(KEY_API_KEY, null)

    fun hasKey(): Boolean = getKey() != null

    fun clearKey() {
        prefs.edit().remove(KEY_API_KEY).apply()
    }

    fun hasSeenOnboarding(): Boolean = prefs.getBoolean(KEY_ONBOARDING_SEEN, false)

    fun markOnboardingSeen() {
        prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, true).apply()
    }

    companion object {
        private const val KEY_API_KEY = "api_key"
        private const val KEY_ONBOARDING_SEEN = "onboarding_seen"
    }
}
