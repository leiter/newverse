package com.together.newverse.ui.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.together.newverse.ui.theme.AppTheme
import kotlinx.serialization.Serializable

/** Which of the three a [StateView] is. */
@Serializable
enum class StateKind { Empty, Error, Loading }

/**
 * What a list or screen shows in place of its content: nothing there, something
 * went wrong, or still on its way (doc/plans/humus-branch.md, Phase 3). The texts
 * arrive translated; for an error, `ErrorState.toStateViewSpec` picks them from
 * the kind of failure, so a buyer never reads an exception.
 */
@Serializable
data class StateViewSpec(
    val id: String,
    val kind: StateKind,
    val title: String,
    val message: String? = null,
    /** The button's label; no button when null. It reports [PART_RETRY]. */
    val actionLabel: String? = null,
)

const val STATE_VIEW = "StateView"
const val PART_RETRY = "retry"

/**
 * Title and message are read as one stop, and an empty or error state is announced
 * when it appears (a polite live region), since it usually replaces what the person
 * was looking at without their doing anything. Loading shows its title under the
 * spinner, and the title is its one stop.
 */
@Composable
fun StateView(
    spec: StateViewSpec,
    onAction: (KitAction) -> Unit,
    modifier: Modifier = Modifier,
    state: KitState = KitState.Ready,
) {
    val d = AppTheme.dimens
    Column(
        modifier = modifier.fillMaxWidth().padding(d.spacing.xxl).kitTag(STATE_VIEW, spec.id),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(d.spacing.m),
    ) {
        if (spec.kind == StateKind.Loading || state == KitState.Loading) {
            CircularProgressIndicator(modifier = Modifier.size(d.spacing.x3l).clearAndSetSemantics { })
            Text(
                spec.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            return@Column
        }
        Icon(
            imageVector = if (spec.kind == StateKind.Error) Icons.Default.CloudOff else Icons.Default.Inbox,
            contentDescription = null,
            tint = if (spec.kind == StateKind.Error) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(d.spacing.x4l),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(d.spacing.xs),
            modifier = Modifier.semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                heading()
            },
        ) {
            Text(
                spec.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            spec.message?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        spec.actionLabel?.let { label ->
            Button(
                onClick = { onAction(KitAction.Invoke(spec.id, PART_RETRY)) },
                enabled = state == KitState.Ready,
                modifier = Modifier.kitTag(STATE_VIEW, spec.id, PART_RETRY),
            ) { Text(label) }
        }
    }
}
