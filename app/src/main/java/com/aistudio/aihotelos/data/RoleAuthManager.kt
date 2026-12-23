package com.aistudio.aihotelos.data

import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Result of attempting to sign in or claim a role account password.
 */
sealed interface AuthResult {
    data class Success(val role: StaffRole, val email: String) : AuthResult
    data class NeedsFirstTimeSetup(val role: StaffRole, val email: String) : AuthResult
    data class LockedOut(val remainingSeconds: Int) : AuthResult
    data class Error(val message: String) : AuthResult
}

/**
 * Persistent local credential store state (NEVER holds plaintext passwords).
 * Each claimed account stores only `saltHex:pbkdf2HashHex`.
 */
data class RoleAuthStoreState(
    val credentialHashes: Map<String, String> = emptyMap(), // lowercase email -> "saltHex:hashHex"
    val signedInEmail: String? = null,
    val signedInRole: StaffRole? = null,
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L
) {
    fun hasPassword(email: String): Boolean = credentialHashes.containsKey(email.trim().lowercase())

    fun toJsonString(): String {
        val root = JSONObject()
        val hashesObj = JSONObject()
        credentialHashes.forEach { (email, hash) -> hashesObj.put(email, hash) }
        root.put("hashes", hashesObj)
        if (!signedInEmail.isNullOrBlank()) root.put("signedInEmail", signedInEmail)
        if (signedInRole != null) root.put("signedInRole", signedInRole.name)
        root.put("failedAttempts", failedAttempts)
        root.put("lockoutUntilEpochMs", lockoutUntilEpochMs)
        return root.toString()
    }

    companion object {
        fun fromJsonString(raw: String?): RoleAuthStoreState {
            if (raw.isNullOrBlank()) return RoleAuthStoreState()
            return runCatching {
                val root = JSONObject(raw)
                val hashes = mutableMapOf<String, String>()
                val hObj = root.optJSONObject("hashes")
                if (hObj != null) {
                    val keys = hObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = hObj.optString(k)
                        if (k.isNotBlank() && v.contains(":")) hashes[k] = v
                    }
                }
                val roleRaw = root.optString("signedInRole", "")
                val role = StaffRole.entries.firstOrNull { it.name == roleRaw }
                val email = root.optString("signedInEmail", "").takeIf { it.isNotBlank() }
                RoleAuthStoreState(
                    credentialHashes = hashes,
                    signedInEmail = email,
                    signedInRole = role,
                    failedAttempts = root.optInt("failedAttempts", 0),
                    lockoutUntilEpochMs = root.optLong("lockoutUntilEpochMs", 0L)
                )
            }.getOrDefault(RoleAuthStoreState())
        }
    }
}

/**
 * Pure-Kotlin cryptographic Role-Based Authentication engine.
 *
 * Security safeguards:
 * - Zero hardcoded passwords or pre-seeded plaintext credentials in app code.
 * - Uses PBKDF2-HMAC-SHA256 with 120,000 iterations and a unique 16-byte random salt per account.
 * - Constant-time byte array verification via [MessageDigest.isEqual].
 * - Brute-force lockout: 5 consecutive failed attempts lock sign-in for 30 seconds.
 * - Unclaimed role accounts require one-time password setup (min 8 characters) on first use.
 */
object RoleAuthManager {
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_DURATION_MS = 30_000L

    private val secureRandom = SecureRandom()

