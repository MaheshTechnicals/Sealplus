package com.junkfood.seal.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    private val timeout = 5 * 60_000L

    @Test
    fun recentUnlockIsStillValid() {
        assertFalse(isAuthExpired(sinceAuthWall = 60_000, sinceAuthElapsed = 60_000, timeout))
        assertTrue(isAuthExpired(sinceAuthWall = timeout + 1, sinceAuthElapsed = timeout + 1, timeout))
    }

    @Test
    fun movingTheClockBackDoesNotKeepTheAppUnlocked() {
        assertTrue(isAuthExpired(sinceAuthWall = -1, sinceAuthElapsed = 60_000, timeout))
        assertTrue(isAuthExpired(sinceAuthWall = 60_000, sinceAuthElapsed = timeout * 3, timeout))
    }

    @Test
    fun aRestartOfThePhoneLocksTheApp() {
        // The time since boot starts again, so it is lower than at the last unlock.
        assertTrue(isAuthExpired(sinceAuthWall = 60_000, sinceAuthElapsed = -500_000, timeout))
    }

    @Test
    fun lockoutCountsDownAndEnds() {
        assertEquals(30_000, lockoutMillisLeft(1_000, 31_000, nowElapsed = 1_000, nowWall = 1_000))
        assertEquals(10_000, lockoutMillisLeft(1_000, 31_000, nowElapsed = 21_000, nowWall = 0))
        assertEquals(0, lockoutMillisLeft(1_000, 31_000, nowElapsed = 90_000, nowWall = 0))
    }

    @Test
    fun lockoutCannotBeSkippedOrStretchedByTheClock() {
        // Clock moved forward: still 20 s left.
        assertEquals(20_000, lockoutMillisLeft(1_000, 31_000, nowElapsed = 11_000, nowWall = 9_999_999))
        // Restarted phone and clock moved back: never more than the normal wait.
        assertEquals(30_000, lockoutMillisLeft(50_000, 31_000, nowElapsed = 100, nowWall = -9_999_999))
    }

    @Test
    fun notificationChannelFollowsTheSwitches() {
        fun id(sound: Boolean, kind: Boolean, vibrate: Boolean) =
            resultAlert(isError = false, soundEnabled = sound, kindEnabled = kind, vibrate = vibrate, light = false).channelId
        assertTrue(id(sound = true, kind = true, vibrate = false).endsWith("success_sound"))
        assertTrue(id(sound = true, kind = false, vibrate = true).endsWith("success_vibrate"))
        assertTrue(id(sound = false, kind = true, vibrate = true).endsWith("success"))
    }
}
