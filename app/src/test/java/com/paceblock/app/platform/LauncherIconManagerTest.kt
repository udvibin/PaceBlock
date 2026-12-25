package com.paceblock.app.platform

import com.paceblock.app.model.VisualTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherIconManagerTest {

    @Test
    fun from_mapsAllFourVariantsToUniqueAliases() {
        val arrakisDay = LauncherIconVariant.from(VisualTheme.DESERT_HORIZON, isLight = true)
        val arrakisDusk = LauncherIconVariant.from(VisualTheme.DESERT_HORIZON, isLight = false)
        val giediDark = LauncherIconVariant.from(VisualTheme.GIEDI_PRIME, isLight = false)
        val giediLight = LauncherIconVariant.from(VisualTheme.GIEDI_PRIME, isLight = true)

        assertEquals(LauncherIconVariant.ARRAKIS_DAY, arrakisDay)
        assertEquals(LauncherIconVariant.ARRAKIS_DUSK, arrakisDusk)
        assertEquals(LauncherIconVariant.GIEDI_DARK, giediDark)
        assertEquals(LauncherIconVariant.GIEDI_LIGHT, giediLight)

        val aliases = setOf(
            arrakisDay.aliasClassName,
            arrakisDusk.aliasClassName,
            giediDark.aliasClassName,
            giediLight.aliasClassName
        )
        assertEquals(4, aliases.size)
        aliases.forEach { alias ->
            assert(alias.startsWith("com.paceblock.app.Launcher")) {
                "Unexpected alias name: $alias"
            }
        }
    }
}
