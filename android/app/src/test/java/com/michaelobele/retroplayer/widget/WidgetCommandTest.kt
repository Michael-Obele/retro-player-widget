package com.michaelobele.retroplayer.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetCommandTest {

    @Test
    fun requestCodesAreUniquePerWidgetAndCommand() {
        val codes = buildSet {
            for (widgetId in 1..10) {
                for (command in WidgetCommand.entries) {
                    add(widgetRequestCode(widgetId, command))
                }
            }
        }
        assertEquals(10 * WidgetCommand.entries.size, codes.size)
    }

    @Test
    fun requestCodesAreStable() {
        assertEquals(widgetRequestCode(7, WidgetCommand.NEXT), 7 * 100 + WidgetCommand.NEXT.ordinal)
    }

    @Test
    fun commandsRoundTripByName() {
        WidgetCommand.entries.forEach { command ->
            assertEquals(command, WidgetCommand.entries.first { it.name == command.name })
        }
    }
}
