package app.odysseus.platform.monitor

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import app.odysseus.core.model.UiNode

/** UiNode over AccessibilityNodeInfo. Children are read lazily, once, on the monitor thread. */
class NodeAdapter(val info: AccessibilityNodeInfo) : UiNode {
    override val viewId: String? get() = info.viewIdResourceName
    override val className: String? get() = info.className?.toString()
    override val text: String? get() = info.text?.toString()
    override val description: String? get() = info.contentDescription?.toString()
    override val children: List<UiNode> by lazy { (0 until info.childCount).mapNotNull { info.getChild(it)?.let(::NodeAdapter) } }
    fun boundsInScreen(): Rect = Rect().also(info::getBoundsInScreen)
}
