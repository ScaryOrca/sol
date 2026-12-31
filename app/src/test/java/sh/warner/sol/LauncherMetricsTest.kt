package sh.warner.sol

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherMetricsTest {
    @Test
    fun drawerColumnsForWidth_matchesTypicalPhoneWidths() {
        assertEquals(4, drawerColumnsForWidth(360f))
        assertEquals(4, drawerColumnsForWidth(411f))
        assertEquals(5, drawerColumnsForWidth(480f))
    }

    @Test
    fun drawerColumnsForWidth_neverReturnsLessThanOne() {
        assertEquals(1, drawerColumnsForWidth(0f))
        assertEquals(1, drawerColumnsForWidth(24f))
    }
}
