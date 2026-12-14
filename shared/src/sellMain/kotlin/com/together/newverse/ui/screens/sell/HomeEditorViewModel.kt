package com.together.newverse.ui.screens.sell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.together.newverse.domain.model.FeedSection
import com.together.newverse.domain.model.ScreenSpec
import com.together.newverse.domain.model.SectionKind
import com.together.newverse.domain.repository.AuthRepository
import com.together.newverse.domain.repository.ScreenSpecRepository
import com.together.newverse.domain.repository.UnreadableDocumentException
import com.together.newverse.domain.repository.valueToEdit
import com.together.newverse.ui.state.ErrorState
import com.together.newverse.ui.state.ErrorType
import com.together.newverse.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The seller's home as they are editing it (doc/guides/server-driven-ui.md). Pure:
 * every edit is a function from one draft to the next, and [canSave] asks the same
 * questions the buy app asks before it draws a stored home, so what the seller can
 * save is what the buyer sees.
 *
 * The editor works on the FEED template's whole section list, the catalogue
 * included: it can move, but not be switched off or removed, because it is where a
 * buyer's search lands. An empty catalogue title keeps the app's own heading.
 */
data class HomeDraft(val spec: ScreenSpec = START) {
    val sections: List<FeedSection> get() = spec.sections

    /** A section the buy app could not draw, by id: the editor marks it. */
    val problems: Set<String> get() = sections.filterNot { it.isUsable }.map { it.id }.toSet()

    val canSave: Boolean get() = spec.isUsable && problems.isEmpty()

    val canAdd: Boolean get() = sections.size < ScreenSpec.MAX_SECTIONS

    fun withHero(show: Boolean) = copy(spec = spec.copy(showHero = show))

    /** [id] moved by [delta] places, clamped to the list. */
    fun move(id: String, delta: Int): HomeDraft {
        val from = sections.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return this
        val to = (from + delta).coerceIn(0, sections.lastIndex)
        if (to == from) return this
        val list = sections.toMutableList().apply { add(to, removeAt(from)) }
        return withSections(list)
    }

    fun edit(id: String, change: FeedSection.() -> FeedSection) =
        withSections(sections.map { if (it.id == id) it.change() else it })

    /** Switching off is for everything but the catalogue. */
    fun setActive(id: String, on: Boolean) = edit(id) { if (sectionKind == SectionKind.CATALOGUE) this else copy(active = on) }

    fun remove(id: String) =
        withSections(sections.filterNot { it.id == id && it.sectionKind != SectionKind.CATALOGUE })

    /** A new section of [kind] at the top, where the seller is looking. */
    fun add(kind: SectionKind, source: String = ""): HomeDraft {
        if (!canAdd || kind == SectionKind.CATALOGUE) return this
        val prefix = kind.name.lowercase()
        val id = generateSequence(1) { it + 1 }.map { "$prefix-$it" }.first { n -> sections.none { it.id == n } }
        val section = FeedSection(id = id, kind = kind.name, source = source)
        return withSections(listOf(section) + sections)
    }

    private fun withSections(list: List<FeedSection>) = copy(spec = spec.copy(sections = list))

    companion object {
        /** Today's home, with the catalogue keeping the app's own heading. */
        val START = ScreenSpec(
            sections = listOf(FeedSection(id = ScreenSpec.CATALOGUE_ID, kind = SectionKind.CATALOGUE.name)),
        )

        /** The stored home when the buy app would draw it, otherwise [START]. */
        fun of(stored: ScreenSpec?) = HomeDraft(stored?.takeIf { it.isUsable } ?: START)
    }
}

sealed interface HomeEditorOutcome {
    data object Saved : HomeEditorOutcome
    data object Reset : HomeEditorOutcome
    data class Failed(val reason: String) : HomeEditorOutcome
}

data class HomeEditorState(
    val loading: Boolean = true,
    val draft: HomeDraft = HomeDraft(),
    /** The catalogue's categories, for a product row's source. */
    val categories: List<String> = emptyList(),
    /** A home is stored, so resetting means something. */
    val stored: Boolean = false,
    val saving: Boolean = false,
    val outcome: HomeEditorOutcome? = null,
    /** Set when what is stored could not be read: there is nothing to edit, or to save. */
    val loadError: ErrorState? = null,
)

