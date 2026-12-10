package com.together.newverse.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil3.compose.SubcomposeAsyncImage
import com.together.newverse.ui.components.ShimmerBrush
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** An image by address. Bundled keys may join later; today every image is a URL. */
@Serializable
data class ImageRef(val url: String)

/** What an [Avatar] shows. */
@Serializable
sealed interface AvatarContent {
    /** Up to two initials of [name], "?" for an empty one. */
    @Serializable @SerialName("initials")
    data class Initials(val name: String) : AvatarContent

    @Serializable @SerialName("icon")
    data class Glyph(val icon: IconRef) : AvatarContent

    /** A photo or logo; [fallback] shows while it loads and if it cannot. */
    @Serializable @SerialName("image")
    data class Picture(val image: ImageRef, val fallback: IconRef = IconRef("person")) : AvatarContent

    /** A flag from a two-letter country code ("DE"), drawn the same on every platform. */
    @Serializable @SerialName("flag")
    data class Flag(val countryCode: String) : AvatarContent
}

@Serializable
enum class AvatarSize { Small, Regular, Large }

/**
 * [label] is what a screen reader says ("Profilbild"). Null means decorative: the
 * avatar is silent, as beside a name that already says who it is.
 * [tone] picks the container: Primary is soft (a list), Tertiary strong (a profile).
 */
@Serializable
data class AvatarSpec(
    val id: String,
    val content: AvatarContent,
    val size: AvatarSize = AvatarSize.Regular,
    val label: String? = null,
    val tone: KitTone = KitTone.Primary,
)

const val AVATAR = "Avatar"

/** A round mark for a person, a seller or a place. Loading draws a shimmering circle. */
@Composable
fun Avatar(spec: AvatarSpec, modifier: Modifier = Modifier, state: KitState = KitState.Ready) {
    val d = AppTheme.dimens
    val diameter = spec.size.diameter()
    val (container, content) = MaterialTheme.colorScheme.run {
        when (spec.tone) {
            KitTone.Primary -> primaryContainer to onPrimaryContainer
            KitTone.Secondary -> secondaryContainer to onSecondaryContainer
            KitTone.Tertiary -> tertiary to onTertiary
            KitTone.Neutral -> surfaceVariant to onSurfaceVariant
            KitTone.Negative -> errorContainer to onErrorContainer
        }
    }
    val label = spec.label
    val m = modifier
        .kitTag(AVATAR, spec.id)
        .size(diameter)
        .then(
            if (spec.size == AvatarSize.Large) {
                Modifier.border(d.stroke.medium * 2, MaterialTheme.colorScheme.surface, CircleShape)
            } else Modifier
        )
        .clip(CircleShape)
        .then(
            if (label == null) Modifier.clearAndSetSemantics { }
            else Modifier.clearAndSetSemantics { contentDescription = label; role = Role.Image }
        )

    if (state == KitState.Loading) {
        Box(m.background(ShimmerBrush()))
        return
    }
    Box(m.background(container), contentAlignment = Alignment.Center) {
        val glyphPadding = diameter / 4
        when (val c = spec.content) {
            is AvatarContent.Initials -> Text(
                text = initialsOf(c.name),
                style = spec.size.textStyle(),
                fontWeight = FontWeight.Bold,
                color = content,
            )
            is AvatarContent.Glyph -> KitIcons.resolve(c.icon)?.let {
                Icon(it, null, tint = content, modifier = Modifier.fillMaxSize().padding(glyphPadding))
            }
            is AvatarContent.Picture -> SubcomposeAsyncImage(
                model = c.image.url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { Fallback(c.fallback, content, glyphPadding) },
                error = { Fallback(c.fallback, content, glyphPadding) },
            )
            is AvatarContent.Flag -> Text(text = flagOf(c.countryCode), style = spec.size.textStyle())
        }
    }
}

@Composable
private fun Fallback(icon: IconRef, tint: Color, padding: Dp) {
    KitIcons.resolve(icon)?.let { Icon(it, null, tint = tint, modifier = Modifier.fillMaxSize().padding(padding)) }
}

@Composable
private fun AvatarSize.diameter(): Dp = AppTheme.dimens.spacing.let {
    when (this) {
        AvatarSize.Small -> it.x3l
        AvatarSize.Regular -> it.x5l
        AvatarSize.Large -> it.x5l * 2
    }
}

@Composable
private fun AvatarSize.textStyle(): TextStyle = when (this) {
    AvatarSize.Small -> MaterialTheme.typography.labelLarge
    AvatarSize.Regular -> MaterialTheme.typography.titleMedium
    AvatarSize.Large -> MaterialTheme.typography.headlineMedium
}

/** "Mandy Leiter" → "ML", "marco" → "M", "" → "?". */
internal fun initialsOf(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }

/**
 * "DE" → 🇩🇪, from the two regional-indicator letters, so no platform API is needed.
 * Anything that is not two letters gives a white flag.
 */
internal fun flagOf(countryCode: String): String {
    val code = countryCode.trim().uppercase()
    if (code.length != 2 || !code.all { it in 'A'..'Z' }) return "🏳"
    return buildString {
        code.forEach { c ->
            // A regional indicator lies above U+FFFF: written as its UTF-16 pair.
            val cp = 0x1F1E6 + (c - 'A') - 0x10000
            append((0xD800 + (cp shr 10)).toChar())
            append((0xDC00 + (cp and 0x3FF)).toChar())
        }
    }
}
