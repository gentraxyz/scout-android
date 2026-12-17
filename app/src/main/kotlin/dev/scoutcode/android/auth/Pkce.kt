package dev.scoutcode.android.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** PKCE (RFC 7636, S256), as the site's /oauth/authorize asks for. */
object Pkce {
    /** `bytes` random bytes as base64url; 32 gives the 43 characters a verifier needs. */
    fun random(bytes: Int): String = encode(ByteArray(bytes).also { SecureRandom().nextBytes(it) })

    fun challenge(verifier: String): String =
        encode(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

    private fun encode(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
}