sealed interface HomeEditorAction {
    data class ShowHero(val show: Boolean) : HomeEditorAction
    data class Move(val id: String, val delta: Int) : HomeEditorAction
    data class SetActive(val id: String, val on: Boolean) : HomeEditorAction
    data class SetTitle(val id: String, val value: String) : HomeEditorAction
    data class SetSubtitle(val id: String, val value: String) : HomeEditorAction
    data class SetBody(val id: String, val value: String) : HomeEditorAction
    data class SetSource(val id: String, val source: String) : HomeEditorAction
    data class SetLimit(val id: String, val limit: Int) : HomeEditorAction
    data class Remove(val id: String) : HomeEditorAction
    data object AddNotice : HomeEditorAction
    data object AddProducts : HomeEditorAction
    data object Retry : HomeEditorAction
    data object Save : HomeEditorAction
    data object ResetToBundled : HomeEditorAction
}

/**
 * The seller's home editor: edits `ui/{uid}/home`, the buyer's home screen as data
 * (ScreenSpec, FEED). Writes under the signed-in seller's own uid. Refuses to save
 * what the buy app would refuse to draw.
 */
class HomeEditorViewModel(
    private val screenRepository: ScreenSpecRepository,
    private val authRepository: AuthRepository,
    private val categories: List<String> = emptyList(),
) : ViewModel() {

    private val _state = MutableStateFlow(HomeEditorState(categories = categories))
    val state: StateFlow<HomeEditorState> = _state.asStateFlow()

    init {
        load()
    }

    private fun load() {
        _state.update { it.copy(loading = true, loadError = null, outcome = null) }
        viewModelScope.launch {
            try {
                val sellerId = authRepository.getCurrentUserId().orEmpty()
                val spec = screenRepository.observe(sellerId, ScreenSpec.HOME).valueToEdit()
                _state.update { it.copy(loading = false, draft = HomeDraft.of(spec), stored = spec != null) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG) { "home read failed: ${e.message}" }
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

    fun onAction(action: HomeEditorAction) {
        when (action) {
            is HomeEditorAction.ShowHero -> edit { withHero(action.show) }
            is HomeEditorAction.Move -> edit { move(action.id, action.delta) }
            is HomeEditorAction.SetActive -> edit { setActive(action.id, action.on) }
            is HomeEditorAction.SetTitle -> edit { edit(action.id) { copy(title = action.value) } }
            is HomeEditorAction.SetSubtitle -> edit { edit(action.id) { copy(subtitle = action.value) } }
            is HomeEditorAction.SetBody -> edit { edit(action.id) { copy(body = action.value) } }
            is HomeEditorAction.SetSource -> edit { edit(action.id) { copy(source = action.source) } }
            is HomeEditorAction.SetLimit -> edit { edit(action.id) { copy(limit = action.limit) } }
            is HomeEditorAction.Remove -> edit { remove(action.id) }
            HomeEditorAction.AddNotice -> edit { add(SectionKind.NOTICE) }
            HomeEditorAction.AddProducts -> edit { add(SectionKind.PRODUCTS, DEFAULT_SOURCE) }
            HomeEditorAction.Retry -> load()
            HomeEditorAction.Save -> save()
            HomeEditorAction.ResetToBundled -> reset()
        }
    }

    private fun edit(change: HomeDraft.() -> HomeDraft) =
        _state.update { it.copy(draft = it.draft.change(), outcome = null) }

    private fun save() {
        val draft = _state.value.draft
        if (!draft.canSave || _state.value.saving || _state.value.loadError != null) return
        write { sellerId ->
            screenRepository.save(sellerId, draft.spec).getOrThrow()
            _state.update { it.copy(stored = true, outcome = HomeEditorOutcome.Saved) }
        }
    }

    private fun reset() {
        if (_state.value.saving) return
        write { sellerId ->
            screenRepository.remove(sellerId, ScreenSpec.HOME).getOrThrow()
            _state.update { it.copy(stored = false, loadError = null, draft = HomeDraft(), outcome = HomeEditorOutcome.Reset) }
        }
    }

    private fun write(block: suspend (sellerId: String) -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(saving = true, outcome = null) }
            try {
                val sellerId = authRepository.getCurrentUserId() ?: throw IllegalStateException("not signed in")
                block(sellerId)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG) { "home write refused: ${e.message}" }
                _state.update { it.copy(outcome = HomeEditorOutcome.Failed(e.message ?: "unknown")) }
            } finally {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    private companion object {
        const val TAG = "HomeEditorVM"

        /** A new product row starts on the season's products: the commonest wish. */
        const val DEFAULT_SOURCE = "badge:SEASON"
    }
}
