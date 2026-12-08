package com.example.ternakku.domain.validation

/**
 * Hasil validasi terstruktur untuk form Register.
 *
 * Keamanan: Nilai password sengaja TIDAK disimpan di objek hasil validasi
 * maupun disisipkan ke dalam pesan error untuk mencegah kebocoran kredensial.
 */
data class RegisterValidationResult(
    val sanitizedUsername: String,
    val sanitizedEmail: String,
    val usernameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null
) {
    val isValid: Boolean
        get() = usernameError == null && emailError == null && passwordError == null
}

/**
 * Hasil validasi terstruktur untuk form Login.
 *
 * Keamanan: Nilai password sengaja TIDAK disimpan di objek hasil validasi
 * maupun disisipkan ke dalam pesan error.
 */
data class LoginValidationResult(
    val sanitizedEmail: String,
    val emailError: String? = null,
    val passwordError: String? = null
) {
    val isValid: Boolean
        get() = emailError == null && passwordError == null
}

/**
 * Validator autentikasi (Register & Login) sesuai aturan kontrak API `/api/v1/auth`.
 */
object AuthValidator {

    private val WHITESPACE_REGEX = Regex("\\s")
    private val EMAIL_LOCAL_PART_REGEX = Regex("^[A-Za-z0-9!#$%&'*+/=?^_`{|}~.-]+$")
    private val EMAIL_DOMAIN_LABEL_REGEX = Regex("^[A-Za-z0-9-]+$")
    private val EMAIL_TLD_REGEX = Regex("^[A-Za-z]{2,}$")

    private const val MIN_USERNAME_LENGTH = 3
    private const val MIN_REGISTER_PASSWORD_LENGTH = 8

    /**
     * Memvalidasi input Register (`POST /api/v1/auth/register`):
     * - `username`: di-trim, wajib diisi, minimal 3 karakter, tidak mengandung spasi.
     * - `email`: di-trim, wajib diisi, berformat email valid.
     * - `password`: wajib diisi (tidak kosong/whitespace-only) dan minimal 8 karakter.
     */
    fun validateRegister(
        username: String,
        email: String,
        password: String
    ): RegisterValidationResult {
        val trimmedUsername = username.trim()
        val trimmedEmail = email.trim()

        val usernameError = when {
            trimmedUsername.isEmpty() -> "Username wajib diisi"
            WHITESPACE_REGEX.containsMatchIn(trimmedUsername) -> "Username tidak boleh mengandung spasi"
            trimmedUsername.length < MIN_USERNAME_LENGTH -> "Username minimal 3 karakter"
            else -> null
        }

        val emailError = validateEmailField(trimmedEmail)

        val passwordError = when {
            password.isBlank() -> "Password wajib diisi"
            password.length < MIN_REGISTER_PASSWORD_LENGTH -> "Password minimal 8 karakter"
            else -> null
        }

        return RegisterValidationResult(
            sanitizedUsername = trimmedUsername,
            sanitizedEmail = trimmedEmail,
            usernameError = usernameError,
            emailError = emailError,
            passwordError = passwordError
        )
    }

    /**
     * Memvalidasi input Login (`POST /api/v1/auth/login`):
     * - `email`: di-trim, wajib diisi, berformat email valid (backend login tidak menggunakan username).
     * - `password`: wajib diisi (tidak kosong/whitespace-only).
     */
    fun validateLogin(
        email: String,
        password: String
    ): LoginValidationResult {
        val trimmedEmail = email.trim()

        val emailError = validateEmailField(trimmedEmail)
        val passwordError = if (password.isBlank()) {
            "Password wajib diisi"
        } else {
            null
        }

        return LoginValidationResult(
            sanitizedEmail = trimmedEmail,
            emailError = emailError,
            passwordError = passwordError
        )
    }

    private fun validateEmailField(trimmedEmail: String): String? {
        return when {
            trimmedEmail.isEmpty() -> "Email wajib diisi"
            !isValidEmailFormat(trimmedEmail) -> "Format email salah"
            else -> null
        }
    }

    /**
     * Validasi format email murni Kotlin (bebas ketergantungan `android.util.Patterns`
     * agar deterministik di JVM unit test maupun runtime Android).
     */
    internal fun isValidEmailFormat(email: String): Boolean {
        if (email.isEmpty() || WHITESPACE_REGEX.containsMatchIn(email)) return false

        val parts = email.split('@')
        if (parts.size != 2) return false

        val localPart = parts[0]
        val domainPart = parts[1]

        if (localPart.isEmpty() || localPart.length > 64) return false
        if (localPart.startsWith('.') || localPart.endsWith('.') || localPart.contains("..")) return false
        if (!EMAIL_LOCAL_PART_REGEX.matches(localPart)) return false

        if (domainPart.isEmpty() || domainPart.length > 255) return false
        val domainLabels = domainPart.split('.')
        if (domainLabels.size < 2) return false

        for (label in domainLabels) {
            if (label.isEmpty() || label.length > 63) return false
            if (label.startsWith('-') || label.endsWith('-')) return false
            if (!EMAIL_DOMAIN_LABEL_REGEX.matches(label)) return false
        }

        val tld = domainLabels.last()
        return EMAIL_TLD_REGEX.matches(tld)
    }
}
