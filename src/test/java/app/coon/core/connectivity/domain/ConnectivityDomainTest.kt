package app.coon.core.connectivity.domain

import app.coon.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConnectivityDomainTest {
    @Test
    fun `off and disconnected map to label resources`() {
        assertEquals(R.string.connectivity_off, ConnectionStatus.OFF.labelResource())
        assertEquals(R.string.connectivity_disconnected, ConnectionStatus.DISCONNECTED.labelResource())
    }

    @Test
    fun `unknown and connected fall back to caller supplied label`() {
        assertNull(ConnectionStatus.UNKNOWN.labelResource())
        assertNull(ConnectionStatus.CONNECTED.labelResource())
    }
}
