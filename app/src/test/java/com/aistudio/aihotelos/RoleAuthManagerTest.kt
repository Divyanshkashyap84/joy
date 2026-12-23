package com.aistudio.aihotelos

import com.aistudio.aihotelos.data.AuthResult
import com.aistudio.aihotelos.data.RoleAuthManager
import com.aistudio.aihotelos.data.RoleAuthStoreState
import com.aistudio.aihotelos.data.StaffRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleAuthManagerTest {

    @Test
    fun allEightDirectoryEmailsMapToExactRolesAndAccessLevels() {
        val expected = listOf(
            "admin@dscyber.in" to (StaffRole.SUPER_ADMIN to "super_admin"),
            "owner@dscyber.in" to (StaffRole.HOTEL_OWNER to "hotel_owner"),
            "manager@dscyber.in" to (StaffRole.GENERAL_MANAGER to "general_manager"),
            "frontdesk@dscyber.in" to (StaffRole.RECEPTIONIST to "receptionist"),
            "accountant@dscyber.in" to (StaffRole.ACCOUNTANT to "accountant"),
            "housekeeping@dscyber.in" to (StaffRole.HOUSEKEEPING to "housekeeping"),
            "restaurant@dscyber.in" to (StaffRole.RESTAURANT_STAFF to "restaurant_staff"),
            "maintenance@dscyber.in" to (StaffRole.MAINTENANCE to "maintenance")
        )
        assertEquals(8, StaffRole.entries.size)
        expected.forEach { (email, pair) ->
            val role = StaffRole.fromEmail(email)
            assertEquals(pair.first, role)
            assertEquals(pair.second, role?.accessLevel)
        }
        // Case-insensitive & whitespace tolerant lookup
        assertEquals(StaffRole.SUPER_ADMIN, StaffRole.fromEmail("  ADMIN@DSCYBER.IN "))
    }

    @Test
    fun hashAndVerifyPassword_usesUniqueSaltsAndConstantTimeMatch() {
        val h1 = RoleAuthManager.hashPassword("TestPass123")
        val h2 = RoleAuthManager.hashPassword("TestPass123")
        assertNotEquals("Each hash must use a unique random salt", h1, h2)
        assertTrue(RoleAuthManager.verifyPassword("TestPass123", h1))
        assertTrue(RoleAuthManager.verifyPassword("TestPass123", h2))
        assertFalse(RoleAuthManager.verifyPassword("WrongPass99", h1))
    }

    @Test
    fun claimInitialPassword_enforcesPolicyAndRefusesOverwrite() {
        val empty = RoleAuthStoreState()

        // Weak password rejected
        val (_, weakRes) = RoleAuthManager.claimInitialPassword(empty, "admin@dscyber.in", "short1", "short1")
        assertTrue(weakRes is AuthResult.Error)

        // Mismatch rejected
        val (_, mismatchRes) = RoleAuthManager.claimInitialPassword(empty, "admin@dscyber.in", "StrongPass1", "StrongPass2")
        assertTrue(mismatchRes is AuthResult.Error)

        // First claim succeeds
        val (claimed, okRes) = RoleAuthManager.claimInitialPassword(empty, "admin@dscyber.in", "StrongPass1", "StrongPass1")
        assertTrue(okRes is AuthResult.Success)
        assertEquals(StaffRole.SUPER_ADMIN, (okRes as AuthResult.Success).role)
        assertTrue(claimed.hasPassword("admin@dscyber.in"))
        assertFalse(claimed.credentialHashes["admin@dscyber.in"]!!.contains("StrongPass1"))

        // Second claim refused (prevents unauthenticated hijack)
        val (_, overwriteRes) = RoleAuthManager.claimInitialPassword(claimed, "admin@dscyber.in", "HijackPass9", "HijackPass9")
        assertTrue(overwriteRes is AuthResult.Error)
    }

    @Test
    fun signIn_locksOutAfterFiveFailuresAndUnlocksAfterCooldown() {
        val (claimed, _) = RoleAuthManager.claimInitialPassword(
            RoleAuthStoreState(),
            "frontdesk@dscyber.in",
            "DeskPass123",
            "DeskPass123"
        )
        var state = claimed.copy(signedInEmail = null, signedInRole = null)
        val startMs = 1_000_000L

        repeat(RoleAuthManager.MAX_FAILED_ATTEMPTS - 1) {
            val (next, res) = RoleAuthManager.signIn(state, "frontdesk@dscyber.in", "BadGuess1", startMs)
            assertTrue(res is AuthResult.Error)
            state = next
        }

        // 5th failure triggers lockout
        val (locked, lockRes) = RoleAuthManager.signIn(state, "frontdesk@dscyber.in", "BadGuess1", startMs)
        assertTrue(lockRes is AuthResult.LockedOut)

        // Even correct password is blocked during cooldown
        val (_, blockedRes) = RoleAuthManager.signIn(locked, "frontdesk@dscyber.in", "DeskPass123", startMs + 5_000L)
        assertTrue(blockedRes is AuthResult.LockedOut)

        // After cooldown expires, correct password succeeds and resets counters
        val (unlocked, successRes) = RoleAuthManager.signIn(locked, "frontdesk@dscyber.in", "DeskPass123", startMs + 31_000L)
        assertTrue(successRes is AuthResult.Success)
        assertEquals(0, unlocked.failedAttempts)
        assertEquals(0L, unlocked.lockoutUntilEpochMs)
    }

    @Test
    fun adminResetPassword_onlyPermitsSuperAdminAndOwner() {
        val base = RoleAuthStoreState()

        val (_, deniedRec) = RoleAuthManager.adminResetPassword(base, StaffRole.RECEPTIONIST, "housekeeping@dscyber.in", "NewPass123")
        assertTrue(deniedRec is AuthResult.Error)

        val (_, deniedGm) = RoleAuthManager.adminResetPassword(base, StaffRole.GENERAL_MANAGER, "housekeeping@dscyber.in", "NewPass123")
        assertTrue(deniedGm is AuthResult.Error)

        val (afterSuper, superOk) = RoleAuthManager.adminResetPassword(base, StaffRole.SUPER_ADMIN, "housekeeping@dscyber.in", "CleanPass12")
        assertTrue(superOk is AuthResult.Success)
        assertTrue(afterSuper.hasPassword("housekeeping@dscyber.in"))

        val (afterOwner, ownerOk) = RoleAuthManager.adminResetPassword(afterSuper, StaffRole.HOTEL_OWNER, "maintenance@dscyber.in", "FixItPass34")
        assertTrue(ownerOk is AuthResult.Success)
        assertTrue(afterOwner.hasPassword("maintenance@dscyber.in"))
    }
}
