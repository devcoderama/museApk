package id.devcoderama.museapk

import java.util.Locale
import java.util.regex.Pattern

/**
 * Mengurai teks halaman pemakaian akun (plan, % mingguan, tanggal reset,
 * token ekstra, masa berlaku) menjadi [Result].
 */
object UsageParser {
    private const val EXTRA_ANCHOR = "Additional tokens"
    private const val NEVER_EXPIRES = "Never expires"
    private const val RESET_ANCHOR = "Weekly limit resets on"

    private val USAGE_HEADING: Pattern = Pattern.compile("(?m)^[ \\t]*Usage[ \\t]*$")
    private val PLAN_LINE: Pattern =
        Pattern.compile("(?m)^[ \\t]*([A-Z][A-Za-z]*(?: [A-Z][A-Za-z]*){0,2}) plan(?![A-Za-z])")
    private val PLAN_ANY: Pattern =
        Pattern.compile("([A-Z][A-Za-z]*(?: [A-Z][A-Za-z]*){0,2}) plan(?![A-Za-z])")
    private val PERCENT_USED: Pattern = Pattern.compile("(\\d{1,3})\\s*%\\s*used")
    private val TOKENS_LEFT: Pattern = Pattern.compile("\\(\\s*([^)]+?)\\s+tokens left\\s*\\)")

    class Result {
        var expiry: String? = null
        var extra: String? = null
        var plan: String? = null
        var reset: String? = null
        var weekly: String? = null

        fun any(): Boolean =
            plan != null || weekly != null || reset != null || extra != null || expiry != null

        fun core(): Boolean = plan != null || weekly != null
    }

    /** Cek cepat apakah teks mengandung sinyal halaman pemakaian. */
    fun hasUsageSignal(text: String?): Boolean {
        if (text == null) return false
        val lower = text.lowercase(Locale.US)
        if (!lower.contains("usage")) return false
        return lower.contains(" plan") ||
            lower.contains("weekly limit resets on") ||
            lower.contains("additional tokens") ||
            lower.contains("% used")
    }

    fun parse(text: String?): Result {
        val result = Result()
        if (text.isNullOrEmpty()) return result

        // Mulai dari heading "Usage" bila ada, kalau tidak dari kata "Usage"
        // pertama, kalau tidak ada sama sekali dari awal teks.
        val heading = USAGE_HEADING.matcher(text)
        val start = when {
            heading.find() -> heading.start()
            else -> text.indexOf("Usage").takeIf { it >= 0 } ?: 0
        }
        val body = text.substring(start)

        val extraAt = body.indexOf(EXTRA_ANCHOR)
        val planEnd = parsePlan(body, extraAt, result)
        parseWeekly(body, planEnd, extraAt, result)
        parseReset(body, result)
        parseExtra(body, extraAt, result)
        return result
    }

    /** Mengembalikan posisi akhir match plan, atau 0 bila tidak ketemu. */
    private fun parsePlan(text: String, extraAt: Int, result: Result): Int {
        val limit = if (extraAt < 0) text.length else extraAt
        val lineMatcher = PLAN_LINE.matcher(text)
        if (lineMatcher.find() && lineMatcher.start() < limit) {
            result.plan = lineMatcher.group(1)?.trim()
            return lineMatcher.end()
        }
        val anyMatcher = PLAN_ANY.matcher(text)
        if (anyMatcher.find() && anyMatcher.start() < limit) {
            result.plan = anyMatcher.group(1)?.trim()
            return anyMatcher.end()
        }
        return 0
    }

    private fun parseWeekly(text: String, planEnd: Int, extraAt: Int, result: Result) {
        val end = if (extraAt < 0) text.length else extraAt
        val start = if (planEnd > end) 0 else planEnd
        val matcher = PERCENT_USED.matcher(text.substring(start, end))
        if (matcher.find()) {
            result.weekly = matcher.group(1) + "%"
        }
    }

    private fun parseReset(text: String, result: Result) {
        val anchorAt = text.indexOf(RESET_ANCHOR)
        if (anchorAt < 0) return
        val valueStart = anchorAt + RESET_ANCHOR.length
        val lineEnd = text.indexOf('\n', valueStart).takeIf { it >= 0 } ?: text.length
        val value = text.substring(valueStart, lineEnd).trim()
        if (value.isNotEmpty()) result.reset = value
    }

    private fun parseExtra(text: String, extraAt: Int, result: Result) {
        if (extraAt < 0) return
        val window = text.substring(extraAt, minOf(text.length, extraAt + 300))
        val matcher = TOKENS_LEFT.matcher(window)
        if (matcher.find()) {
            val value = matcher.group(1)?.trim().orEmpty()
            if (value.isNotEmpty()) result.extra = value
        }
        if (window.contains(NEVER_EXPIRES)) result.expiry = NEVER_EXPIRES
    }
}
