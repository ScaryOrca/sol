package sh.warner.sol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LauncherIconsTest {
    @Test
    fun iconKeysAreUniqueAndResolvable() {
        val keys = LauncherIconOption.entries.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        LauncherIconOption.entries.forEach { option ->
            assertEquals(option, LauncherIconOption.fromKey(option.key))
        }
        assertNull(LauncherIconOption.fromKey(null))
        assertNull(LauncherIconOption.fromKey("not_a_real_icon"))
    }
}
