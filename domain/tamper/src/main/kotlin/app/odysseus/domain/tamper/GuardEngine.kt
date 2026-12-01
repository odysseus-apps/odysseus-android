package app.odysseus.domain.tamper

import app.odysseus.core.model.RuleId
import app.odysseus.core.model.UiNode
import app.odysseus.core.model.UiTree
import app.odysseus.core.model.nodes

data class GuardHit(val rule: RuleId, val action: GuardAction, val target: UiNode)

/** Matches guard rules against the active window. */
class GuardEngine(private val rules: List<GuardRule>) {
    /** Guards only run while the user is bound. */
    fun evaluate(tree: UiTree, bound: Boolean): GuardHit? {
        if (!bound) return null
        val active = rules.filter { tree.pkg in it.packages }
        if (active.isEmpty()) return null
        val nodes = tree.nodes(MAX_DEPTH, MAX_NODES)
        return active.firstNotNullOfOrNull { hit(it, tree.root, nodes) }
    }

    private fun hit(rule: GuardRule, root: UiNode, nodes: List<UiNode>): GuardHit? {
        if (rule.exclude.any { m -> nodes.any(m::matches) }) return null
        if (!rule.require.all { m -> nodes.any(m::matches) }) return null
        val target = if (rule.target.isEmpty()) root else nodes.firstOrNull { n -> rule.target.all { it.matches(n) } } ?: return null
        return GuardHit(rule.id, rule.action, target)
    }

    companion object {
        const val MAX_DEPTH = 25
        const val MAX_NODES = 400
        /** Appended to the accessibility-service and device-admin descriptions; identical in every locale. */
        const val MARKER = "ODY-M4ST"
    }
}
