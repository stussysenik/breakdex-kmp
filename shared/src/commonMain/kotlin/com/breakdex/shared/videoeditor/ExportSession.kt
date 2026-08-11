package com.breakdex.shared.videoeditor

import com.breakdex.shared.Outcome
import com.breakdex.shared.VideoEditorSeam
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives a single export and owns the export-button guard (video-editor spec
 * req 6).
 *
 * The shell binds the export control's enabled state to [isEnabled]: it is
 * disabled while an export is in flight OR the session is not ready, and
 * re-enables ONLY when the in-flight export reaches a terminal state
 * ([ExportProgress.Done] or failure) — never a timer, never an optimistic
 * guess. [export] launches at most one export at a time: a second call while one
 * is in flight is ignored, so a double-tap runs exactly one export.
 *
 * The session is constructed with a [VideoEditorSeam] and a [CoroutineScope] it
 * owns the export coroutine in. The scope is injected (never grabbed from
 * globals) so tests run it under `runTest`.
 */
class ExportSession(
    private val seam: VideoEditorSeam,
    private val scope: CoroutineScope,
) {
    /** The export lifecycle, as the shell sees it. */
    sealed interface State {
        data object Ready : State
        data class Exporting(val progress: ExportProgress) : State
        data object Done : State
        data class Error(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Ready)
    val state: StateFlow<State> = _state.asStateFlow()

    /** True only when idle (Ready/Done/Error) — the enabled state of the button. */
    val isEnabled: Boolean
        get() = _state.value !is State.Exporting

    /**
     * Begin an export of [composition]. No-op if one is already in flight — the
     * double-tap guard. Returns immediately; the shell observes progress through
     * [state].
     */
    fun export(composition: Composition) {
        if (_state.value is State.Exporting) return
        scope.launch {
            // Guard again inside the coroutine: a tap that lands between the
            // check above and this launch must not start a second export.
            if (_state.value is State.Exporting) return@launch
            when (val composed = seam.compose(composition)) {
                is Outcome.Success -> runExport(composed.value)
                is Outcome.Failed -> _state.value = State.Error(composed.error.message)
            }
        }
    }

    private suspend fun runExport(composition: Composition) {
        try {
            seam.export(composition).collect { progress ->
                _state.value = if (progress.isDone) State.Done
                else State.Exporting(progress)
            }
        } catch (t: Throwable) {
            _state.value = State.Error(t.message ?: "export failed")
        }
    }
}
