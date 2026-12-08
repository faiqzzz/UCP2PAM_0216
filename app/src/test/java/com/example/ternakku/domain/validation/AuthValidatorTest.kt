package com.example.ternakku.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun validateRegister_validInputs_returnsValidAndTrimmedFields() {
        val result = AuthValidator.validateRegister(
            username = "  qa_ucp2_test  ",
            email = "  qaucp2test@ternakku.local  ",
            password = "PasswordAman123"
        )

        assertTrue(result.isValid)
        assertEquals("qa_ucp2_test", result.sanitizedUsername)
        assertEquals("qaucp2test@ternakku.local", result.sanitizedEmail)
        assertNull(result.usernameError)
        assertNull(result.emailError)
        assertNull(result.passwordError)
    }

    @Test
    fun validateRegister_emptyRequiredFields_returnsFieldErrors() {
        val result = AuthValidator.validateRegister(
            username = "",
            email = "",
            password = ""
        )

        assertFalse(result.isValid)
        assertNotNull(result.usernameError)
        assertNotNull(result.emailError)
        assertNotNull(result.passwordError)
    }

    @Test
    fun validateRegister_whitespaceOnlyInputs_returnsRequiredErrors() {
        val result = AuthValidator.validateRegister(
            username = "   ",
            email = "   ",
            password = "          "
        )

        assertFalse(result.isValid)
        assertNotNull(result.usernameError)
        assertNotNull(result.emailError)
        assertNotNull(result.passwordError)
    }

    @Test
    fun validateRegister_usernameTooShortOrContainsSpace_returnsError() {
        val tooShort = AuthValidator.validateRegister(
            username = "ab",
            email = "user@ternakku.com",
            password = "Password123"
        )
        assertFalse(tooShort.isValid)
        assertNotNull(tooShort.usernameError)

        val withInternalSpace = AuthValidator.validateRegister(
            username = "peternak muda",
            email = "user@ternakku.com",
            password = "Password123"
        )
        assertFalse(withInternalSpace.isValid)
        assertNotNull(withInternalSpace.usernameError)
    }

    @Test
    fun validateRegister_invalidEmailOrShortPassword_returnsSpecificErrors() {
        val result = AuthValidator.validateRegister(
            username = "peternak01",
            email = "format-email-salah",
            password = "short"
        )

        assertFalse(result.isValid)
        assertNull(result.usernameError)
        assertNotNull(result.emailError)
        assertNotNull(result.passwordError)
    }

    @Test
    fun validateLogin_validCredentials_returnsValidAndTrimsEmail() {
        val result = AuthValidator.validateLogin(
            email = "  peternak@ternakku.id  ",
            password = "secretPassword"
        )

        assertTrue(result.isValid)
        assertEquals("peternak@ternakku.id", result.sanitizedEmail)
        assertNull(result.emailError)
        assertNull(result.passwordError)
    }

    @Test
    fun validateLogin_emptyOrWhitespaceOrInvalidEmail_returnsFieldErrors() {
        val emptyFields = AuthValidator.validateLogin(email = "", password = "")
        assertFalse(emptyFields.isValid)
        assertNotNull(emptyFields.emailError)
        assertNotNull(emptyFields.passwordError)

        val whitespaceFields = AuthValidator.validateLogin(email = "   ", password = "   ")
        assertFalse(whitespaceFields.isValid)
        assertNotNull(whitespaceFields.emailError)
        assertNotNull(whitespaceFields.passwordError)

        val badEmail = AuthValidator.validateLogin(email = "user@", password = "validPassword")
        assertFalse(badEmail.isValid)
        assertNotNull(badEmail.emailError)
        assertNull(badEmail.passwordError)
    }

    @Test
    fun authValidators_neverLeakPasswordIntoErrorsOrToString() {
        val sensitiveShort = "S3cr3t!"
        val registerResult = AuthValidator.validateRegister(
            username = "peternak",
            email = "peternak@ternakku.id",
            password = sensitiveShort
        )

        assertFalse(registerResult.isValid)
        assertFalse(registerResult.passwordError.orEmpty().contains(sensitiveShort))
        assertFalse(registerResult.toString().contains(sensitiveShort))

        val sensitiveValid = "SuperSecretPass99!"
        val loginResult = AuthValidator.validateLogin(
            email = "bad-email",
            password = sensitiveValid
        )

        assertFalse(loginResult.isValid)
        assertFalse(loginResult.emailError.orEmpty().contains(sensitiveValid))
        assertFalse(loginResult.toString().contains(sensitiveValid))
    }
}
