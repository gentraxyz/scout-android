package dev.scoutcode.android.auth

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.browser.customtabs.CustomTabsIntent
import dev.scoutcode.android.api.ScoutApi

/**
 * Browser sign-in: OAuth with PKCE, like the desktop app's, except the browser comes back through the app's own
 * address instead of a loopback port (ANDROID_CLIENT_ID and ANDROID_REDIRECT in the site's src/lib/oauth.ts).
 */
object SignIn {
    const val SCHEME = "dev.scoutcode.android"
    private const val CLIENT_ID = "scout-android"
    private const val REDIRECT = "$SCHEME:/oauth"

    sealed interface Result {
        data class Code(val code: String, val verifier: String) : Result
        data object Cancelled : Result
        data object Mismatch : Result
        /** Nothing was waiting for this answer: an old link, or one already used. */
        data object Stale : Result
    }

    // Kept on disk, not in memory: Android may end the app while the browser is in front.
    private fun pending(context: Context) = context.getSharedPreferences("sign-in", Context.MODE_PRIVATE)

    /** Opens the consent page in a browser tab. */
    fun start(context: Context) {
        val verifier = Pkce.random(32)
        val state = Pkce.random(16)
        pending(context).edit().putString("verifier", verifier).putString("state", state).apply()
        val url = Uri.parse("${ScoutApi.SITE}/oauth/authorize").buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", CLIENT_ID)
            .appendQueryParameter("redirect_uri", REDIRECT)
            .appendQueryParameter("code_challenge", Pkce.challenge(verifier))
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("state", state)
            .appendQueryParameter("device", Build.MODEL.orEmpty().take(40))
            .build()
        CustomTabsIntent.Builder().build().launchUrl(context, url)
    }

    /** Reads the address the browser came back to. A request is answered once. */
    fun answer(context: Context, uri: Uri): Result {
        val prefs = pending(context)
        val state = prefs.getString("state", null)
        val verifier = prefs.getString("verifier", null)
        if (state == null || verifier == null) return Result.Stale
        prefs.edit().clear().apply()
        if (uri.getQueryParameter("state") != state) return Result.Mismatch
        if (uri.getQueryParameter("error") != null) return Result.Cancelled
        val code = uri.getQueryParameter("code") ?: return Result.Mismatch
        return Result.Code(code, verifier)
    }

    suspend fun exchange(code: Result.Code): Account = ScoutApi.exchange(code.code, code.verifier, CLIENT_ID, REDIRECT)
}