    /** Hashes a password with a fresh random salt (`saltHex:hashHex`). */
    fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val derived = deriveKey(password.toCharArray(), salt)
        return "${salt.toHex()}:${derived.toHex()}"
    }

    /** Constant-time password verification against `saltHex:hashHex`. */
    fun verifyPassword(password: String, storedSaltAndHash: String): Boolean {
        val parts = storedSaltAndHash.split(":")
        if (parts.size != 2) return false
        val salt = parts[0].hexToBytesOrNull() ?: return false
        val expected = parts[1].hexToBytesOrNull() ?: return false
        val actual = deriveKey(password.toCharArray(), salt)
        return MessageDigest.isEqual(expected, actual)
    }

    /** Validates a newly chosen password. Returns null if acceptable, or a user-facing reason. */
    fun validateNewPassword(password: String): String? = when {
        password.length < MIN_PASSWORD_LENGTH ->
            "Password must be at least $MIN_PASSWORD_LENGTH characters long."
        password.isBlank() ->
            "Password cannot be blank."
        !password.any { it.isDigit() } || !password.any { it.isLetter() } ->
            "Include at least one letter and one number."
        else -> null
    }

    /**
     * Attempts to sign in an existing directory account.
     * Returns [AuthResult.NeedsFirstTimeSetup] when the account has not been claimed yet.
     */
    fun signIn(
        state: RoleAuthStoreState,
        rawEmail: String,
        password: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Pair<RoleAuthStoreState, AuthResult> {
        val email = rawEmail.trim().lowercase()
        val role = StaffRole.fromEmail(email)
            ?: return state to AuthResult.Error("Unknown account email. Select one of the 8 role accounts.")

        if (state.lockoutUntilEpochMs > nowEpochMs) {
            val secs = (((state.lockoutUntilEpochMs - nowEpochMs) + 999L) / 1000L).toInt().coerceAtLeast(1)
            return state to AuthResult.LockedOut(secs)
        }

        val storedHash = state.credentialHashes[email]
            ?: return state to AuthResult.NeedsFirstTimeSetup(role, email)

        if (password.isBlank()) {
            return state to AuthResult.Error("Enter your password to sign in.")
        }

        return if (verifyPassword(password, storedHash)) {
            val next = state.copy(
                signedInEmail = email,
                signedInRole = role,
                failedAttempts = 0,
                lockoutUntilEpochMs = 0L
            )
            next to AuthResult.Success(role, email)
        } else {
            val fails = state.failedAttempts + 1
            val lockoutUntil = if (fails >= MAX_FAILED_ATTEMPTS) nowEpochMs + LOCKOUT_DURATION_MS else 0L
            val next = state.copy(
                failedAttempts = if (lockoutUntil > 0L) 0 else fails,
                lockoutUntilEpochMs = lockoutUntil
            )
            if (lockoutUntil > 0L) {
                next to AuthResult.LockedOut((LOCKOUT_DURATION_MS / 1000L).toInt())
            } else {
                val left = MAX_FAILED_ATTEMPTS - fails
                next to AuthResult.Error("Incorrect password. $left attempt(s) remaining before cooldown.")
            }
        }
    }

    /**
     * Sets the password for an unclaimed account during first-run setup.
     * Refuses to overwrite an already-claimed account hash.
     */
    fun claimInitialPassword(
        state: RoleAuthStoreState,
        rawEmail: String,
        newPassword: String,
        confirmPassword: String
    ): Pair<RoleAuthStoreState, AuthResult> {
        val email = rawEmail.trim().lowercase()
        val role = StaffRole.fromEmail(email)
            ?: return state to AuthResult.Error("Unknown role email.")

        if (state.hasPassword(email)) {
            return state to AuthResult.Error("This account is already configured. Sign in or ask a Super Admin/Owner to reset it.")
        }
        val validationError = validateNewPassword(newPassword)
        if (validationError != null) return state to AuthResult.Error(validationError)
        if (newPassword != confirmPassword) {
            return state to AuthResult.Error("Passwords do not match.")
        }

        val hash = hashPassword(newPassword)
        val next = state.copy(
            credentialHashes = state.credentialHashes + (email to hash),
            signedInEmail = email,
            signedInRole = role,
            failedAttempts = 0,
            lockoutUntilEpochMs = 0L
        )
        return next to AuthResult.Success(role, email)
    }

    /**
     * Resets/sets a password for any role account (allowed only for Super Admin or Hotel Owner).
     */
    fun adminResetPassword(
        state: RoleAuthStoreState,
        actorRole: StaffRole,
        targetEmail: String,
        newPassword: String
    ): Pair<RoleAuthStoreState, AuthResult> {
        if (actorRole != StaffRole.SUPER_ADMIN && actorRole != StaffRole.HOTEL_OWNER) {
            return state to AuthResult.Error("Only Super Admin or Hotel Owner can reset staff passwords.")
        }
        val email = targetEmail.trim().lowercase()
        val role = StaffRole.fromEmail(email)
            ?: return state to AuthResult.Error("Unknown role email.")
        val validationError = validateNewPassword(newPassword)
        if (validationError != null) return state to AuthResult.Error(validationError)

        val next = state.copy(
            credentialHashes = state.credentialHashes + (email to hashPassword(newPassword))
        )
        return next to AuthResult.Success(role, email)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0 || isEmpty()) return null
        return runCatching {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}
