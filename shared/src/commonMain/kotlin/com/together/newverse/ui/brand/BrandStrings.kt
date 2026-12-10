package com.together.newverse.ui.brand

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.intl.Locale
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The brand's name as people say it, from the active identity. */
@Composable
fun brandName(): String = LocalBrandIdentity.current.displayName

/** The name as the app's wordmark, set in capitals ("BODENSCHÄTZE"). */
@Composable
fun brandWordmark(): String = brandName().uppercase()

/**
 * A string resource that may name the brand: `%1$s` is the brand's name. Safe for
 * every string, so a generic label site (nav items, titles) can always call this;
 * a string without the placeholder ignores the argument.
 */
@Composable
fun brandedString(res: StringResource): String = stringResource(res, brandName())

/** The brand's own text in the app's language, or the compiled [fallback] when it stores none. */
@Composable
fun brandText(texts: Map<String, String>, fallback: StringResource): String =
    texts.inLanguage(Locale.current.language) ?: stringResource(fallback)
