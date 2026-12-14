package com.together.newverse.ui.screens.sell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.together.newverse.domain.model.BadgeKey
import com.together.newverse.domain.model.FeedSection
import com.together.newverse.domain.model.ProductSource
import com.together.newverse.domain.model.SectionKind
import com.together.newverse.ui.components.labelRes
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.HeaderSize
import com.together.newverse.ui.kit.IconAction
import com.together.newverse.ui.kit.IconActionSpec
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.InputField
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.KitTone
import com.together.newverse.ui.kit.PART_RETRY
import com.together.newverse.ui.kit.SectionHeader
import com.together.newverse.ui.kit.SectionHeaderSpec
import com.together.newverse.ui.kit.SelectField
import com.together.newverse.ui.kit.SelectFieldSpec
import com.together.newverse.ui.kit.SelectOption
import com.together.newverse.ui.kit.StateView
import com.together.newverse.ui.kit.ToggleRow
import com.together.newverse.ui.kit.ToggleRowSpec
import com.together.newverse.ui.state.toStateViewSpec
import com.together.newverse.ui.theme.AppTheme
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.brand_editor_failed
import newverse.shared.generated.resources.brand_editor_reset
import newverse.shared.generated.resources.brand_editor_save
import newverse.shared.generated.resources.home_editor_active
import newverse.shared.generated.resources.home_editor_add_notice
import newverse.shared.generated.resources.home_editor_add_products
import newverse.shared.generated.resources.home_editor_body
import newverse.shared.generated.resources.home_editor_catalogue
import newverse.shared.generated.resources.home_editor_heading
import newverse.shared.generated.resources.home_editor_heading_standard
import newverse.shared.generated.resources.home_editor_intro
import newverse.shared.generated.resources.home_editor_limit
import newverse.shared.generated.resources.home_editor_move_down
import newverse.shared.generated.resources.home_editor_move_up
import newverse.shared.generated.resources.home_editor_notice
import newverse.shared.generated.resources.home_editor_problem
import newverse.shared.generated.resources.home_editor_products
import newverse.shared.generated.resources.home_editor_remove
import newverse.shared.generated.resources.home_editor_reset_done
import newverse.shared.generated.resources.home_editor_saved
import newverse.shared.generated.resources.home_editor_show_hero
import newverse.shared.generated.resources.home_editor_source
import newverse.shared.generated.resources.home_editor_source_badge
import newverse.shared.generated.resources.home_editor_source_category
import newverse.shared.generated.resources.home_editor_source_favourites
import newverse.shared.generated.resources.home_editor_subheading
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeEditorScreen(viewModel: HomeEditorViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    HomeEditorContent(state = state, onAction = viewModel::onAction)
}

/**
 * The buyer's home as a list of section cards, top to bottom as the buyer sees them
 * below search and filters. Each card moves up or down, switches off, and edits its
 * words; the catalogue moves but stays.
 */
@Composable
fun HomeEditorContent(state: HomeEditorState, onAction: (HomeEditorAction) -> Unit) {
    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val draft = state.draft
    val spacing = AppTheme.dimens.spacing
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(spacing.l),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Text(stringResource(Res.string.home_editor_intro), style = MaterialTheme.typography.bodyMedium)

        val loadError = state.loadError
        if (loadError != null) {
            StateView(loadError.toStateViewSpec("home-editor"), { if (it.part == PART_RETRY) onAction(HomeEditorAction.Retry) })
        } else {
            HomeForm(draft, state.categories, onAction)
        }

        state.outcome?.let { outcome ->
            val text = when (outcome) {
                HomeEditorOutcome.Saved -> stringResource(Res.string.home_editor_saved)
                HomeEditorOutcome.Reset -> stringResource(Res.string.home_editor_reset_done)
                is HomeEditorOutcome.Failed -> stringResource(Res.string.brand_editor_failed, outcome.reason)
            }
            Text(
                text = text,
                color = if (outcome is HomeEditorOutcome.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), verticalAlignment = Alignment.CenterVertically) {
            ActionButton(
                ActionButtonSpec("home-editor-save", stringResource(Res.string.brand_editor_save)),
                { onAction(HomeEditorAction.Save) },
                state = if (draft.canSave && !state.saving && loadError == null) KitState.Ready else KitState.Disabled,
            )
            if (state.stored) {
                ActionButton(
                    ActionButtonSpec("home-editor-reset", stringResource(Res.string.brand_editor_reset), ButtonVariant.Text),
                    { onAction(HomeEditorAction.ResetToBundled) },
                    state = if (state.saving) KitState.Disabled else KitState.Ready,
                )
            }
            if (state.saving) CircularProgressIndicator()
        }
    }
}

/** The hero switch, the add buttons and the section cards, stacked by the editor's column. */
@Composable
private fun HomeForm(draft: HomeDraft, categories: List<String>, onAction: (HomeEditorAction) -> Unit) {
    val spacing = AppTheme.dimens.spacing
    ToggleRow(
        ToggleRowSpec("home-show-hero", stringResource(Res.string.home_editor_show_hero), draft.spec.showHero),
        onAction = { if (it is KitAction.Toggle) onAction(HomeEditorAction.ShowHero(it.on)) },
    )

    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
        val addState = if (draft.canAdd) KitState.Ready else KitState.Disabled
        ActionButton(
            ActionButtonSpec("home-add-notice", stringResource(Res.string.home_editor_add_notice), ButtonVariant.Secondary, IconRef("add")),
            { onAction(HomeEditorAction.AddNotice) },
            state = addState,
        )
        ActionButton(
            ActionButtonSpec("home-add-products", stringResource(Res.string.home_editor_add_products), ButtonVariant.Secondary, IconRef("add")),
            { onAction(HomeEditorAction.AddProducts) },
            state = addState,
        )
    }

    // Keyed by section: a field's text and focus belong to its section, and move with it.
    draft.sections.forEachIndexed { index, section ->
        key(section.id) {
        SectionCard(
            section = section,
            isFirst = index == 0,
            isLast = index == draft.sections.lastIndex,
            problem = section.id in draft.problems,
            categories = categories,
            onAction = onAction,
        )
        }
    }
}

