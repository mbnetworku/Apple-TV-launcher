package com.mb.airplay

/**
 * Turns the text of a GitHub release (written in Markdown) into a short, plain "What's new" list for the update pop-up:
 * the headings and the "Files:" line are dropped, each "- point" becomes "• point", bold marks, code marks and links are removed,
 * long points are cut at a word, and only the first few are shown.
 */
object ReleaseNotes {
    fun whatsNew(body: String, maxPoints: Int = 6): String {
        val points = ArrayList<String>()
        for (raw in body.replace("\r", "").split("\n")) {
            val line = raw.trim()
            val isBullet = line.startsWith("- ") || line.startsWith("* ")
            if (!isBullet) continue
            points.add(shorten(clean(line.substring(2)), 105))
        }
        // No bullet list: use the first ordinary paragraph instead.
        if (points.isEmpty()) {
            val para = body.replace("\r", "").split("\n\n").map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("Files") }
            if (para != null) return shorten(clean(para.replace("\n", " ")), 260)
            return ""
        }
        val shown = points.take(maxPoints).joinToString("\n") { "\u2022 $it" }
        return if (points.size > maxPoints) shown + "\n\u2026 and more" else shown
    }

    /** The change list as separate points (for the pop-up's What's new card); empty when the release text has no bullets. */
    fun points(body: String, maxPoints: Int = 6): List<String> {
        val all = body.replace("\r", "").split("\n").map { it.trim() }.filter { it.startsWith("- ") || it.startsWith("* ") }.map { shorten(clean(it.substring(2)), 130) }
        return if (all.size > maxPoints) all.take(maxPoints - 1) + "And more, see the release page." else all
    }

    // Removes Markdown marks: **bold**, `code`, [text](link), and a leading "Name:" bold label keeps its words.
    private fun clean(s: String): String = s
        .replace(Regex("\\[([^\\]]*)]\\([^)]*\\)"), "$1")
        .replace("**", "").replace("__", "").replace("`", "")
        .replace(Regex("\\s+"), " ").trim()

    // Cut at the end of a word and add "..." (never in the middle of a word).
    private fun shorten(s: String, max: Int): String =
        if (s.length <= max) s else s.take(max).substringBeforeLast(' ').trimEnd(',', ';', ':', '-') + "\u2026"
}
