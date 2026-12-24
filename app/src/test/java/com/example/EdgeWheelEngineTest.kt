package com.example

import com.example.system.EdgeWheelAxis
import com.example.system.EdgeWheelContextKind
import com.example.system.EdgeWheelContextResolver
import com.example.system.EdgeWheelGear
import com.example.system.EdgeWheelPhysics
import com.example.system.EdgeWheelSystemAction
import com.example.system.PointerTrackpadPhysics
import com.example.system.RecentWheelApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeWheelEngineTest {

    @Test
    fun enforcesDeadZoneAndLatchesVerticalCleanly() {
        val physics = EdgeWheelPhysics(sensitivity = 1.0f)

        val tiny = physics.onMove(inwardDxDp = 1.5f, dyDp = -4.0f, dtMs = 16L)
        assertEquals(EdgeWheelAxis.NONE, tiny.lockedAxis)
        assertEquals(0, tiny.verticalDetents)
        assertFalse(tiny.justLockedAxis)

        val lock = physics.onMove(inwardDxDp = 1.0f, dyDp = -5.0f, dtMs = 16L)
        assertEquals(EdgeWheelAxis.VERTICAL, lock.lockedAxis)
        assertTrue(lock.justLockedAxis)
        assertEquals(1, lock.verticalDetents)
        assertTrue(lock.speedDpPerSec > 0f)

        val wobble = physics.onMove(inwardDxDp = 30f, dyDp = 0f, dtMs = 16L)
        assertEquals(EdgeWheelAxis.VERTICAL, wobble.lockedAxis)
        assertEquals(0, wobble.horizontalDetents)
    }

    @Test
    fun adaptiveScrollStepScalesFromSurgicalToFastSweep() {
        assertEquals(72f, EdgeWheelPhysics.adaptiveScrollStepDp(40f), 0.01f)
        assertEquals(108f, EdgeWheelPhysics.adaptiveScrollStepDp(130f), 0.01f)
        assertEquals(160f, EdgeWheelPhysics.adaptiveScrollStepDp(280f), 0.01f)
        assertEquals(275f, EdgeWheelPhysics.adaptiveScrollStepDp(520f), 0.01f)
    }

    @Test
    fun latchesHorizontalAndEmitsDiscreteGearSteps() {
        val physics = EdgeWheelPhysics(sensitivity = 1.0f)

        val lock = physics.onMove(inwardDxDp = 10f, dyDp = 2f, dtMs = 20L)
        assertEquals(EdgeWheelAxis.HORIZONTAL, lock.lockedAxis)
        assertTrue(lock.justLockedAxis)
        assertEquals(0, lock.horizontalDetents)

        val next = physics.onMove(inwardDxDp = 16f, dyDp = 0f, dtMs = 20L)
        assertEquals(1, next.horizontalDetents)
        assertEquals(0, next.verticalDetents)
    }

    @Test
    fun classifiesAppContextsAndBuildsExpandedSystemActions() {
        val (ytKind, ytGear) = EdgeWheelContextResolver.classifyPackage(
            packageName = "com.google.android.youtube",
            ownPackage = "com.aistudio.zarlauncher.qmvxkp",
            isMusicActive = false,
            canWriteBrightness = true,
            accessibilityReady = true
        )
        assertEquals(EdgeWheelContextKind.MEDIA, ytKind)
        assertEquals(EdgeWheelGear.VOLUME, ytGear)

        val (chromeKind, chromeGear) = EdgeWheelContextResolver.classifyPackage(
            packageName = "com.android.chrome",
            ownPackage = "com.aistudio.zarlauncher.qmvxkp",
            isMusicActive = false,
            canWriteBrightness = true,
            accessibilityReady = true
        )
        assertEquals(EdgeWheelContextKind.READING, chromeKind)
        assertEquals(EdgeWheelGear.SCROLL, chromeGear)

        val (_, fallbackGear) = EdgeWheelContextResolver.classifyPackage(
            packageName = "com.android.chrome",
            ownPackage = "com.aistudio.zarlauncher.qmvxkp",
            isMusicActive = false,
            canWriteBrightness = true,
            accessibilityReady = false
        )
        assertEquals(EdgeWheelGear.BRIGHTNESS, fallbackGear)

        val actions = EdgeWheelContextResolver.buildSystemActions(
            isMusicActive = true,
            accessibilityReady = true,
            recentApps = listOf(RecentWheelApp("com.whatsapp", "WhatsApp"))
        )
        assertEquals(EdgeWheelSystemAction.Back, actions.first())
        assertTrue(actions.contains(EdgeWheelSystemAction.QuickSettings))
        assertTrue(actions.contains(EdgeWheelSystemAction.Screenshot))
        assertTrue(actions.contains(EdgeWheelSystemAction.LockScreen))
        assertTrue(actions.contains(EdgeWheelSystemAction.SplitScreen))
        assertTrue(actions.contains(EdgeWheelSystemAction.TorchToggle))
        assertTrue(actions.contains(EdgeWheelSystemAction.MediaPlayPause))
        assertTrue(actions.any { it is EdgeWheelSystemAction.LaunchApp && it.appLabel == "WhatsApp" })
    }

    @Test
    fun pointerTrackpadPhysicsAcceleratesBallisticallyAndClampsBounds() {
        val trackpad = PointerTrackpadPhysics(
            screenWidthPx = 1080f,
            screenHeightPx = 2400f,
            density = 3f,
            sensitivity = 1.0f
        )
        val startX = trackpad.cursorX

        val slow = trackpad.moveBy(dxPx = 3f, dyPx = 0f, dtMs = 50L)
        val slowDelta = slow.xPx - startX
        assertTrue("Slow gain should be close to 0.95x", slowDelta in 2.5f..3.1f)

        val beforeFastX = trackpad.cursorX
        val fast = trackpad.moveBy(dxPx = -90f, dyPx = 0f, dtMs = 50L)
        val fastDelta = beforeFastX - fast.xPx
        assertTrue("Fast sweep should amplify movement >2.5x", fastDelta > 225f)
        assertTrue("Large sweep should emit encoder tick", fast.encoderTick)

        trackpad.setPosition(540f, 30f)
        val topEdge = trackpad.moveBy(dxPx = 0f, dyPx = -50f, dtMs = 16L)
        assertEquals(6f, topEdge.yPx, 0.01f)
        assertEquals(-1, topEdge.edgeScrollY)
    }
}
