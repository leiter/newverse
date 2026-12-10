package com.together.newverse.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.together.newverse.ui.brand.LocalBrandIdentity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.logo_mark
import org.jetbrains.compose.resources.painterResource

/**
 * The brand's own mark — beet, potato plant, carrot (see `art/logo/README.md`).
 *
 * The splash screen drew this correctly from `3ac2a0b`; the login, forced-login and
 * register screens kept the placeholder it replaced, a 🌿 emoji in a `primary` card.
 * The three of them now share one definition so they cannot drift apart again.
 *
 * `logo_mark.png` is a black-on-transparent template, tinted from the running scheme,
 * so one file serves both themes and both flavors. Only the width is given; the
 * 1.789:1 mark sets its own height. Decorative by default: every screen that shows it
 * spells the app or screen name out directly beneath, so announcing the mark as well
 * would read the brand out twice.
 *
 * The brand identity picks the mark (doc/guides/whitelabel.md): the bundled template,
 * tinted, or a brand's own image from an `https://` URL, drawn as it is (a full-colour
 * logo cannot be tinted) and at most as tall as it is wide.
 */
@Composable
fun AppLogoMark(
    modifier: Modifier = Modifier,
    width: Dp = 180.dp,
    tint: Color = MaterialTheme.colorScheme.onBackground,
) {
    val logo = LocalBrandIdentity.current.logo
    if (logo.startsWith("https://")) {
        AsyncImage(
            model = logo,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.width(width).heightIn(max = width),
        )
    } else {
        Image(
            painter = painterResource(Res.drawable.logo_mark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            modifier = modifier.width(width)
        )
    }
}
