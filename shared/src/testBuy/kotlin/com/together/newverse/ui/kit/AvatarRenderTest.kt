package com.together.newverse.ui.kit

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class AvatarRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun aLabelledAvatarIsAnImageWithItsName() {
        composeRule.setContent { Avatar(AvatarSpec("me", AvatarContent.Glyph(IconRef("person")), label = "Profile picture")) }
        composeRule.onNodeWithTag("$AVATAR/me")
            .assertContentDescriptionEquals("Profile picture")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Image))
    }

    @Test
    fun aDecorativeAvatarSaysNothing() {
        composeRule.setContent { Avatar(AvatarSpec("ml", AvatarContent.Initials("Mandy Leiter"))) }
        composeRule.onNodeWithTag("$AVATAR/ml")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        // Drawn, but not a stop of its own.
        composeRule.onNodeWithText("ML").assertDoesNotExist()
    }
}
