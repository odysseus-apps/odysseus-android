package app.odysseus.core.designsystem

import java.util.Locale
import kotlin.time.Duration

/** "1:05:09" or "05:09". Always Western digits (the user's choice for the Arabic UI too). */
fun countdownText(d: Duration): String = d.toComponents { h, m, s, _ ->
    if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%02d:%02d", m, s)
}
