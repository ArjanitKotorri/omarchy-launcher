package com.omarchy.launcher.data

import com.omarchy.launcher.theme.OmarchyPalette
import java.math.BigDecimal
import java.math.RoundingMode

sealed interface WalkerResult {
    data class AppMatch(val app: AppInfo, val score: Int) : WalkerResult
    data class WebAppMatch(val webApp: WebAppItem, val score: Int) : WalkerResult
    data class CommandMatch(
        val id: String,
        val title: String,
        val subtitle: String,
        val commandText: String,
    ) : WalkerResult
    data class CalcResult(val expression: String, val value: String) : WalkerResult
    data class WebSearchResult(val query: String) : WalkerResult
}

object CommandEngine {

    private val builtInCommands = listOf(
        Triple("windows", ">windows", "Open Omarchy Super+Tab Window Switcher"),
        Triple("bg", ">bg next", "Cycle to the next curated wallpaper for this theme"),
        Triple("nav", ">nav", "Toggle system 3-button navigation bar visibility"),
        Triple("menu", ">menu", "Open the Omarchy Menu"),
        Triple("gestures", ">gestures", "Open Accessibility Settings for Omarchy Edge Gestures"),
        Triple("default", ">default", "Set Omarchy as Default Home Launcher"),
        Triple("wifi", ">wifi", "Open Wi-Fi Settings"),
        Triple("bt", ">bt", "Open Bluetooth Settings"),
        Triple("settings", ">settings", "Open Android System Settings"),
    )

    fun search(
        rawQuery: String,
        apps: List<AppInfo>,
        webApps: List<WebAppItem> = emptyList(),
        hiddenPackages: Set<String>,
        themes: List<OmarchyPalette>,
    ): List<WalkerResult> {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            val webResults = webApps.map { WalkerResult.WebAppMatch(it, 105) }
            val appResults = apps
                .filterNot { it.packageName in hiddenPackages }
                .map { WalkerResult.AppMatch(it, 100) }
            return webResults + appResults
        }

        // Prefix: '=' inline calculator
        if (query.startsWith("=")) {
            val expr = query.removePrefix("=").trim()
            val evaluated = evaluateSimpleMath(expr)
            return if (evaluated != null) {
                listOf(WalkerResult.CalcResult(expr, evaluated))
            } else {
                listOf(WalkerResult.CalcResult(expr.ifEmpty { "2 + 2" }, "Type an expression like = 12 * 4"))
            }
        }

        // Prefix: '?' web search
        if (query.startsWith("?")) {
            val term = query.removePrefix("?").trim()
            return listOf(WalkerResult.WebSearchResult(term.ifEmpty { "Type to search the web..." }))
        }

        // Prefix: '>' Omarchy commands
        if (query.startsWith(">")) {
            val cmdQuery = query.removePrefix(">").trim().lowercase()
            val results = mutableListOf<WalkerResult>()

            if (cmdQuery.startsWith("remind")) {
                val text = query.removePrefix(">").trim().removePrefix("remind").trim()
                results += WalkerResult.CommandMatch(
                    id = "remind",
                    title = if (text.isBlank()) ">remind <note>" else ">remind $text",
                    subtitle = "Add a quick reminder to Workspace 1",
                    commandText = "remind:$text",
                )
            }

            if (cmdQuery.isEmpty() || cmdQuery.startsWith("theme")) {
                val themeFilter = cmdQuery.removePrefix("theme").trim()
                themes.filter {
                    themeFilter.isEmpty() ||
                        it.slug.contains(themeFilter) ||
                        it.displayName.lowercase().contains(themeFilter)
                }.forEach { palette ->
                    results += WalkerResult.CommandMatch(
                        id = "theme:${palette.slug}",
                        title = ">theme ${palette.slug}",
                        subtitle = "Switch global palette to ${palette.displayName}",
                        commandText = "theme:${palette.slug}",
                    )
                }
            }

            builtInCommands.filter { (id, title, sub) ->
                cmdQuery.isEmpty() ||
                    id.contains(cmdQuery) ||
                    title.contains(cmdQuery) ||
                    sub.lowercase().contains(cmdQuery)
            }.forEach { (id, title, sub) ->
                results += WalkerResult.CommandMatch(
                    id = id,
                    title = title,
                    subtitle = sub,
                    commandText = id,
                )
            }

            return results
        }

