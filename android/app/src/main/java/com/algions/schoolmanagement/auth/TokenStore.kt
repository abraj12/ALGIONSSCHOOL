package com.algions.schoolmanagement.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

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
 * state in an AES-256-GCM-encrypted preferences file (Android Keystore).
 * Never logs secrets or FIDs.
 */
class TokenStore(context: Context) : InstallationStateStore {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences = run {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            appContext,
            "algions_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun save(session: TeacherSession) {
        prefs.edit {
            putString(KEY_TOKEN, session.token)
            putString(KEY_TEACHER_ID, session.teacherId)
            putString(KEY_FULL_NAME, session.fullName)
            putString(KEY_EMAIL, session.email)
            putString(KEY_ROLE, session.role)
        }
    }

    fun load(): TeacherSession? {
        val token = prefs.getString(KEY_TOKEN, null) ?: return null
        val teacherId = prefs.getString(KEY_TEACHER_ID, null) ?: return null
        val fullName = prefs.getString(KEY_FULL_NAME, null) ?: return null
        val email = prefs.getString(KEY_EMAIL, null) ?: return null
        val role = prefs.getString(KEY_ROLE, "TEACHER") ?: "TEACHER"
        return TeacherSession(token, teacherId, fullName, email, role)
    }

    override fun currentSession(): TeacherSession? = load()

    /**
     * Clears only the active teacher session so a subsequent teacher login on
     * the same device can re-associate the known Firebase Installation ID.
     */
    fun clear() {
        val knownFid = prefs.getString(KEY_KNOWN_FID, null)
        prefs.edit {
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

    override fun savePendingFid(fid: String) {
        val normalized = fid.trim()
        if (normalized.isEmpty()) return
        prefs.edit {
            putString(KEY_KNOWN_FID, normalized)
            putString(KEY_PENDING_FID, normalized)
            remove(KEY_SYNCED_TEACHER_ID)
        }
    }

    override fun getPendingFid(): String? = prefs.getString(KEY_PENDING_FID, null)

    override fun getKnownFid(): String? = prefs.getString(KEY_KNOWN_FID, null)

    override fun getSyncedTeacherId(): String? = prefs.getString(KEY_SYNCED_TEACHER_ID, null)

    override fun markFidSynced(fid: String, teacherId: String) {
        prefs.edit {
            putString(KEY_KNOWN_FID, fid)
            putString(KEY_SYNCED_TEACHER_ID, teacherId)
            remove(KEY_PENDING_FID)
        }
    }

    override fun clearFidSyncForLogout() {
        val knownFid = prefs.getString(KEY_KNOWN_FID, null)
        prefs.edit {
            remove(KEY_SYNCED_TEACHER_ID)
            if (!knownFid.isNullOrBlank()) {
                putString(KEY_PENDING_FID, knownFid)
            }
        }
    }

    fun isNotificationPrePromptDismissed(): Boolean =
        prefs.getBoolean(KEY_NOTIF_PROMPT_DISMISSED, false)

    fun setNotificationPrePromptDismissed(dismissed: Boolean) {
        prefs.edit {
            putBoolean(KEY_NOTIF_PROMPT_DISMISSED, dismissed)
        }
    }

    companion object {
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
