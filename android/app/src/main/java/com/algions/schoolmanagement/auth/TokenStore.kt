package com.algions.schoolmanagement.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File
import java.security.GeneralSecurityException
import java.security.KeyStore

data class TeacherSession(
    val token: String,
    val teacherId: String,
    val fullName: String,
    val email: String,
    val role: String,
)

/**
 * Abstraction for installation/notification local persistence so coordination
 * logic can be verified in plain JVM unit tests without Android Keystore.
 */
interface InstallationStateStore {
    fun currentSession(): TeacherSession?
    fun savePendingFid(fid: String)
    fun getPendingFid(): String?
    fun getKnownFid(): String?
    fun getSyncedTeacherId(): String?
    fun markFidSynced(fid: String, teacherId: String)
    fun clearFidSyncForLogout()
}

/**
 * Stores the JWT, signed-in teacher profile, and Firebase Installation ID sync
 * state in AES-256-GCM encrypted preferences backed by Android Keystore.
 * Recovers cleanly from corrupted Keystore / restored backup state instead of
 * crashing at app startup, and never logs tokens, passwords, or FIDs.
 */
class TokenStore(context: Context) : InstallationStateStore {

    private val appContext = context.applicationContext
    private val prefsLock = Any()

    @Volatile
    private var prefsInstance: SharedPreferences? = null

    @Volatile
    private var cachedSession: TeacherSession? = null

    @Volatile
    private var sessionLoaded = false

    private fun getPrefs(): SharedPreferences {
        prefsInstance?.let { return it }
        synchronized(prefsLock) {
            prefsInstance?.let { return it }
            val created = openOrRecoverEncryptedPrefs()
            prefsInstance = created
            return created
        }
    }

    private fun openOrRecoverEncryptedPrefs(): SharedPreferences {
        return try {
            createEncryptedPrefs()
        } catch (_: GeneralSecurityException) {
            resetCorruptedKeystoreState()
            createEncryptedPrefs()
        } catch (_: IllegalStateException) {
            resetCorruptedKeystoreState()
            createEncryptedPrefs()
        }
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private fun resetCorruptedKeystoreState() {
        runCatching {
            appContext.deleteSharedPreferences(PREFS_FILE_NAME)
        }
        runCatching {
            val sharedPrefsFile = File(appContext.applicationInfo.dataDir, "shared_prefs/$PREFS_FILE_NAME.xml")
            if (sharedPrefsFile.exists()) {
                sharedPrefsFile.delete()
            }
        }
        runCatching {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            if (keyStore.containsAlias(MasterKey.DEFAULT_MASTER_KEY_ALIAS)) {
                keyStore.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
            }
        }
    }

    fun save(session: TeacherSession) {
        synchronized(prefsLock) {
            cachedSession = session
            sessionLoaded = true
            getPrefs().edit {
                putString(KEY_TOKEN, session.token)
                putString(KEY_TEACHER_ID, session.teacherId)
                putString(KEY_FULL_NAME, session.fullName)
                putString(KEY_EMAIL, session.email)
                putString(KEY_ROLE, session.role)
            }
        }
    }

    fun load(): TeacherSession? {
        if (sessionLoaded) return cachedSession
        synchronized(prefsLock) {
            if (sessionLoaded) return cachedSession
            val p = getPrefs()
            val token = p.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }
            val teacherId = p.getString(KEY_TEACHER_ID, null)?.takeIf { it.isNotBlank() }
            val fullName = p.getString(KEY_FULL_NAME, null)
            val email = p.getString(KEY_EMAIL, null)
            val loaded = if (token != null && teacherId != null && fullName != null && email != null) {
                TeacherSession(
                    token = token,
                    teacherId = teacherId,
                    fullName = fullName,
                    email = email,
                    role = p.getString(KEY_ROLE, "TEACHER") ?: "TEACHER",
                )
            } else {
                null
            }
            cachedSession = loaded
            sessionLoaded = true
            return loaded
        }
    }

    override fun currentSession(): TeacherSession? = load()

    /**
     * Clears only the active teacher session so a subsequent teacher login on
     * the same device can re-associate the known Firebase Installation ID.
     */
    fun clear() {
        synchronized(prefsLock) {
            cachedSession = null
            sessionLoaded = true
            val p = getPrefs()
            val knownFid = p.getString(KEY_KNOWN_FID, null)
            p.edit {
                remove(KEY_TOKEN)
                remove(KEY_TEACHER_ID)
                remove(KEY_FULL_NAME)
                remove(KEY_EMAIL)
                remove(KEY_ROLE)
                remove(KEY_SYNCED_TEACHER_ID)
                if (!knownFid.isNullOrBlank()) {
                    putString(KEY_PENDING_FID, knownFid)
                }
            }
        }
    }

    override fun savePendingFid(fid: String) {
        val normalized = fid.trim()
        if (normalized.isEmpty()) return
        synchronized(prefsLock) {
            getPrefs().edit {
                putString(KEY_KNOWN_FID, normalized)
                putString(KEY_PENDING_FID, normalized)
                remove(KEY_SYNCED_TEACHER_ID)
            }
        }
    }

    override fun getPendingFid(): String? = getPrefs().getString(KEY_PENDING_FID, null)

    override fun getKnownFid(): String? = getPrefs().getString(KEY_KNOWN_FID, null)

    override fun getSyncedTeacherId(): String? = getPrefs().getString(KEY_SYNCED_TEACHER_ID, null)

    override fun markFidSynced(fid: String, teacherId: String) {
        synchronized(prefsLock) {
            getPrefs().edit {
                putString(KEY_KNOWN_FID, fid)
                putString(KEY_SYNCED_TEACHER_ID, teacherId)
                remove(KEY_PENDING_FID)
            }
        }
    }

    override fun clearFidSyncForLogout() {
        synchronized(prefsLock) {
            val p = getPrefs()
            val knownFid = p.getString(KEY_KNOWN_FID, null)
            p.edit {
                remove(KEY_SYNCED_TEACHER_ID)
                if (!knownFid.isNullOrBlank()) {
                    putString(KEY_PENDING_FID, knownFid)
                }
            }
        }
    }

    fun isNotificationPrePromptDismissed(): Boolean =
        getPrefs().getBoolean(KEY_NOTIF_PROMPT_DISMISSED, false)

    fun setNotificationPrePromptDismissed(dismissed: Boolean) {
        synchronized(prefsLock) {
            getPrefs().edit {
                putBoolean(KEY_NOTIF_PROMPT_DISMISSED, dismissed)
            }
        }
    }

    companion object {
        private const val PREFS_FILE_NAME = "algions_secure_prefs"
        private const val KEY_TOKEN = "jwt_token"
        private const val KEY_TEACHER_ID = "teacher_id"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_EMAIL = "email"
        private const val KEY_ROLE = "role"
        private const val KEY_KNOWN_FID = "fcm_known_fid"
        private const val KEY_PENDING_FID = "fcm_pending_fid"
        private const val KEY_SYNCED_TEACHER_ID = "fcm_synced_teacher_id"
        private const val KEY_NOTIF_PROMPT_DISMISSED = "notif_preprompt_dismissed"
    }
}