        // Default: Fuzzy app + web app search + fallback web search
        val visibleApps = apps.filterNot { it.packageName in hiddenPackages }
        val appMatches = visibleApps.mapNotNull { app ->
            val score = fuzzyScore(query, app.label)
            if (score > 0) WalkerResult.AppMatch(app, score) else null
        }
        val webAppMatches = webApps.mapNotNull { wa ->
            val score = fuzzyScore(query, wa.name)
            if (score > 0) WalkerResult.WebAppMatch(wa, score + 5) else null
        }
        val combined: List<WalkerResult> = (appMatches + webAppMatches).sortedByDescending {
            when (it) {
                is WalkerResult.AppMatch -> it.score
                is WalkerResult.WebAppMatch -> it.score
                else -> 0
            }
        }

        return if (combined.isNotEmpty()) {
            combined
        } else {
            listOf(WalkerResult.WebSearchResult(query))
        }
    }

    /** Simple subsequence + prefix fuzzy scorer (fast, zero allocations per char). */
    fun fuzzyScore(query: String, target: String): Int {
        val q = query.lowercase()
        val t = target.lowercase()
        if (t == q) return 1000
        if (t.startsWith(q)) return 800 - (t.length - q.length)
        if (t.contains(q)) return 500 - t.indexOf(q)

        var qi = 0
        var score = 0
        var consecutive = 0
        for (ti in t.indices) {
            if (qi < q.length && t[ti] == q[qi]) {
                qi++
                consecutive++
                score += 10 + consecutive * 5
            } else {
                consecutive = 0
            }
        }
        return if (qi == q.length) score else 0
    }

    /** Lightweight recursive-descent arithmetic evaluator supporting +, -, *, /, parentheses. */
    private fun evaluateSimpleMath(input: String): String? {
        if (input.isBlank()) return null
        return runCatching {
            val parser = SimpleMathParser(input.replace(" ", ""))
            val result = parser.parseExpression()
            if (!parser.isAtEnd() || result.isNaN() || result.isInfinite()) return null
            val bd = BigDecimal.valueOf(result).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
            bd.toPlainString()
        }.getOrNull()
    }

    private class SimpleMathParser(private val clean: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos == clean.length

        fun parseExpression(): Double {
            var value = parseTerm()
            while (pos < clean.length) {
                when (clean[pos]) {
                    '+' -> { pos++; value += parseTerm() }
                    '-' -> { pos++; value -= parseTerm() }
                    else -> break
                }
            }
            return value
        }

        private fun parseTerm(): Double {
            var value = parseFactor()
            while (pos < clean.length) {
                when (clean[pos]) {
                    '*', 'x', 'X' -> { pos++; value *= parseFactor() }
                    '/' -> { pos++; value /= parseFactor() }
                    else -> break
                }
            }
            return value
        }

        private fun parseFactor(): Double {
            if (pos < clean.length && clean[pos] == '+') { pos++; return parseFactor() }
            if (pos < clean.length && clean[pos] == '-') { pos++; return -parseFactor() }
            if (pos < clean.length && clean[pos] == '(') {
                pos++
                val v = parseExpression()
                if (pos < clean.length && clean[pos] == ')') pos++
                return v
            }
            val start = pos
            while (pos < clean.length && (clean[pos].isDigit() || clean[pos] == '.')) pos++
            if (start == pos) error("Invalid token")
            return clean.substring(start, pos).toDouble()
        }
    }
}
