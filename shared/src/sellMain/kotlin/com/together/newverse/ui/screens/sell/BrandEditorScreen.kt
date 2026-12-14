package com.together.newverse.ui.screens.sell

import com.together.newverse.ui.kit.CardPadding
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.PART_RETRY
import com.together.newverse.ui.kit.StateView
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.state.toStateViewSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.together.newverse.ui.theme.spec.BrandColour
import com.together.newverse.ui.theme.spec.ThemeResolution
import com.together.newverse.ui.theme.spec.parseHex
import com.together.newverse.ui.theme.spec.resolveTheme
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.brand_editor_colour
import newverse.shared.generated.resources.brand_editor_colour_invalid
import newverse.shared.generated.resources.brand_editor_colour_presets
import newverse.shared.generated.resources.brand_editor_colour_swatch
import newverse.shared.generated.resources.brand_editor_colour_unreadable
import newverse.shared.generated.resources.brand_editor_failed
import newverse.shared.generated.resources.brand_editor_intro
import newverse.shared.generated.resources.brand_editor_logo
import newverse.shared.generated.resources.brand_editor_logo_problem
import newverse.shared.generated.resources.brand_editor_name
import newverse.shared.generated.resources.brand_editor_name_problem
import newverse.shared.generated.resources.brand_editor_preview
import newverse.shared.generated.resources.brand_editor_preview_button
import newverse.shared.generated.resources.brand_editor_privacy
import newverse.shared.generated.resources.brand_editor_privacy_problem
import newverse.shared.generated.resources.brand_editor_reset
import newverse.shared.generated.resources.brand_editor_reset_done
import newverse.shared.generated.resources.brand_editor_save
import newverse.shared.generated.resources.brand_editor_saved
import newverse.shared.generated.resources.brand_editor_tagline
import newverse.shared.generated.resources.brand_editor_too_long
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun BrandEditorScreen(viewModel: BrandEditorViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    BrandEditorContent(state = state, onAction = viewModel::onAction)
}

@Composable
fun BrandEditorContent(state: BrandEditorState, onAction: (BrandEditorAction) -> Unit) {
    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val draft = state.draft
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.brand_editor_intro), style = MaterialTheme.typography.bodyMedium)

        val loadError = state.loadError
        if (loadError != null) {
            StateView(loadError.toStateViewSpec("brand-editor"), { if (it.part == PART_RETRY) onAction(BrandEditorAction.Retry) })
        } else {
            BrandForm(draft, onAction)
        }

        state.outcome?.let { outcome ->
            val text = when (outcome) {
                BrandEditorOutcome.Saved -> stringResource(Res.string.brand_editor_saved)
                BrandEditorOutcome.Reset -> stringResource(Res.string.brand_editor_reset_done)
                is BrandEditorOutcome.Failed -> stringResource(Res.string.brand_editor_failed, outcome.reason)
            }
            Text(
                text = text,
                color = if (outcome is BrandEditorOutcome.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ActionButton(
                ActionButtonSpec("brand-editor-save", stringResource(Res.string.brand_editor_save)),
                { onAction(BrandEditorAction.Save) },
                state = if (draft.canSave && !state.saving && loadError == null) KitState.Ready else KitState.Disabled,
            )
            if (state.stored) {
                ActionButton(
                    ActionButtonSpec("brand-editor-reset", stringResource(Res.string.brand_editor_reset), ButtonVariant.Text),
                    { onAction(BrandEditorAction.ResetToBundled) },
                    state = if (state.saving) KitState.Disabled else KitState.Ready,
                )
            }
            if (state.saving) CircularProgressIndicator(Modifier.size(24.dp))
        }
    }
}

/** The preview and the fields, stacked by the editor's column. */
@Composable
private fun BrandForm(draft: BrandDraft, onAction: (BrandEditorAction) -> Unit) {
    BrandPreview(draft)

    BrandField(draft.name, Res.string.brand_editor_name, stringResource(Res.string.brand_editor_name_problem).takeIf { draft.nameProblem }) {
        onAction(BrandEditorAction.SetName(it))
    }
    BrandField(draft.tagline, Res.string.brand_editor_tagline, tooLong(BrandIdentity.MAX_TAGLINE).takeIf { draft.taglineProblem }) {
        onAction(BrandEditorAction.SetTagline(it))
    }
    BrandField(
        draft.colour,
        Res.string.brand_editor_colour,
        when {
            draft.colourInvalid -> stringResource(Res.string.brand_editor_colour_invalid)
            draft.colourUnreadable -> stringResource(Res.string.brand_editor_colour_unreadable)
            else -> null
        },
    ) { onAction(BrandEditorAction.SetColour(it)) }
    ColourSuggestions(selected = BrandColour.normalise(draft.colour)) { onAction(BrandEditorAction.SetColour(it)) }
    BrandField(
        draft.logoUrl,
        Res.string.brand_editor_logo,
        when {
            draft.logoProblem -> stringResource(Res.string.brand_editor_logo_problem)
            draft.logoTooLong -> tooLong(BrandIdentity.MAX_URL)
            else -> null
        },
    ) {
        onAction(BrandEditorAction.SetLogoUrl(it))
    }
    BrandField(
        draft.privacyUrl,
        Res.string.brand_editor_privacy,
        when {
            draft.privacyProblem -> stringResource(Res.string.brand_editor_privacy_problem)
            draft.privacyTooLong -> tooLong(BrandIdentity.MAX_URL)
            else -> null
        },
    ) {
        onAction(BrandEditorAction.SetPrivacyUrl(it))
    }
}

@Composable
private fun tooLong(max: Int): String = stringResource(Res.string.brand_editor_too_long, max)

/**
 * The brand as the buy app would draw it: the name in the brand colour and a filled
 * button, from the resolved light scheme. Nothing when the colour does not resolve;
 * the field says why.
 */
@Composable
private fun BrandPreview(draft: BrandDraft) {
    val theme = draft.theme
    val resolved = remember(theme) { theme?.let { resolveTheme(it, dark = false) } as? ThemeResolution.Valid } ?: return
    val scheme = resolved.theme.colorScheme
    KitCard(KitCardSpec("brand-editor-preview", raised = false, padding = CardPadding.None), {}) {
        Column(
            modifier = Modifier.background(scheme.background).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(Res.string.brand_editor_preview), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Text(draft.name.trim(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = scheme.primary)
            if (draft.tagline.isNotBlank()) Text(draft.tagline.trim(), color = scheme.onBackground)
            Box(
                modifier = Modifier.background(scheme.primary, MaterialTheme.shapes.small).padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Text(stringResource(Res.string.brand_editor_preview_button), color = scheme.onPrimary) }
        }
    }
}

@Composable
private fun BrandField(value: String, label: StringResource, problem: String?, onChange: (String) -> Unit) {
    InputField(
        InputFieldSpec(
            id = "brand-${label.key}",
            label = stringResource(label),
            value = value,
            error = problem,
        ),
        onAction = { if (it is KitAction.TextChange) onChange(it.text) },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ColourSuggestions(selected: String?, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(Res.string.brand_editor_colour_presets), style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BrandColour.SUGGESTIONS.forEach { hex ->
                val colour = parseHex(hex) ?: return@forEach
                val description = stringResource(Res.string.brand_editor_colour_swatch, hex)
                val isSelected = hex == selected
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .padding(4.dp)
                        .background(colour, CircleShape)
                        .border(if (isSelected) 3.dp else 1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable(role = Role.RadioButton) { onPick(hex) }
                        .semantics {
                            contentDescription = description
                            this.selected = isSelected
                        },
                )
            }
        }
    }
}
