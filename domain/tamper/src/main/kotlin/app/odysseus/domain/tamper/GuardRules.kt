package app.odysseus.domain.tamper

import app.odysseus.core.model.PackageName
import app.odysseus.core.model.RuleId

data class RuleError(val line: Int, val reason: String)
data class ParsedRules(val rules: List<GuardRule>, val errors: List<RuleError>)

/**
 * Parses guard rules written in a simple line-based syntax, one rule per line:
 * `rule:<id> pkg:<a,b> [id:|class:|class~:|text:|desc:|textcontains:|desccontains:|text~:|desc~:]… [+key:v] [-key:v] action:<evict|click|cancel_dialog>`
 */
object GuardRules {
    private val TOKEN = Regex("""([+\-]?[A-Za-z~]+):("([^"]*)"|\S+)""")

    fun parse(source: String): ParsedRules {
        val rules = mutableListOf<GuardRule>(); val errors = mutableListOf<RuleError>()
        source.lineSequence().forEachIndexed { i, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            runCatching { parseLine(line) }.fold(rules::add) { errors += RuleError(i + 1, it.message ?: "invalid rule") }
        }
        return ParsedRules(rules, errors)
    }

    private fun parseLine(line: String): GuardRule {
        val target = mutableListOf<NodeMatcher>(); val require = mutableListOf<NodeMatcher>(); val exclude = mutableListOf<NodeMatcher>()
        var id: String? = null; var pkgs: Set<PackageName>? = null; var action: GuardAction? = null
        TOKEN.findAll(line).forEach { m ->
            val key = m.groupValues[1].lowercase(); val value = m.groups[3]?.value ?: m.groupValues[2]
            when {
                key == "rule" -> id = value
                key == "pkg" -> pkgs = value.split(',').map { PackageName.parse(it) ?: error("bad package '$it'") }.toSet()
                key == "action" -> action = GuardAction.entries.firstOrNull { it.name.equals(value, true) } ?: error("unknown action '$value'")
                key.startsWith("+") -> require += matcher(key.drop(1), value)
                key.startsWith("-") -> exclude += matcher(key.drop(1), value)
                else -> target += matcher(key, value)
            }
        }
        return GuardRule(
            RuleId(id ?: error("missing rule:")), pkgs ?: error("missing pkg:"), target, require, exclude,
            action ?: error("missing action:"),
        )
    }

    private fun matcher(key: String, v: String): NodeMatcher = when (key) {
        "id" -> NodeMatcher.Id(v)
        "class" -> NodeMatcher.Class(v)
        "class~" -> NodeMatcher.ClassRegex(Regex(v, RegexOption.IGNORE_CASE))
        "text" -> NodeMatcher.Text(v)
        "desc" -> NodeMatcher.Desc(v.split(','))
        "textcontains" -> NodeMatcher.TextContains(v)
        "desccontains" -> NodeMatcher.DescContains(v)
        "text~" -> NodeMatcher.TextRegex(Regex(v, RegexOption.IGNORE_CASE))
        "desc~" -> NodeMatcher.DescRegex(Regex(v, RegexOption.IGNORE_CASE))
        else -> error("unknown key '$key'")
    }
}
