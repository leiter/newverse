package com.together.newverse.ui.kit.catalogue

import com.together.newverse.ui.kit.ProductTileSpec
import com.together.newverse.ui.kit.ProductTile
import com.together.newverse.ui.kit.PART_CLEAR
import com.together.newverse.ui.kit.InputIme
import com.together.newverse.ui.kit.ChipChoice
import com.together.newverse.ui.kit.ChipSpec
import com.together.newverse.ui.kit.ChipRowSpec
import com.together.newverse.ui.kit.ChipRow
import com.together.newverse.ui.kit.ImageRef
import com.together.newverse.ui.kit.AvatarSize
import com.together.newverse.ui.kit.AvatarContent
import com.together.newverse.ui.kit.AvatarSpec
import com.together.newverse.ui.kit.Avatar
import com.together.newverse.ui.kit.IconBadge
import com.together.newverse.ui.kit.IconActionSpec
import com.together.newverse.ui.kit.IconAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import com.together.newverse.domain.model.ArticleScarcity
import com.together.newverse.domain.model.BadgeKey
import com.together.newverse.ui.kit.ActionButton
import com.together.newverse.ui.kit.ActionButtonSpec
import com.together.newverse.ui.kit.ButtonVariant
import com.together.newverse.ui.kit.CardFold
import com.together.newverse.ui.kit.CardHeaderAction
import com.together.newverse.ui.kit.CardTone
import com.together.newverse.ui.kit.HeaderSize
import com.together.newverse.ui.kit.IconRef
import com.together.newverse.ui.kit.InputField
import com.together.newverse.ui.kit.InputFieldSpec
import com.together.newverse.ui.kit.InputKind
import com.together.newverse.ui.kit.KitAction
import com.together.newverse.ui.kit.SelectField
import com.together.newverse.ui.kit.ToggleRow
import com.together.newverse.ui.kit.ToggleRowSpec
import com.together.newverse.ui.kit.ToggleStyle
import com.together.newverse.ui.kit.SelectFieldSpec
import com.together.newverse.ui.kit.SelectOption
import com.together.newverse.ui.kit.KitCard
import com.together.newverse.ui.kit.KitCardSpec
import com.together.newverse.ui.kit.KitDialog
import com.together.newverse.ui.kit.KitDialogSpec
import com.together.newverse.ui.kit.KitState
import com.together.newverse.ui.kit.KitTone
import com.together.newverse.ui.kit.PART_FOLD
import com.together.newverse.ui.kit.PART_OPEN
import com.together.newverse.ui.kit.PillSize
import com.together.newverse.ui.kit.PillTone
import com.together.newverse.ui.kit.PriceLineSpec
import com.together.newverse.ui.kit.PriceRow
import com.together.newverse.ui.kit.PriceRowSpec
import com.together.newverse.ui.kit.ProductHero
import com.together.newverse.ui.kit.ProductHeroSpec
import com.together.newverse.ui.kit.ProductRow
import com.together.newverse.ui.kit.ProductRowSpec
import com.together.newverse.ui.kit.QuantityStepper
import com.together.newverse.ui.kit.QuantityStepperSpec
import com.together.newverse.ui.kit.SectionHeader
import com.together.newverse.ui.kit.SectionHeaderSpec
import com.together.newverse.ui.kit.StateKind
import com.together.newverse.ui.kit.StateView
import com.together.newverse.ui.kit.StateViewSpec
import com.together.newverse.ui.kit.StatusPill
import com.together.newverse.ui.kit.StatusPillSpec
import com.together.newverse.ui.kit.StepperSize
import com.together.newverse.ui.theme.AppTheme
import com.together.newverse.ui.theme.NewverseTheme

/**
 * Every kit component in every state, for looking at rather than for use: the manual
 * review surface of the design system, and a stable target for Maestro screenshots
 * (`KitCatalogue/dark`, `KitCatalogue/large-text`, `KitCatalogue/{section}`).
 *
 * Reached from the About screen in debug builds only. Its labels are English on
 * purpose: they name components and states, which is developer vocabulary, and the
 * screen never reaches a buyer or seller.
 */
@Composable
fun KitCatalogueScreen(onBack: () -> Unit) {
    var dark by rememberSaveable { mutableStateOf(false) }
    var largeText by rememberSaveable { mutableStateOf(false) }
    val density = LocalDensity.current

    NewverseTheme(darkTheme = dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                CatalogueBar(dark, { dark = it }, largeText, { largeText = it }, onBack)
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale = if (largeText) 2f else 1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(AppTheme.dimens.spacing.l),
                        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.xxl)
                    ) {
                        Buttons()
                        Cards()
                        Inputs()
                        Dialogs()
                        Pills()
                        IconActions()
                        Chips()
                        Selects()
                        Toggles()
                        Avatars()
                        Headers()
                        States()
                        Steppers()
                        Prices()
                        Products()
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogueBar(
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    largeText: Boolean,
    onLargeText: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(AppTheme.dimens.spacing.m),
            verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.xs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ActionButton(ActionButtonSpec("catalogue-back", "Back", ButtonVariant.Text), { onBack() })
                Text("Kit catalogue", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            }
            Toggle("Dark", "KitCatalogue/dark", dark, onDark)
            Toggle("Text 200 %", "KitCatalogue/large-text", largeText, onLargeText)
        }
    }
}

