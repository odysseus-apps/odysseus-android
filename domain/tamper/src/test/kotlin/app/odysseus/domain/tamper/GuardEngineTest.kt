package app.odysseus.domain.tamper

import app.odysseus.core.model.PackageName
import app.odysseus.core.model.RuleId
import app.odysseus.core.model.UiNode
import app.odysseus.core.model.UiTree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private data class Node(
    override val viewId: String? = null, override val className: String? = null,
    override val text: String? = null, override val description: String? = null,
    override val children: List<UiNode> = emptyList(),
) : UiNode

class GuardEngineTest {
    private val settings = PackageName.parse("com.android.settings")!!
    private val rules = """
        # own accessibility page: the marker is in our service description
        rule:a11y-own-page pkg:com.android.settings textcontains:"ODY-M4ST" action:evict
        rule:a11y-disable pkg:com.android.settings id:com.android.settings:id/permission_disable_cancel_button +textcontains:"Odysseus" action:click
        rule:admin-page pkg:com.android.settings id:com.android.settings:id/admin_name text:Odysseus action:evict
        rule:safe-mode pkg:com.android.systemui desccontains:"safe mode" action:evict
        rule:not-while-loading pkg:com.android.settings text:"Force stop" -id:loading action:evict
    """.trimIndent()
    private val engine = GuardEngine(GuardRules.parse(rules).rules)

    private fun tree(pkg: String, vararg nodes: UiNode) = UiTree(PackageName.parse(pkg)!!, Node(children = nodes.toList()))

    @Test fun `the marker on our own accessibility page triggers eviction`() {
        val hit = engine.evaluate(tree("com.android.settings", Node(text = "Watches the screen. ⚓ Watch ID · ODY-M4ST")), bound = true)
        assertEquals(RuleId("a11y-own-page"), hit?.rule); assertEquals(GuardAction.EVICT, hit?.action)
    }

    @Test fun `the disable dialog is cancelled only when it is about Odysseus`() {
        val cancel = Node(viewId = "com.android.settings:id/permission_disable_cancel_button", text = "Cancel")
        val ours = engine.evaluate(tree("com.android.settings", cancel, Node(text = "Turn off Odysseus?")), bound = true)
        assertEquals(GuardAction.CLICK, ours?.action); assertEquals(cancel, ours?.target)
        assertNull(engine.evaluate(tree("com.android.settings", cancel, Node(text = "Turn off Other App?")), bound = true))
    }

    @Test fun `other apps settings pages stay usable`() {
        assertNull(engine.evaluate(tree("com.android.settings", Node(viewId = "com.android.settings:id/admin_name", text = "Find My Device")), bound = true))
    }

    @Test fun `description matching is case insensitive and works deep in the tree`() {
        val deep = Node(children = listOf(Node(children = listOf(Node(description = "Restart in Safe Mode")))))
        assertEquals(RuleId("safe-mode"), engine.evaluate(tree("com.android.systemui", deep), bound = true)?.rule)
    }

    @Test fun `guards are off when the user is not bound`() {
        assertNull(engine.evaluate(tree("com.android.settings", Node(text = "ODY-M4ST")), bound = false))
    }

    @Test fun `absent modifiers block the match while their node is on screen`() {
        assertNull(engine.evaluate(tree("com.android.settings", Node(text = "Force stop"), Node(viewId = "loading")), bound = true))
        assertEquals(RuleId("not-while-loading"), engine.evaluate(tree("com.android.settings", Node(text = "Force stop")), bound = true)?.rule)
    }

    @Test fun `class can be matched by regex, so any switch widget counts`() {
        val e = GuardEngine(GuardRules.parse("rule:sw pkg:com.android.settings textcontains:Odysseus +class~:Switch action:evict").rules)
        val page = { cls: String -> UiTree(settings, Node(children = listOf(Node(text = "Use Odysseus"), Node(className = cls)))) }
        assertEquals(RuleId("sw"), e.evaluate(page("android.widget.Switch"), bound = true)?.rule)
        assertEquals(RuleId("sw"), e.evaluate(page("com.google.android.material.materialswitch.MaterialSwitch"), bound = true)?.rule)
        assertNull(e.evaluate(page("android.widget.TextView"), bound = true))
    }

    @Test fun `bad lines are reported with their line number, good ones still load`() {
        val parsed = GuardRules.parse("rule:ok pkg:com.android.settings text:x action:evict\nrule:nopkg text:x action:evict\nrule:bad pkg:com.a.b text:x action:explode")
        assertEquals(1, parsed.rules.size)
        assertEquals(listOf(2, 3), parsed.errors.map { it.line })
        assertTrue(parsed.errors.all { it.reason.isNotBlank() })
    }

    @Test fun `traversal is bounded so a huge tree cannot stall the monitor`() {
        var n: UiNode = Node(text = "ODY-M4ST")
        repeat(100) { n = Node(children = listOf(n)) }
        assertNull(engine.evaluate(UiTree(settings, n), bound = true))
    }
}
