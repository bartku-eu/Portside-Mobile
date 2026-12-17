package com.bartku.portsidemobile

import com.termux.terminal.TerminalColors
import com.termux.terminal.TerminalColorScheme
import com.termux.terminal.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TerminalPaletteTest {
    @Test
    fun terminalUsesPortsideColors() {
        val colors = TerminalColors.COLOR_SCHEME.mDefaultColors

        assertEquals(0xff0f172a.toInt(), colors[TextStyle.COLOR_INDEX_BACKGROUND])
        assertEquals(0xffe2e8f0.toInt(), colors[TextStyle.COLOR_INDEX_FOREGROUND])
        assertEquals(0xff38bdf8.toInt(), colors[TextStyle.COLOR_INDEX_CURSOR])

        assertEquals(0xff1e293b.toInt(), colors[0])
        assertEquals(0xffdc2626.toInt(), colors[1])
        assertEquals(0xff16a34a.toInt(), colors[2])
        assertEquals(0xffd97706.toInt(), colors[3])
        assertEquals(0xff0ea5e9.toInt(), colors[4])
        assertEquals(0xff64748b.toInt(), colors[8])
        assertEquals(0xfff87171.toInt(), colors[9])
        assertEquals(0xff4ade80.toInt(), colors[10])
        assertEquals(0xfffbbf24.toInt(), colors[11])
        assertEquals(0xfff8fafc.toInt(), colors[15])
    }

    @Test
    fun terminalUsesLightPortsideColorsInLightTheme() {
        val colors = TerminalColorScheme.getPortsideColors(true)

        assertEquals(0xfff8fafc.toInt(), colors[TextStyle.COLOR_INDEX_BACKGROUND])
        assertEquals(0xff0f172a.toInt(), colors[TextStyle.COLOR_INDEX_FOREGROUND])
        assertEquals(0xff0369a1.toInt(), colors[TextStyle.COLOR_INDEX_CURSOR])
        assertEquals(0xff334155.toInt(), colors[0])
        assertEquals(0xffb91c1c.toInt(), colors[1])
        assertEquals(0xff166534.toInt(), colors[2])
        assertEquals(0xff92400e.toInt(), colors[3])
        assertEquals(0xff075985.toInt(), colors[4])
        assertEquals(0xff475569.toInt(), colors[7])
        assertEquals(0xff64748b.toInt(), colors[8])
        assertEquals(0xffdc2626.toInt(), colors[9])
        assertEquals(0xff16a34a.toInt(), colors[10])
        assertEquals(0xffd97706.toInt(), colors[11])
        assertEquals(0xff0369a1.toInt(), colors[12])
        assertEquals(0xff1e293b.toInt(), colors[15])
    }
}