@Composable
private fun Toggle(label: String, tag: String, on: Boolean, onChange: (Boolean) -> Unit) {
    // The whole row is the switch, so its label is what a screen reader says.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label)
        Switch(checked = on, onCheckedChange = null)
    }
}

/** A titled group, tagged `KitCatalogue/{name}` so a flow can scroll to it. */
@Composable
private fun Section(name: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().testTag("KitCatalogue/$name"),
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)
    ) {
        Text(name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        HorizontalDivider()
        content()
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val states = listOf(KitState.Ready, KitState.Disabled, KitState.Loading)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Buttons() = Section("ActionButton") {
    ButtonVariant.entries.forEach { variant ->
        Caption(variant.name)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)) {
            states.forEach { state ->
                ActionButton(
                    ActionButtonSpec("${variant.name}-${state.name}", state.name, variant, icon = IconRef("check")),
                    {},
                    state = state
                )
            }
        }
    }
}

@Composable
private fun Cards() = Section("KitCard") {
    CardTone.entries.forEach { tone ->
        KitCard(KitCardSpec("tone-${tone.name}", tone = tone), {}) { Text("${tone.name}, raised") }
    }
    KitCard(KitCardSpec("flat", raised = false), {}) { Text("Flat") }
    KitCard(KitCardSpec("clickable", clickLabel = "Open"), {}) { Text("Clickable: one stop, a button") }
    var chosen by remember { mutableStateOf("a") }
    listOf("a", "b").forEach { option ->
        KitCard(
            KitCardSpec("option-$option", clickLabel = "Choose", selected = chosen == option),
            { if (it.part == PART_OPEN) chosen = option }
        ) { Text("Option $option") }
    }
    var expanded by remember { mutableStateOf(true) }
    KitCard(
        KitCardSpec(
            "fold",
            fold = CardFold("Folding", expanded, count = 2),
            headerAction = CardHeaderAction("Add", IconRef("add"))
        ),
        { if (it.part == PART_FOLD && it is KitAction.Toggle) expanded = it.on }
    ) {
        Text("First line of the body")
        Text("Second line of the body")
    }
    KitCard(KitCardSpec("disabled", clickLabel = "Open"), {}, state = KitState.Disabled) { Text("Disabled") }
    KitCard(KitCardSpec("loading"), {}, state = KitState.Loading) { Text("Never shown") }
}

@Composable
private fun Inputs() = Section("InputField") {
    var text by remember { mutableStateOf("Tomaten") }
    var password by remember { mutableStateOf("secret") }
    var limited by remember { mutableStateOf("Kurz") }
    var query by remember { mutableStateOf("Äpfel") }
    val keep: (KitAction, (String) -> Unit) -> Unit = { a, set -> if (a is KitAction.TextChange) set(a.text) }
    InputField(InputFieldSpec("text", "Name", text, supporting = "Supporting text", icon = IconRef("person")), { keep(it) { v -> text = v } })
    InputField(InputFieldSpec("error", "E-mail", "not-an-address", InputKind.Email, error = "Not an e-mail address", icon = IconRef("email")), {})
    InputField(InputFieldSpec("password", "Password", password, InputKind.Password, icon = IconRef("lock")), { keep(it) { v -> password = v } })
    InputField(InputFieldSpec("counter", "Note", limited, maxLength = 20), { keep(it) { v -> limited = v } })
    InputField(InputFieldSpec("suffix", "Price", "2,50", InputKind.Decimal, suffix = "€"), {})
    InputField(InputFieldSpec("disabled", "Disabled", "Cannot change"), {}, state = KitState.Disabled)
    InputField(
        InputFieldSpec("search", "Search products", query, InputKind.Search, placeholder = "Search products…", ime = InputIme.Search, clearLabel = "Clear search"),
        { a -> keep(a) { v -> query = v }; if (a is KitAction.Invoke && a.part == PART_CLEAR) query = "" },
    )
}

