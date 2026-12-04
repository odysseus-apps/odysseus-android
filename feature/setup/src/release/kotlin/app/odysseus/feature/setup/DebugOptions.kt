package app.odysseus.feature.setup

import androidx.compose.runtime.Composable

/** Release variant: no developer switches exist. */
internal object DebugOptions { const val ENABLED = false }

@Composable
internal fun DebugToggles(vm: SetupViewModel) = Unit
