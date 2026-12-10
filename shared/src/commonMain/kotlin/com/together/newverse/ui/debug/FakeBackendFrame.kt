package com.together.newverse.ui.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Draws [content] with a small "FAKE · scenario" label on top, so no screenshot
 * taken in fake mode can be mistaken for real data. Debug tooling: deliberately
 * outside the theme's tokens, and never shown on the real backend.
 */
@Composable
fun FakeBackendFrame(label: String, content: @Composable () -> Unit) {
    // Once per window: a theme nested inside the app's (the kit catalogue's dark
    // switch) would otherwise draw a second label.
    if (LocalFakeFrameDrawn.current) {
        content()
        return
    }
    // propagateMinConstraints: the app below gets exactly the constraints it would
    // get without the frame.
    Box(Modifier.fillMaxSize(), propagateMinConstraints = true) {
        CompositionLocalProvider(LocalFakeFrameDrawn provides true, content = content)
        // No pointer input here, so touches go through to the app.
        Box(contentAlignment = Alignment.TopCenter) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 10.sp,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .background(Color(0xD9B3261E), RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .testTag("FakeBackendMarker"),
            )
        }
    }
}

private val LocalFakeFrameDrawn = staticCompositionLocalOf { false }