@Composable
private fun Dialogs() = Section("KitDialog") {
    var open by remember { mutableStateOf<String?>(null) }
    ActionButton(ActionButtonSpec("open-question", "Open a question", ButtonVariant.Secondary), { open = "question" })
    ActionButton(ActionButtonSpec("open-picker", "Open a picker", ButtonVariant.Secondary), { open = "picker" })
    ActionButton(ActionButtonSpec("open-busy", "Open a busy dialog", ButtonVariant.Secondary), { open = "busy" })
    val cancel = ActionButtonSpec("cancel", "Cancel", ButtonVariant.Text)
    when (open) {
        "question" -> KitDialog(
            KitDialogSpec("question", "Cancel the order?", "This cannot be undone.", ActionButtonSpec("confirm", "Cancel order", ButtonVariant.Negative), listOf(cancel)),
            { open = null }
        )
        "picker" -> KitDialog(KitDialogSpec("picker", "Choose a day", others = listOf(cancel)), { open = null }) {
            listOf("Thursday", "Saturday").forEach { day ->
                KitCard(KitCardSpec("day-$day", raised = false, clickLabel = "Choose", selected = false), { open = null }) { Text(day) }
            }
        }
        "busy" -> KitDialog(
            KitDialogSpec("busy", "Merging", "The confirm button is busy; Back is ignored.", ActionButtonSpec("confirm", "Merge"), listOf(cancel)),
            { open = null },
            state = KitState.Loading
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pills() = Section("StatusPill") {
    PillSize.entries.forEach { size ->
        Caption(size.name)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)) {
            PillTone.entries.forEach { tone ->
                StatusPill(StatusPillSpec("${size.name}-${tone.name}", tone.name, tone, size))
            }
        }
    }
}

@Composable
private fun Chips() = Section("ChipRow") {
    var days by remember { mutableStateOf(setOf("mon")) }
    var market by remember { mutableStateOf("a") }
    Caption("Multi, wraps")
    ChipRow(
        ChipRowSpec("days", listOf("mon", "tue", "wed").map { ChipSpec(it, it, it in days) }, wrap = true),
        { a -> if (a is KitAction.Toggle) days = if (a.on) days + a.part else days - a.part },
    )
    Caption("Single, scrolls")
    ChipRow(
        ChipRowSpec("market", listOf("a", "b", "c").map { ChipSpec(it, "Market $it", it == market) }, ChipChoice.Single),
        { a -> market = a.part },
    )
    Caption("On but subtracting")
    ChipRow(ChipRowSpec("minus", listOf(ChipSpec("fav", "Without favourites", true, IconRef("close")))), {})
    Caption("Disabled")
    ChipRow(ChipRowSpec("off", listOf(ChipSpec("x", "Off", true), ChipSpec("y", "Off", false))), {}, state = KitState.Disabled)
}

@Composable
private fun Selects() = Section("SelectField") {
    var unit by remember { mutableStateOf<String?>("kg") }
    val units = listOf("kg", "Stück", "Bund").map { SelectOption(it, it) }
    SelectField(SelectFieldSpec("unit", "Unit", units, unit), { a -> if (a is KitAction.Select) unit = a.part })
    Caption("Nothing picked yet")
    SelectField(SelectFieldSpec("empty", "Category", units, supporting = "Pick one"), {})
    Caption("Disabled")
    SelectField(SelectFieldSpec("off", "Unit", units, "kg"), {}, state = KitState.Disabled)
}

@Composable
private fun Toggles() = Section("ToggleRow") {
    var push by remember { mutableStateOf(true) }
    var terms by remember { mutableStateOf(false) }
    ToggleRow(
        ToggleRowSpec("push", "Push notifications", push, description = "On this device", icon = IconRef("notifications")),
        { a -> if (a is KitAction.Toggle) push = a.on },
    )
    ToggleRow(
        ToggleRowSpec("terms", "I accept the terms", terms, style = ToggleStyle.Checkbox),
        { a -> if (a is KitAction.Toggle) terms = a.on },
    )
    Caption("Disabled")
    ToggleRow(ToggleRowSpec("off", "Only when not ordered", true), {}, state = KitState.Disabled)
}

@Composable
private fun IconActions() = Section("IconAction") {
    Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)) {
        IconAction(IconActionSpec("plain", IconRef("edit"), "Edit"), {})
        IconAction(IconActionSpec("dot", IconRef("notifications"), "Notifications", badge = IconBadge("new")), {})
        IconAction(IconActionSpec("count", IconRef("message"), "Messages", badge = IconBadge("12 new", 12)), {})
        IconAction(IconActionSpec("fav-off", IconRef("favorite-border"), "Favourite", selected = false, selectedIcon = IconRef("favorite")), {})
        IconAction(IconActionSpec("fav-on", IconRef("favorite-border"), "Favourite", selected = true, selectedIcon = IconRef("favorite"), tone = KitTone.Negative), {})
        IconAction(IconActionSpec("off", IconRef("delete"), "Delete"), {}, state = KitState.Disabled)
        IconAction(IconActionSpec("busy", IconRef("send"), "Send"), {}, state = KitState.Loading)
    }
}

