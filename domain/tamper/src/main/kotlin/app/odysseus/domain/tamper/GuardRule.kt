package app.odysseus.domain.tamper

import app.odysseus.core.model.PackageName
import app.odysseus.core.model.RuleId
import app.odysseus.core.model.UiNode

enum class GuardAction { EVICT, CLICK, CANCEL_DIALOG }

/** One condition on one element. */
sealed interface NodeMatcher {
    fun matches(n: UiNode): Boolean
    data class Id(val id: String) : NodeMatcher { override fun matches(n: UiNode) = n.viewId == id }
    data class Class(val name: String) : NodeMatcher { override fun matches(n: UiNode) = n.className == name }
    data class ClassRegex(val regex: Regex) : NodeMatcher { override fun matches(n: UiNode) = n.className?.let(regex::containsMatchIn) == true }
    data class Text(val text: String) : NodeMatcher { override fun matches(n: UiNode) = n.text.equals(text, ignoreCase = true) }
    data class Desc(val options: List<String>) : NodeMatcher { override fun matches(n: UiNode) = options.any { n.description.equals(it, ignoreCase = true) } }
    data class TextContains(val part: String) : NodeMatcher { override fun matches(n: UiNode) = n.text?.contains(part, ignoreCase = true) == true }
    data class DescContains(val part: String) : NodeMatcher { override fun matches(n: UiNode) = n.description?.contains(part, ignoreCase = true) == true }
    data class TextRegex(val regex: Regex) : NodeMatcher { override fun matches(n: UiNode) = n.text?.let(regex::containsMatchIn) == true }
    data class DescRegex(val regex: Regex) : NodeMatcher { override fun matches(n: UiNode) = n.description?.let(regex::containsMatchIn) == true }
}

data class GuardRule(
    val id: RuleId,
    val packages: Set<PackageName>,
    val target: List<NodeMatcher>,
    val require: List<NodeMatcher>,
    val exclude: List<NodeMatcher>,
    val action: GuardAction,
)
