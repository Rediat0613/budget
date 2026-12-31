package app.budget.et

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockTest {
    private val lock = Lock()

    @Test
    fun starts_locked() {
        lock.onReturn(isOn = true, now = 5)
        assertTrue(lock.isLocked)
    }

    @Test
    fun stays_open_when_the_lock_is_off() {
        lock.onReturn(isOn = false, now = 5)
        assertFalse(lock.isLocked)
        lock.onLeave(now = 10)
        lock.onReturn(isOn = false, now = 10 + 10 * Lock.MAY_BE_AWAY)
        assertFalse(lock.isLocked)
    }

    @Test
    fun a_short_time_away_does_not_lock() {
        lock.open()
        lock.onLeave(now = 10)
        lock.onReturn(isOn = true, now = 10 + Lock.MAY_BE_AWAY)
        assertFalse(lock.isLocked)
    }

    @Test
    fun a_longer_time_away_locks() {
        lock.open()
        lock.onLeave(now = 10)
        lock.onReturn(isOn = true, now = 11 + Lock.MAY_BE_AWAY)
        assertTrue(lock.isLocked)
    }

    @Test
    fun coming_back_quickly_does_not_open_a_locked_app() {
        lock.onReturn(isOn = true, now = 5)
        lock.onLeave(now = 10)
        lock.onReturn(isOn = true, now = 20)
        assertTrue(lock.isLocked)
    }

    @Test
    fun turning_the_phone_does_not_lock() {
        lock.open()
        // No onLeave, because the app did not leave the screen.
        lock.onReturn(isOn = true, now = 10 * Lock.MAY_BE_AWAY)
        assertFalse(lock.isLocked)
    }
}