@Composable
private fun Avatars() = Section("Avatar") {
    Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)) {
        AvatarSize.entries.forEach { size ->
            Avatar(AvatarSpec("initials-${size.name}", AvatarContent.Initials("Mandy Leiter"), size))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.s)) {
        Avatar(AvatarSpec("icon", AvatarContent.Glyph(IconRef("person")), label = "Profile", tone = KitTone.Tertiary))
        Avatar(AvatarSpec("flag", AvatarContent.Flag("DE"), label = "Germany", tone = KitTone.Neutral))
        Avatar(AvatarSpec("broken", AvatarContent.Picture(ImageRef("https://invalid.example/none.png")), label = "No photo"))
        Avatar(AvatarSpec("busy", AvatarContent.Initials("x")), state = KitState.Loading)
    }
}

@Composable
private fun Headers() = Section("SectionHeader") {
    KitTone.entries.forEach { tone ->
        SectionHeader(SectionHeaderSpec("h-${tone.name}", "${tone.name} header", "With a subtitle", IconRef("calendar"), tone))
    }
    SectionHeader(SectionHeaderSpec("medium", "Medium, no icon", size = HeaderSize.Medium))
}

@Composable
private fun States() = Section("StateView") {
    StateKind.entries.forEach { kind ->
        StateView(
            StateViewSpec("s-${kind.name}", kind, "${kind.name} title", "A message that explains it", "Retry".takeIf { kind == StateKind.Error }),
            {}
        )
    }
}

@Composable
private fun Steppers() = Section("QuantityStepper") {
    var pieces by remember { mutableDoubleStateOf(2.0) }
    var weight by remember { mutableDoubleStateOf(0.5) }
    val take: (KitAction, (Double) -> Unit) -> Unit = { a, set -> if (a is KitAction.ValueChange) set(a.value) }
    StepperSize.entries.forEach { size ->
        Caption("${size.name}, by the piece and by weight")
        QuantityStepper(QuantityStepperSpec("pieces-${size.name}", pieces, "Stück", weightBased = false, size = size), { take(it) { v -> pieces = v } })
        QuantityStepper(QuantityStepperSpec("weight-${size.name}", weight, "kg", weightBased = true, size = size), { take(it) { v -> weight = v } })
    }
    QuantityStepper(QuantityStepperSpec("disabled", 1.0, "Stück", weightBased = false), {}, state = KitState.Disabled)
}

@Composable
private fun Prices() = Section("PriceRow") {
    PriceRow(
        PriceRowSpec(
            "adjusted", "Catalogue price", 2.50,
            listOf(PriceLineSpec("Market surcharge", 0.30), PriceLineSpec("Regulars' discount", -0.20)),
            2.60
        )
    )
    Caption("Nothing adjusted draws nothing:")
    PriceRow(PriceRowSpec("plain", "Catalogue price", 2.50, emptyList(), 2.50))
}

@Composable
private fun Products() = Section("ProductRow, ProductTile and ProductHero") {
    var picked by remember { mutableStateOf(false) }
    ProductRow(ProductRowSpec("row", "Feigenbananen", "", 2.30, "kg", BadgeKey.REGIONAL), {})
    ProductRow(ProductRowSpec("row-select", "Erdbeeren", "", 5.69, "Schale", BadgeKey.SEASON, selected = picked), { picked = !picked })
    ProductRow(ProductRowSpec("row-loading", "", "", 0.0, ""), {}, state = KitState.Loading)
    Row(horizontalArrangement = Arrangement.spacedBy(AppTheme.dimens.spacing.m)) {
        ProductTile(
            ProductTileSpec("tile", "Siglinde Kartoffeln", "", 3.33, "kg", BadgeKey.REGIONAL, note = "Nur noch wenige", detailsLabel = "Details"),
            {},
            modifier = Modifier.weight(1f),
        )
        ProductTile(ProductTileSpec("tile-loading", "", "", 0.0, ""), {}, modifier = Modifier.weight(1f), state = KitState.Loading)
    }
    var amount by remember { mutableDoubleStateOf(0.0) }
    ProductHero(
        ProductHeroSpec(
            id = "hero", name = "Granny Smith", unit = "kg", unitPrice = 2.30,
            badge = BadgeKey.NEW, scarcity = ArticleScarcity.LIMITED, amount = amount
        ),
        { if (it is KitAction.ValueChange) amount = it.value }
    )
    ProductHero(
        ProductHeroSpec(id = "hero-off", name = "Rhabarber", unit = "Bund", unitPrice = 3.00, sellable = false),
        {}
    )
    ProductHero(ProductHeroSpec(id = "hero-loading", name = "", unit = "", unitPrice = 0.0), {}, state = KitState.Loading)
}
