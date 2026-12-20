package org.voidkit.guard.server

internal object GuardPolicy {
    fun allowBan(code: String) = code == "cheat_detected"

    fun salt(configured: String, existingDb: Boolean): String {
        if (configured.isNotEmpty() || existingDb) return configured
        val bytes = ByteArray(32)
        java.security.SecureRandom().nextBytes(bytes)
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun validExpiry(value: Long, now: Long) = value == 0L || value > now
}
