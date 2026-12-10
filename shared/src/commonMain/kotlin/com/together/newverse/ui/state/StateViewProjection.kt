package com.together.newverse.ui.state

import androidx.compose.runtime.Composable
import com.together.newverse.ui.kit.StateKind
import com.together.newverse.ui.kit.StateViewSpec
import newverse.shared.generated.resources.Res
import newverse.shared.generated.resources.button_retry
import newverse.shared.generated.resources.state_error_denied_message
import newverse.shared.generated.resources.state_error_denied_title
import newverse.shared.generated.resources.state_error_general_message
import newverse.shared.generated.resources.state_error_general_title
import newverse.shared.generated.resources.state_error_network_message
import newverse.shared.generated.resources.state_error_network_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The texts an error is shown with, by kind; [ErrorState.message] is for the log. */
internal fun ErrorType.texts(): Pair<StringResource, StringResource> = when (this) {
    ErrorType.NETWORK -> Res.string.state_error_network_title to Res.string.state_error_network_message
    ErrorType.AUTHORIZATION, ErrorType.AUTHENTICATION ->
        Res.string.state_error_denied_title to Res.string.state_error_denied_message
    else -> Res.string.state_error_general_title to Res.string.state_error_general_message
}

/** The error as a [StateViewSpec], with a retry button when it can be retried. */
@Composable
fun ErrorState.toStateViewSpec(id: String): StateViewSpec {
    val (title, message) = type.texts()
    return StateViewSpec(
        id = id,
        kind = StateKind.Error,
        title = stringResource(title),
        message = stringResource(message),
        actionLabel = if (retryable) stringResource(Res.string.button_retry) else null,
    )
}

/** An [AsyncState.Error] in the shared error shape: its kind read from the cause, or the message. */
fun com.together.newverse.ui.state.core.AsyncState.Error.toErrorState(): ErrorState = ErrorState(
    message = message,
    type = ErrorType.of(cause ?: Throwable(message)),
    retryable = retryable,
)
