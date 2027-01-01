package vip.sowhat.tilo.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import vip.sowhat.tilo.core.model.validation.AuthRules

class AuthRulesTest {

    @Test
    fun username_acceptsValid() {
        assertNull(AuthRules.usernameError("hunter"))
        assertNull(AuthRules.usernameError("abc_123"))
        assertNull(AuthRules.usernameError("a".repeat(32)))
        assertNull(AuthRules.usernameError("A1_b"))
    }

    @Test
    fun username_rejectsInvalid() {
        assertEquals(AuthRules.MSG_USERNAME_EMPTY, AuthRules.usernameError(""))
        assertEquals(AuthRules.MSG_USERNAME_INVALID, AuthRules.usernameError("ab"))
        assertEquals(AuthRules.MSG_USERNAME_INVALID, AuthRules.usernameError("a".repeat(33)))
        assertEquals(AuthRules.MSG_USERNAME_INVALID, AuthRules.usernameError("has space"))
        assertEquals(AuthRules.MSG_USERNAME_INVALID, AuthRules.usernameError("user-name"))
        assertEquals(AuthRules.MSG_USERNAME_INVALID, AuthRules.usernameError("用户名"))
    }

    @Test
    fun password_accepts8to16() {
        assertNull(AuthRules.passwordError("12345678"))
        assertNull(AuthRules.passwordError("a".repeat(16)))
        assertNull(AuthRules.passwordError("passw0rd!"))
    }

    @Test
    fun password_rejectsOutOfRange() {
        assertEquals(AuthRules.MSG_PASSWORD_EMPTY, AuthRules.passwordError(""))
        assertEquals(AuthRules.MSG_PASSWORD_INVALID, AuthRules.passwordError("1234567"))
        assertEquals(AuthRules.MSG_PASSWORD_INVALID, AuthRules.passwordError("a".repeat(17)))
    }
}
