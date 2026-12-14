package com.together.newverse.ui.screens.sell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.domain.repository.BrandDocument
import com.together.newverse.domain.repository.BrandRepository
import com.together.newverse.domain.repository.UnreadableDocumentException
import com.together.newverse.domain.repository.valueToEdit
import com.together.newverse.ui.brand.BodenschaetzeIdentity
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.ui.brand.problemsOf
import com.together.newverse.ui.theme.spec.BodenschaetzeTheme
import com.together.newverse.ui.theme.spec.BrandColour
import com.together.newverse.ui.theme.spec.ThemeSpec
import com.together.newverse.ui.theme.spec.brandColour
import com.together.newverse.ui.theme.spec.themeProblems
import com.together.newverse.ui.theme.spec.withBrandColour
import com.together.newverse.ui.state.ErrorState
import com.together.newverse.ui.state.ErrorType
import com.together.newverse.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The form of the brand editor, and everything derived from it. Pure: what the
 * seller typed, laid over the documents it started from ([baseIdentity],
 * [baseTheme]), so the parts the editor does not show (other languages, the rest
 * of the theme) are kept as they were.
 *
 * Texts are edited in German, the brand's first language; a buyer in another
 * language sees the German text until one in theirs is stored.
 */
data class BrandDraft(
    val name: String,
    val tagline: String,
    val colour: String,
    val logoUrl: String,
    val privacyUrl: String,
    val baseIdentity: BrandIdentity = BodenschaetzeIdentity,
    val baseTheme: ThemeSpec = BodenschaetzeTheme,
) {
    val identity: BrandIdentity
        get() = baseIdentity.copy(
            displayName = name.trim(),
            logo = logoUrl.trim().ifEmpty { BrandIdentity.BUNDLED_LOGO },
            tagline = baseIdentity.tagline.withText(LANGUAGE, tagline),
            privacyUrl = baseIdentity.privacyUrl.withText(LANGUAGE, privacyUrl),
        )

    /** The theme with the picked colour, or null when [colour] is not one. */
    val theme: ThemeSpec?
        get() = BrandColour.normalise(colour)?.let { baseTheme.withBrandColour(it) }

    val nameProblem: Boolean get() = name.trim().let { it.isEmpty() || it.length > BrandIdentity.MAX_NAME }
    val taglineProblem: Boolean get() = tagline.trim().length > BrandIdentity.MAX_TAGLINE
    val logoProblem: Boolean get() = logoUrl.isNotBlank() && !logoUrl.trim().startsWith("https://")
    val logoTooLong: Boolean get() = logoUrl.trim().length > BrandIdentity.MAX_URL
    val privacyProblem: Boolean get() = privacyUrl.isNotBlank() && !privacyUrl.trim().startsWith("https://")
    val privacyTooLong: Boolean get() = privacyUrl.trim().length > BrandIdentity.MAX_URL
    val colourInvalid: Boolean get() = theme == null

    /** The picked colour fails the contrast check, in light or dark. */
    val colourUnreadable: Boolean get() = theme?.let { themeProblems(it).isNotEmpty() } ?: false

    /** Nothing stands in the way of saving: the same checks the buy app applies. */
    val canSave: Boolean
        get() = !colourInvalid && !colourUnreadable && problemsOf(identity).isEmpty()

    companion object {
        const val LANGUAGE = "de"

        fun of(identity: BrandIdentity, theme: ThemeSpec) = BrandDraft(
            name = identity.displayName,
            tagline = identity.tagline[LANGUAGE].orEmpty(),
            colour = theme.brandColour.orEmpty(),
            logoUrl = identity.logo.takeIf { it != BrandIdentity.BUNDLED_LOGO }.orEmpty(),
            privacyUrl = identity.privacyUrl[LANGUAGE].orEmpty(),
            baseIdentity = identity,
            baseTheme = theme,
        )

        private fun Map<String, String>.withText(lang: String, text: String) =
            if (text.isBlank()) this - lang else this + (lang to text.trim())
    }
}

sealed interface BrandEditorOutcome {
    data object Saved : BrandEditorOutcome
    data object Reset : BrandEditorOutcome
    data class Failed(val reason: String) : BrandEditorOutcome
}

