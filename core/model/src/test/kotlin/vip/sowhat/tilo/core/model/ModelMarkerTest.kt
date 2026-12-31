package vip.sowhat.tilo.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelMarkerTest {
    @Test
    fun markerName_isStable() {
        assertEquals("core-model", ModelMarker.NAME)
    }
}
