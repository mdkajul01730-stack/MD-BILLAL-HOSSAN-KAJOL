package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.DirectMessage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class LocalSession(
    val isSignedIn: Boolean = false,
    val userId: String = "local_guest",
    val authMethod: String = "phone",
    val phoneNumber: String = "",
    val email: String = "",
    val displayName: String = "Creator",
    val bio: String = "Free live video & friendly chat",
    val country: String = "Bangladesh",
    val category: String = "Chat",
    val avatarKey: String = "south_asian",
    val customPhotoPath: String = "",
    val discoverable: Boolean = true,
    val online: Boolean = true,
    val preferredLanguage: String = "bn",
    val blockedUids: List<String> = emptyList()
)

class LocalAccountStorage(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSession(): LocalSession {
        val rawBlocked = prefs.getString(KEY_BLOCKED_UIDS, "") ?: ""
        val blocked = rawBlocked.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return LocalSession(
            isSignedIn = prefs.getBoolean(KEY_SIGNED_IN, false),
            userId = prefs.getString(KEY_USER_ID, "local_guest") ?: "local_guest",
            authMethod = prefs.getString(KEY_AUTH_METHOD, "phone") ?: "phone",
            phoneNumber = prefs.getString(KEY_PHONE, "") ?: "",
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            displayName = prefs.getString(KEY_DISPLAY_NAME, "Creator") ?: "Creator",
            bio = prefs.getString(KEY_BIO, "Free live video & friendly chat") ?: "Free live video & friendly chat",
            country = prefs.getString(KEY_COUNTRY, "Bangladesh") ?: "Bangladesh",
            category = prefs.getString(KEY_CATEGORY, "Chat") ?: "Chat",
            avatarKey = prefs.getString(KEY_AVATAR_KEY, "south_asian") ?: "south_asian",
            customPhotoPath = prefs.getString(KEY_CUSTOM_PHOTO_PATH, "") ?: "",
            discoverable = prefs.getBoolean(KEY_DISCOVERABLE, true),
            online = prefs.getBoolean(KEY_ONLINE, true),
            preferredLanguage = prefs.getString(KEY_LANGUAGE, "bn") ?: "bn",
            blockedUids = blocked
        )
    }

    fun signUpWithPhone(displayName: String, phoneNumber: String, languageCode: String): LocalSession {
        val digits = phoneNumber.filter { it.isDigit() }
        val uid = "local_phone_${digits.takeLast(8).ifEmpty { UUID.randomUUID().toString().take(6) }}"
        val existing = loadSession()
        val updated = existing.copy(
            isSignedIn = true,
            userId = uid,
            authMethod = "phone",
            phoneNumber = phoneNumber.trim(),
            displayName = displayName.trim().ifBlank { "Creator" }.take(60),
            preferredLanguage = if (languageCode == "en") "en" else "bn",
            online = true
        )
        saveSession(updated)
        return updated
    }

    fun signUpWithGmail(displayName: String, gmail: String, languageCode: String): LocalSession {
        val cleanMail = gmail.trim().lowercase()
        val slug = cleanMail.substringBefore("@").filter { it.isLetterOrDigit() }.take(12)
        val uid = "local_gmail_${slug.ifEmpty { UUID.randomUUID().toString().take(6) }}"
        val existing = loadSession()
        val updated = existing.copy(
            isSignedIn = true,
            userId = uid,
            authMethod = "gmail",
            email = cleanMail,
            displayName = displayName.trim().ifBlank { "Creator" }.take(60),
            preferredLanguage = if (languageCode == "en") "en" else "bn",
            online = true
        )
        saveSession(updated)
        return updated
    }

    fun signOutSession() {
        prefs.edit()
            .putBoolean(KEY_SIGNED_IN, false)
            .putBoolean(KEY_ONLINE, false)
            .apply()
    }

    fun saveSession(session: LocalSession) {
        prefs.edit()
            .putBoolean(KEY_SIGNED_IN, session.isSignedIn)
            .putString(KEY_USER_ID, session.userId)
            .putString(KEY_AUTH_METHOD, session.authMethod)
            .putString(KEY_PHONE, session.phoneNumber)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_DISPLAY_NAME, session.displayName)
            .putString(KEY_BIO, session.bio)
            .putString(KEY_COUNTRY, session.country)
            .putString(KEY_CATEGORY, session.category)
            .putString(KEY_AVATAR_KEY, session.avatarKey)
            .putString(KEY_CUSTOM_PHOTO_PATH, session.customPhotoPath)
            .putBoolean(KEY_DISCOVERABLE, session.discoverable)
            .putBoolean(KEY_ONLINE, session.online)
            .putString(KEY_LANGUAGE, session.preferredLanguage)
            .putString(KEY_BLOCKED_UIDS, session.blockedUids.joinToString(","))
            .apply()
    }

    fun saveProfilePhoto(uri: Uri): Result<String> {
        return runCatching {
            val destFile = File(appContext.filesDir, "my_profile_avatar.jpg")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: error("Could not read selected image")
            val path = destFile.absolutePath
            prefs.edit().putString(KEY_CUSTOM_PHOTO_PATH, path).apply()
            path
        }
    }

    fun clearProfilePhoto() {
        val current = prefs.getString(KEY_CUSTOM_PHOTO_PATH, "") ?: ""
        if (current.isNotBlank()) {
            runCatching { File(current).delete() }
        }
        prefs.edit().putString(KEY_CUSTOM_PHOTO_PATH, "").apply()
    }

    fun loadDirectChats(): Map<String, List<DirectMessage>> {
        val raw = prefs.getString(KEY_DIRECT_CHATS_JSON, null)
        if (raw.isNullOrBlank()) {
            val seeded = seedStarterChats()
            saveDirectChats(seeded)
            return seeded
        }
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, List<DirectMessage>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val peerId = keys.next()
                val arr = root.optJSONArray(peerId) ?: continue
                val list = mutableListOf<DirectMessage>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    list.add(
                        DirectMessage(
                            id = obj.optString("id"),
                            peerId = obj.optString("peerId", peerId),
                            peerName = obj.optString("peerName"),
                            peerCoverKey = obj.optString("peerCoverKey", "south_asian"),
                            senderId = obj.optString("senderId"),
                            text = obj.optString("text"),
                            timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                            isOutgoing = obj.optBoolean("isOutgoing", false)
                        )
                    )
                }
                if (list.isNotEmpty()) {
                    result[peerId] = list
                }
            }
            result
        }.getOrElse { emptyMap() }
    }

    fun saveDirectChats(chats: Map<String, List<DirectMessage>>) {
        val root = JSONObject()
        chats.forEach { (peerId, messages) ->
            val arr = JSONArray()
            messages.takeLast(100).forEach { msg ->
                val obj = JSONObject().apply {
                    put("id", msg.id)
                    put("peerId", msg.peerId)
                    put("peerName", msg.peerName)
                    put("peerCoverKey", msg.peerCoverKey)
                    put("senderId", msg.senderId)
                    put("text", msg.text)
                    put("timestampMillis", msg.timestampMillis)
                    put("isOutgoing", msg.isOutgoing)
                }
                arr.put(obj)
            }
            root.put(peerId, arr)
        }
        prefs.edit().putString(KEY_DIRECT_CHATS_JSON, root.toString()).apply()
    }

    private fun seedStarterChats(): Map<String, List<DirectMessage>> {
        val now = System.currentTimeMillis()
        val starters = CommunityDirectoryData.creators.take(3)
        val map = mutableMapOf<String, List<DirectMessage>>()
        starters.forEachIndexed { index, creator ->
            val greeting = when (index) {
                0 -> "হ্যালো! আমি এখন অনলাইনে আছি, চাইলে ফ্রি ভিডিও কল বা চ্যাট করতে পারেন 😊"
                1 -> "Hey there! Join my live hangout or drop a quick hi anytime ✨"
                else -> "স্বাগতম LumoLive-এ! কেমন আছেন?"
            }
            map[creator.id] = listOf(
                DirectMessage(
                    id = "seed_${creator.id}_1",
                    peerId = creator.id,
                    peerName = creator.name,
                    peerCoverKey = creator.coverKey,
                    senderId = creator.id,
                    text = greeting,
                    timestampMillis = now - ((index + 1) * 320_000L),
                    isOutgoing = false
                )
            )
        }
        return map
    }

    private companion object {
        const val PREFS_NAME = "lumolive_local_prefs"
        const val KEY_SIGNED_IN = "signed_in"
        const val KEY_USER_ID = "user_id"
        const val KEY_AUTH_METHOD = "auth_method"
        const val KEY_PHONE = "phone_number"
        const val KEY_EMAIL = "email"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_BIO = "bio"
        const val KEY_COUNTRY = "country"
        const val KEY_CATEGORY = "category"
        const val KEY_AVATAR_KEY = "avatar_key"
        const val KEY_CUSTOM_PHOTO_PATH = "custom_photo_path"
        const val KEY_DISCOVERABLE = "discoverable"
        const val KEY_ONLINE = "online"
        const val KEY_LANGUAGE = "preferred_language"
        const val KEY_BLOCKED_UIDS = "blocked_uids"
        const val KEY_DIRECT_CHATS_JSON = "direct_chats_json"
    }
}
