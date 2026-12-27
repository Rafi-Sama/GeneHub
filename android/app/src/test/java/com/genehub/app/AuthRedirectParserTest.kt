package com.genehub.app

import com.genehub.app.data.api.AuthRedirectParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthRedirectParserTest {

    @Test
    fun extractsSessionCookieFromSetCookieHeaders() {
        val headers = listOf(
            "other=abc; Path=/",
            "geno_session=tok_1234567890; Path=/; HttpOnly; Secure; SameSite=lax"
        )
        assertEquals("tok_1234567890", AuthRedirectParser.extractSessionToken(headers))
    }

    @Test
    fun returnsNullForDeletedOrMissingCookie() {
        assertNull(AuthRedirectParser.extractSessionToken(listOf("geno_session=deleted; Path=/")))
        assertNull(AuthRedirectParser.extractSessionToken(emptyList()))
    }

    @Test
    fun parsesRedirectQueryAndFriendlyError() {
        val params = AuthRedirectParser.parseRedirectQuery(
            "https://genehub.vercel.app/login?error=invalid_credentials&message=Wrong%20password"
        )
        assertEquals("invalid_credentials", params["error"])
        assertEquals("Wrong password", AuthRedirectParser.friendlyAuthError(params))
    }

    @Test
    fun mapsKnownErrorCodes() {
        assertEquals(
            "Invalid email or password.",
            AuthRedirectParser.friendlyAuthError(mapOf("error" to "invalid_credentials"))
        )
        assertNull(AuthRedirectParser.friendlyAuthError(emptyMap()))
    }
}
