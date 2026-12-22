package com.nuvio.tv.core.player

import android.view.Display
import com.nuvio.tv.core.player.FrameRateUtils.DisplayModeSpec
import com.nuvio.tv.data.local.FrameRateMatchingMode
import com.nuvio.tv.data.local.PlayerSettings
import com.nuvio.tv.ui.screens.settings.AfrCard
import com.nuvio.tv.ui.screens.settings.afrCardFor
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A screen with only 59.94 Hz at its usual resolution and the film rate at another one. */
class FilmRateOtherSizeOfferTest {

    private val film = 24000f / 1001f
    private val uhdFixed = listOf(Triple(3840, 2160, 59.94006f), Triple(1920, 1080, 23.976025f), Triple(1920, 1080, 59.94006f))
    private val fhdFixed = listOf(Triple(1920, 1080, 59.94006f), Triple(3840, 2160, 23.976025f))
    private val oneMode = listOf(Triple(3840, 2160, 59.94006f))

    @Test
    fun `resolution matching reaches the film rate at another size`() {
        assertEquals(2, pick(uhdFixed, 3840, 2160))
        assertEquals(2, pick(fhdFixed, 1920, 1080))
    }

    @Test
    fun `resolution matching off stays at the fixed rate`() {
        assertNull(pick(uhdFixed, 3840, 2160, resolutionMatching = false))
    }

    @Test
    fun `a screen with one mode keeps it`() {
        assertEquals(1, pick(oneMode, 3840, 2160))
    }

    @Test
    fun `film rate at another size is found`() {
        assertTrue(needsOtherSize(uhdFixed))
        assertTrue(needsOtherSize(fhdFixed))
        assertFalse(needsOtherSize(oneMode))
        assertFalse(needsOtherSize(oneMode + Triple(3840, 2160, 24f) + Triple(1920, 1080, 24f)))
        assertFalse(needsOtherSize(oneMode + Triple(3840, 2160, 119.88f) + Triple(1920, 1080, 24f)))
        assertFalse(needsOtherSize(oneMode + Triple(720, 480, 24f)))
        assertFalse(needsOtherSize(oneMode + Triple(1920, 1080, 50f)))
    }

    @Test
    fun `the card offers the switch instead of turning matching off`() {
        val on = PlayerSettings(frameRateMatchingMode = FrameRateMatchingMode.START_STOP)
        val reachable = DisplayCapabilities.Snapshot(false, true, emptyList(), 1, true, filmRateNeedsOtherSize = true)
        assertEquals(AfrCard.USE_OTHER_SIZE, afrCardFor(on, reachable))
        assertNull(afrCardFor(on.copy(resolutionMatchingEnabled = true), reachable))
        assertNull(afrCardFor(on.copy(afrAllowOtherSizes = true), reachable))
        assertNull(afrCardFor(PlayerSettings(), reachable))

        val fixed = DisplayCapabilities.Snapshot(false, false, emptyList(), 1, true)
        assertEquals(AfrCard.RATE_UNSUPPORTED, afrCardFor(on, fixed))
        assertEquals(AfrCard.BOTH_UNSUPPORTED, afrCardFor(on.copy(resolutionMatchingEnabled = true), fixed))
        assertEquals(AfrCard.SIZE_UNSUPPORTED, afrCardFor(PlayerSettings(resolutionMatchingEnabled = true), fixed))
        assertNull(afrCardFor(on, DisplayCapabilities.Snapshot.Unknown))
    }

    @Test
    fun `every mode is listed by resolution`() {
        assertEquals(
            listOf("3840x2160: 59.94 Hz", "1920x1080: 23.976, 59.94 Hz"),
            DisplayCapabilities.modeLines(displayModes(uhdFixed))
        )
        assertEquals(listOf("1920x1080: 50, 60 Hz"), DisplayCapabilities.modeLines(displayModes(listOf(Triple(1920, 1080, 60.000004f), Triple(1920, 1080, 50f)))))
    }

    private fun needsOtherSize(modes: List<Triple<Int, Int, Float>>) =
        DisplayCapabilities.filmRateNeedsOtherSize(displayModes(modes), 1)

    private fun displayModes(modes: List<Triple<Int, Int, Float>>): List<Display.Mode> = modes.mapIndexed { i, (w, h, hz) ->
        mockk<Display.Mode> {
            every { modeId } returns i + 1
            every { physicalWidth } returns w
            every { physicalHeight } returns h
            every { refreshRate } returns hz
        }
    }

    private fun pick(modes: List<Triple<Int, Int, Float>>, width: Int, height: Int, resolutionMatching: Boolean = true): Int? {
        val specs = modes.mapIndexed { i, (w, h, hz) -> DisplayModeSpec(i + 1, w, h, hz) }
        return FrameRateUtils.selectDisplayMode(
            specs, specs.first(), film, width, height, resolutionMatchingEnabled = resolutionMatching
        )?.modeId
    }
}
