package app.odysseus.feature.setup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.res.stringResource

/** Developer-only switches. This is the debug variant; the release variant (src/release) has none of this. */
internal object DebugOptions { const val ENABLED = true }

/** Test mode: cartoons count as hits, so detection can be checked without sensitive material. */
@Composable
internal fun DebugToggles(vm: SetupViewModel) {
    val c by vm.draft.collectAsState()
    Toggle(stringResource(R.string.filter_test), c.detection.testMode) { v -> vm.edit { it.copy(detection = it.detection.copy(testMode = v)) } }
}