@Composable
private fun SectionCard(
    section: FeedSection,
    isFirst: Boolean,
    isLast: Boolean,
    problem: Boolean,
    categories: List<String>,
    onAction: (HomeEditorAction) -> Unit,
) {
    val kind = section.sectionKind ?: return
    val id = section.id
    val name = stringResource(
        when (kind) {
            SectionKind.CATALOGUE -> Res.string.home_editor_catalogue
            SectionKind.PRODUCTS -> Res.string.home_editor_products
            SectionKind.NOTICE -> Res.string.home_editor_notice
        },
    )
    val shown = section.title.ifBlank { name }
    val spacing = AppTheme.dimens.spacing
    KitCard(
        KitCardSpec("home-section-$id", tone = if (section.active) CardTone.Surface else CardTone.Muted, raised = false),
        {},
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SectionHeader(SectionHeaderSpec("home-section-$id", name, size = HeaderSize.Medium))
                }
                IconAction(
                    IconActionSpec("home-up-$id", IconRef("expand-less"), stringResource(Res.string.home_editor_move_up, shown)),
                    { onAction(HomeEditorAction.Move(id, -1)) },
                    state = if (isFirst) KitState.Disabled else KitState.Ready,
                )
                IconAction(
                    IconActionSpec("home-down-$id", IconRef("expand-more"), stringResource(Res.string.home_editor_move_down, shown)),
                    { onAction(HomeEditorAction.Move(id, 1)) },
                    state = if (isLast) KitState.Disabled else KitState.Ready,
                )
                if (kind != SectionKind.CATALOGUE) {
                    IconAction(
                        IconActionSpec("home-remove-$id", IconRef("delete"), stringResource(Res.string.home_editor_remove, shown), tone = KitTone.Negative),
                        { onAction(HomeEditorAction.Remove(id)) },
                    )
                }
            }
            if (kind != SectionKind.CATALOGUE) {
                ToggleRow(
                    ToggleRowSpec("home-active-$id", stringResource(Res.string.home_editor_active), section.active),
                    onAction = { if (it is KitAction.Toggle) onAction(HomeEditorAction.SetActive(id, it.on)) },
                )
            }
            TextInput(
                id = "home-title-$id",
                label = stringResource(if (kind == SectionKind.CATALOGUE) Res.string.home_editor_heading_standard else Res.string.home_editor_heading),
                value = section.title,
                max = FeedSection.MAX_TITLE,
            ) { onAction(HomeEditorAction.SetTitle(id, it)) }
            when (kind) {
                SectionKind.CATALOGUE, SectionKind.PRODUCTS -> TextInput(
                    id = "home-subtitle-$id",
                    label = stringResource(Res.string.home_editor_subheading),
                    value = section.subtitle,
                    max = FeedSection.MAX_TITLE,
                ) { onAction(HomeEditorAction.SetSubtitle(id, it)) }
                SectionKind.NOTICE -> TextInput(
                    id = "home-body-$id",
                    label = stringResource(Res.string.home_editor_body),
                    value = section.body,
                    max = FeedSection.MAX_BODY,
                ) { onAction(HomeEditorAction.SetBody(id, it)) }
            }
            if (kind == SectionKind.PRODUCTS) {
                SelectField(
                    SelectFieldSpec(
                        id = "home-source-$id",
                        label = stringResource(Res.string.home_editor_source),
                        options = sourceOptions(categories),
                        selected = section.source,
                    ),
                    onAction = { if (it is KitAction.Select) onAction(HomeEditorAction.SetSource(id, it.part)) },
                )
                SelectField(
                    SelectFieldSpec(
                        id = "home-limit-$id",
                        label = stringResource(Res.string.home_editor_limit),
                        options = LIMITS.map { SelectOption(it.toString(), it.toString()) },
                        selected = section.limit.toString(),
                    ),
                    onAction = { action ->
                        if (action is KitAction.Select) action.part.toIntOrNull()?.let { onAction(HomeEditorAction.SetLimit(id, it)) }
                    },
                )
            }
            if (problem) {
                Text(
                    stringResource(Res.string.home_editor_problem),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private val LIMITS = listOf(2, 4, 6, 8, 12)

@Composable
private fun sourceOptions(categories: List<String>): List<SelectOption> =
    listOf(SelectOption(ProductSource.Favourites.stored(), stringResource(Res.string.home_editor_source_favourites))) +
        BadgeKey.entries.map { badge ->
            SelectOption(ProductSource.Badge(badge).stored(), stringResource(Res.string.home_editor_source_badge, stringResource(badge.labelRes())))
        } +
        categories.map { name ->
            SelectOption(ProductSource.Category(name).stored(), stringResource(Res.string.home_editor_source_category, name))
        }

@Composable
private fun TextInput(id: String, label: String, value: String, max: Int, onChange: (String) -> Unit) {
    InputField(
        InputFieldSpec(id = id, label = label, value = value, maxLength = max),
        onAction = { if (it is KitAction.TextChange) onChange(it.text) },
        modifier = Modifier.fillMaxWidth(),
    )
}