data class BrandEditorState(
    val loading: Boolean = true,
    val draft: BrandDraft = BrandDraft.of(BodenschaetzeIdentity, BodenschaetzeTheme),
    /** A brand is stored, so resetting means something. */
    val stored: Boolean = false,
    val saving: Boolean = false,
    val outcome: BrandEditorOutcome? = null,
    /** Set when what is stored could not be read: there is nothing to edit, or to save. */
    val loadError: ErrorState? = null,
)

sealed interface BrandEditorAction {
    data class SetName(val value: String) : BrandEditorAction
    data class SetTagline(val value: String) : BrandEditorAction
    data class SetColour(val value: String) : BrandEditorAction
    data class SetLogoUrl(val value: String) : BrandEditorAction
    data class SetPrivacyUrl(val value: String) : BrandEditorAction
    data object Retry : BrandEditorAction
    data object Save : BrandEditorAction
    data object ResetToBundled : BrandEditorAction
}

/**
 * The seller's brand editor (doc/guides/whitelabel.md): edits `brand/{uid}/identity`
 * and the brand colour of `brand/{uid}/theme`. Writes under the signed-in seller's
 * own uid, the only one the rules let them write. Refuses to save what the buy app
 * would refuse to show.
 */
class BrandEditorViewModel(
    private val brandRepository: BrandRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(BrandEditorState())
    val state: StateFlow<BrandEditorState> = _state.asStateFlow()

    init {
        load()
    }

    private fun load() {
        _state.update { it.copy(loading = true, loadError = null, outcome = null) }
        viewModelScope.launch {
            try {
                val sellerId = authRepository.getCurrentUserId().orEmpty()
                val theme = brandRepository.observeTheme(sellerId).valueToEdit()
                val identity = brandRepository.observeIdentity(sellerId).valueToEdit()
                _state.update {
                    it.copy(
                        loading = false,
                        draft = BrandDraft.of(identity ?: BodenschaetzeIdentity, theme ?: BodenschaetzeTheme),
                        stored = theme != null || identity != null,
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG) { "brand read failed: ${e.message}" }
                _state.update {
                    it.copy(
                        loading = false,
                        // Something is there, only unreadable: resetting is the way out.
                        stored = e is UnreadableDocumentException,
                        loadError = ErrorState(message = e.message.orEmpty(), type = ErrorType.of(e)),
                    )
                }
            }
        }
    }

    fun onAction(action: BrandEditorAction) {
        when (action) {
            is BrandEditorAction.SetName -> edit { copy(name = action.value) }
            is BrandEditorAction.SetTagline -> edit { copy(tagline = action.value) }
            is BrandEditorAction.SetColour -> edit { copy(colour = action.value) }
            is BrandEditorAction.SetLogoUrl -> edit { copy(logoUrl = action.value) }
            is BrandEditorAction.SetPrivacyUrl -> edit { copy(privacyUrl = action.value) }
            BrandEditorAction.Retry -> load()
            BrandEditorAction.Save -> save()
            BrandEditorAction.ResetToBundled -> reset()
        }
    }

    private fun edit(change: BrandDraft.() -> BrandDraft) =
        _state.update { it.copy(draft = it.draft.change(), outcome = null) }

    private fun save() {
        val draft = _state.value.draft
        val theme = draft.theme
        if (!draft.canSave || theme == null || _state.value.saving || _state.value.loadError != null) return
        write {
            brandRepository.saveTheme(it, theme).getOrThrow()
            brandRepository.saveIdentity(it, draft.identity).getOrThrow()
            _state.update { s ->
                s.copy(stored = true, outcome = BrandEditorOutcome.Saved,
                    draft = BrandDraft.of(draft.identity, theme))
            }
        }
    }

    private fun reset() {
        if (_state.value.saving) return
        write {
            brandRepository.remove(it, BrandDocument.THEME).getOrThrow()
            brandRepository.remove(it, BrandDocument.IDENTITY).getOrThrow()
            _state.update { s ->
                s.copy(stored = false, loadError = null, outcome = BrandEditorOutcome.Reset,
                    draft = BrandDraft.of(BodenschaetzeIdentity, BodenschaetzeTheme))
            }
        }
    }

    private fun write(block: suspend (sellerId: String) -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(saving = true, outcome = null) }
            try {
                val sellerId = authRepository.getCurrentUserId()
                    ?: throw IllegalStateException("not signed in")
                block(sellerId)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG) { "brand write refused: ${e.message}" }
                _state.update { it.copy(outcome = BrandEditorOutcome.Failed(e.message ?: "unknown")) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    private companion object {
        const val TAG = "BrandEditorVM"
    }
}
