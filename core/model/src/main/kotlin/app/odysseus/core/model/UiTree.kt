package app.odysseus.core.model

/** Read-only view of one on-screen element. Implemented over AccessibilityNodeInfo by the platform. */
interface UiNode {
    val viewId: String?
    val className: String?
    val text: String?
    val description: String?
    val children: List<UiNode>
}

/** The active window: which app owns it, and its element tree. */
data class UiTree(val pkg: PackageName, val root: UiNode)

/** Breadth-first, bounded walk so a pathological tree cannot stall the monitor thread. */
fun UiTree.nodes(maxDepth: Int = 25, maxNodes: Int = 400): List<UiNode> {
    val out = ArrayList<UiNode>(64)
    var level = listOf(root); var depth = 0
    while (level.isNotEmpty() && depth <= maxDepth && out.size < maxNodes) {
        out += level.take(maxNodes - out.size)
        level = level.flatMap(UiNode::children); depth++
    }
    return out
}
