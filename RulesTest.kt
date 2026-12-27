package com.ah.virtualphonefarm.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RulesTest {
    @Test
    fun backoffDoublesUpToLimitAndResets() {
        val backoff = ReconnectBackoff()
        assertEquals(listOf(1L, 2L, 4L, 8L, 16L, 30L, 30L), List(7) { backoff.nextDelaySeconds() })
        backoff.reset()
        assertEquals(1L, backoff.nextDelaySeconds())
    }

    @Test
    fun serverAddressValidation() {
        assertNull(ServerAddress.validate("192.168.0.10", "8000"))
        assertNotNull(ServerAddress.validate("http://x", "8000"))
        assertNotNull(ServerAddress.validate("host", "70000"))
        assertNotNull(ServerAddress.validate("", "8000"))
    }

    @Test
    fun eventsReplaceRatherThanDuplicate() {
        val device = Device("MOCK-01", "Mock", "14", true, DeviceState.OFFLINE, "unknown", null, null, null, null, "")
        val state = FarmState()
            .reduce(FarmEvent.DeviceChanged(device))
            .reduce(FarmEvent.DeviceChanged(device.copy(state = DeviceState.ONLINE)))
        assertEquals(listOf(DeviceState.ONLINE), state.devices.map { it.state })
    }
}
