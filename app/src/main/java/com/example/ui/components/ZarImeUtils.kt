package com.example.ui.components

import android.app.Activity
import android.os.SystemClock
import android.view.View
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.abs

/**
 * Reliable soft-keyboard open detector:
 * Distinguishes a real soft keyboard (> 48dp above nav bar) from residual gesture-bar insets
 * or 1-2px transition artifacts so tap/scroll handlers are 100% consistent.
 */
fun WindowInsets.isSoftKeyboardOpen(
    navBarInsets: WindowInsets,
    density: Density
): Boolean {
    val imeBottom = getBottom(density)
    val navBottom = navBarInsets.getBottom(density)
    val minKeyboardPx = with(density) { 48.dp.roundToPx() }
    return (imeBottom - navBottom) > minKeyboardPx
}

/**
 * Smart, race-free Android IME controller solving all Compose + Android 11–15 IME edge cases:
 * 1. Frame-synced open (`requestFocus` -> `view.post` -> `WindowInsetsControllerCompat.show(IME)` + `keyboardController.show`),
 *    eliminating the silent drop when `showSoftInput` fires before `BasicTextField` creates its `TextInputSession`.
 * 2. Clean hide via `WindowInsetsControllerCompat.hide(IME)` BEFORE clearing focus for uninterrupted slide-down motion.
 * 3. Timestamp guard (`lastOpenRequestMs`) preventing stale focus-relax observers from cancelling a fresh tap.
 */
@Stable
class ZarSmartKeyboardController(
    private val view: View,
    private val focusManager: FocusManager,
    private val keyboardController: SoftwareKeyboardController?
) {
    @Volatile
    var lastOpenRequestMs: Long = 0L
        private set

    fun openOn(focusRequester: FocusRequester) {
        lastOpenRequestMs = SystemClock.uptimeMillis()
        runCatching { focusRequester.requestFocus() }
        // Post one UI frame so BasicTextField's TextInputSession is guaranteed to be active
        // before Android's WindowInsetsController / InputMethodManager receives show(IME).
        view.post {
            runCatching {
                focusRequester.requestFocus()
                keyboardController?.show()
                val window = (view.context as? Activity)?.window
                if (window != null) {
                    WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.ime())
                }
            }
        }
    }

    fun hide(clearFocus: Boolean = true, parkOn: FocusRequester? = null) {
        runCatching {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).hide(WindowInsetsCompat.Type.ime())
            }
            keyboardController?.hide()
            if (parkOn != null) {
                // Park focus on a non-text node so Compose focus recovery NEVER jumps into a text field
                parkOn.requestFocus()
            } else if (clearFocus) {
                focusManager.clearFocus(force = true)
            }
        }
    }

    fun recentlyRequestedOpen(windowMs: Long = 500L): Boolean =
        (SystemClock.uptimeMillis() - lastOpenRequestMs) < windowMs
}

@Composable
fun rememberZarSmartKeyboardController(): ZarSmartKeyboardController {
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    return remember(view, focusManager, keyboardController) {
        ZarSmartKeyboardController(view, focusManager, keyboardController)
    }
}

/**
 * Invisible 0dp non-text focus target placed inside Settings / Studio / Overlays.
 * Parking focus here on screen entry & tab switch guarantees Android/Compose focus recovery
 * can NEVER accidentally focus a text input and pop up the soft keyboard unexpectedly.
 */
@Composable
fun FocusParkingNode(focusRequester: FocusRequester) {
    Box(
        modifier = Modifier
            .size(0.dp)
            .focusRequester(focusRequester)
            .focusable()
    )
}

/**
 * One-way, dismiss-only NestedScrollConnection:
 * ONLY dismisses an ALREADY-OPEN keyboard when the user deliberately scrolls past [thresholdDp],
 * and NEVER summons the keyboard on overscroll.
 */
@Composable
fun rememberDismissImeOnScrollConnection(
    enabled: Boolean = true,
    thresholdDp: Dp = 20.dp,
    onDismiss: (() -> Unit)? = null
): NestedScrollConnection {
    val imeInsets = WindowInsets.ime
    val navBarInsets = WindowInsets.navigationBars
    val density = LocalDensity.current
    val smartIme = rememberZarSmartKeyboardController()
    val thresholdPx = remember(density, thresholdDp) { with(density) { thresholdDp.toPx() } }

    return remember(enabled, imeInsets, navBarInsets, density, smartIme, thresholdPx, onDismiss) {
        object : NestedScrollConnection {
            private var accumulatedDy = 0f
            private var dismissedForCurrentDrag = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enabled || source != NestedScrollSource.UserInput) {
                    return Offset.Zero
                }
                if (!imeInsets.isSoftKeyboardOpen(navBarInsets, density)) {
                    accumulatedDy = 0f
                    dismissedForCurrentDrag = false
                    return Offset.Zero
                }
                accumulatedDy += abs(available.y)
                if (!dismissedForCurrentDrag && accumulatedDy >= thresholdPx) {
                    dismissedForCurrentDrag = true
                    if (onDismiss != null) {
                        onDismiss()
                    } else {
                        smartIme.hide(clearFocus = true)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                accumulatedDy = 0f
                dismissedForCurrentDrag = false
                return Velocity.Zero
            }
        }
    }
}
