package app.smartvpn

import app.smartvpn.vpn.planRestore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** When Android brings the VPN service back, it reconnects only when it should, and to the right config. */
class RestoreTest {
    @Test
    fun doesNothingWhenTheVpnWasOff() {
        val plan = planRestore(wanted = false, permissionGranted = true, storedId = "a", storedExists = true, pickId = "b", pickExists = true)
        assertFalse(plan.connect)
    }

    @Test
    fun doesNothingWithoutAndroidVpnPermission() {
        val plan = planRestore(wanted = true, permissionGranted = false, storedId = "a", storedExists = true, pickId = "", pickExists = false)
        assertFalse(plan.connect)
        assertTrue(plan.reason.contains("permission"))
    }

    @Test
    fun usesTheConfigOfTheLastSession() {
        val plan = planRestore(wanted = true, permissionGranted = true, storedId = "a", storedExists = true, pickId = "b", pickExists = true)
        assertTrue(plan.connect)
        assertEquals("a", plan.profileId)
    }

    @Test
    fun fallsBackToTheSavedPickWhenTheLastConfigWasDeleted() {
        val plan = planRestore(wanted = true, permissionGranted = true, storedId = "a", storedExists = false, pickId = "b", pickExists = true)
        assertEquals("b", plan.profileId)
    }

    @Test
    fun usesSmartConnectWhenNothingIsPicked() {
        val plan = planRestore(wanted = true, permissionGranted = true, storedId = "", storedExists = false, pickId = "", pickExists = false)
        assertTrue(plan.connect)
        assertNull(plan.profileId)
    }

    @Test
    fun anEmptyStoredIdFollowsTheSavedPick() {
        val plan = planRestore(wanted = true, permissionGranted = true, storedId = "", storedExists = false, pickId = "b", pickExists = true)
        assertEquals("b", plan.profileId)
    }
}
