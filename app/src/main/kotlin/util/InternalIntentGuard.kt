package com.onlasdan.studio.util

import android.content.Context
import android.content.Intent
import android.util.Log
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Authenticates intents that this app sends to its own exported components.
 *
 * A random per-install token lives in app-private SharedPreferences. [attach]
 * puts it into an outgoing intent and [isTrusted] accepts the intent only when
 * it carries the same token. A sibling app cannot read the private preferences,
 * so it cannot forge the extra on API 31-33, where the public API does not
 * expose the caller uid of an activity start or a broadcast.
 */
object InternalIntentGuard {

    const val EXTRA_TOKEN = "com.onlasdan.studio.extra.INTERNAL_TOKEN"

    private const val TAG = "InternalIntentGuard"
    private const val PREFS_NAME = "internal_launch"
    private const val PREF_KEY_TOKEN = "token"
    private const val TOKEN_BYTES = 32
    private const val HEX_DIGITS = "0123456789abcdef"

    @Volatile
    private var cachedToken: String? = null

    /**
     * Puts the private launch token into [intent]. When the token cannot be
     * created or persisted the intent is sent without it, so the receiving
     * component falls back to unprivileged behaviour.
     */
    fun attach(context: Context, intent: Intent) {
        val token = getOrCreateToken(context)
        if (token == null) {
            Log.e(TAG, "Internal launch token unavailable; privileged extras stay untrusted")
            return
        }
        intent.putExtra(EXTRA_TOKEN, token)
    }

    /**
     * Makes sure this process has loaded (and, if necessary, created) the
     * install token before [isTrusted] is consulted. The alarm scheduler runs
     * in the `:worker` process while the receiver runs in the main process, so
     * a process that first read the private prefs while they were empty must
     * not keep serving that stale snapshot after the other process wrote it.
     */
    fun ensureToken(context: Context) {
        getOrCreateToken(context)
    }

    /**
     * True only when [intent] carries the token stored for this install.
     */
    fun isTrusted(context: Context, intent: Intent?): Boolean {
        val presented = intent?.getStringExtra(EXTRA_TOKEN) ?: return false
        val expected = readToken(context) ?: return false
        return MessageDigest.isEqual(
            presented.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8)
        )
    }

    @Synchronized
    private fun getOrCreateToken(context: Context): String? {
        cachedToken?.let { return it }
        readToken(context)?.let { return it }

        return try {
            val random = ByteArray(TOKEN_BYTES)
            SecureRandom().nextBytes(random)
            val token = random.toHex()
            val written = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_KEY_TOKEN, token)
                .commit()
            if (!written) {
                Log.e(TAG, "Failed to persist internal launch token")
                null
            } else {
                cachedToken = token
                token
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate internal launch token", e)
            null
        }
    }

    private fun readToken(context: Context): String? {
        cachedToken?.let { return it }
        return try {
            val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(PREF_KEY_TOKEN, null)
            if (stored.isNullOrEmpty()) {
                null
            } else {
                cachedToken = stored
                stored
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read internal launch token", e)
            null
        }
    }

    private fun ByteArray.toHex(): String {
        val out = CharArray(size * 2)
        forEachIndexed { index, byte ->
            val value = byte.toInt() and 0xFF
            out[index * 2] = HEX_DIGITS[value ushr 4]
            out[index * 2 + 1] = HEX_DIGITS[value and 0x0F]
        }
        return String(out)
    }
}
