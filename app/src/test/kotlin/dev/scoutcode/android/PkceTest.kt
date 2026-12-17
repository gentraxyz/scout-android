package dev.scoutcode.android

import dev.scoutcode.android.auth.Pkce
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PkceTest {
    @Test
    fun challengeMatchesTheRfcExample() {
        // RFC 7636, appendix B.
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", Pkce.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
    }

    @Test
    fun verifierIsWhatTheSiteAccepts() {
        val verifier = Pkce.random(32)
        assertEquals(43, verifier.length)
        assertTrue(Regex("^[\\w-]{43}$").matches(Pkce.challenge(verifier)))
        assertNotEquals(verifier, Pkce.random(32))
    }
}
