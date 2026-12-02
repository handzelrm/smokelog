package com.smokelog.data

/** Side-by-side numbers for cooks of the same meat and cut. Pure logic, no Android. */
object CookCompare {
    /** Most cooks shown side by side (and colors in the chart). */
    const val MAX = 5

    private fun norm(s: String) = s.trim().lowercase()

    /**
     * Cooks of the same meat as [cook], newest first, including [cook]. Same cut too, unless
     * [allCuts] or [cook] has no cut.
     */
    fun matches(all: List<Cook>, cook: Cook, allCuts: Boolean = false): List<Cook> {
        if (cook.meat.isBlank()) return listOf(cook)
        return all.filter { c ->
            norm(c.meat) == norm(cook.meat) && (allCuts || cook.cut.isBlank() || norm(c.cut) == norm(cook.cut))
        }.sortedByDescending { it.startTime ?: it.createdAt }
    }

    /** The cooks picked at first: this one plus the most recent others, up to [MAX]. */
    fun defaultSelection(matches: List<Cook>, cook: Cook): Set<Long> =
        (listOf(cook.id) + matches.filter { it.id != cook.id }.map { it.id }).take(MAX).toSet()

    /**
     * The longest time, in minutes, the meat probe stayed within an 8°F band while between
     * 140 and 185°F: the stall. 0 when there was no stretch of 30 minutes or more; null without
     * probe readings in that range.
     */
    fun stallMinutes(readings: List<TempReading>): Long? {
        val pts = readings.sortedBy { it.time }.mapNotNull { r -> r.mainProbeF?.let { r.time to it } }
            .filter { it.second in 140.0..185.0 }
        if (pts.size < 2) return null
        var best = 0L
        for (i in pts.indices) {
            var lo = pts[i].second; var hi = lo
            var j = i
            while (j + 1 < pts.size) {
                val v = pts[j + 1].second
                if (maxOf(hi, v) - minOf(lo, v) > 8.0) break
                // A gap of over an hour isn't a continuous stall.
                if (pts[j + 1].first - pts[j].first > 3_600_000L) break
                lo = minOf(lo, v); hi = maxOf(hi, v); j++
            }
            best = maxOf(best, (pts[j].first - pts[i].first) / 60_000)
        }
        return if (best >= 30) best else 0
    }

    data class Row(val label: String, val values: List<String>)

    /** The comparison table: one row per measure, one value per cook (blank = not recorded). */
    fun table(cooks: List<Cook>, readings: Map<Long, List<TempReading>>): List<Row> {
        fun row(label: String, f: (Cook) -> String?) = Row(label, cooks.map { f(it).orEmpty() })
        val rows = listOf(
            row("Date") { Fmt.date(it.startTime ?: it.createdAt) },
            row("Cut") { it.cut.ifBlank { null } },
            row("Weight") { c -> c.weightLb?.let { "${Fmt.num(it)} lb" } },
            row("Pit") { c -> c.smokerTempF?.let { "$it°F" } },
            row("Smoker") { it.smoker.ifBlank { null } },
            row("Pellets / wood") { it.fuel.ifBlank { null } },
            row("Seasoning") { it.seasoning.ifBlank { null } },
            row("Total cook") { c -> c.cookMinutes?.let { Fmt.duration(it) } },
            row("Hours per lb") { c -> c.cookMinutes?.let { m -> c.weightLb?.takeIf { it > 0 }?.let { "%.2f".format(m / 60.0 / it) } } },
            row("Stall") { c -> stallMinutes(readings[c.id].orEmpty())?.let { if (it == 0L) "None" else Fmt.duration(it) } },
            row("Wrap") { c ->
                when {
                    c.wrapMethod == WrapMethod.NONE -> "Not wrapped"
                    c.wrapTime == null && c.wrapMethod == null -> null
                    else -> listOfNotNull(c.wrapMethod?.label, c.wrapInternalF?.let { "at $it°F" }, c.wrapElapsedMinutes?.let { "${Fmt.duration(it)} in" })
                        .joinToString(", ")
                }
            },
            row("Pulled at") { c -> c.offInternalF?.let { "$it°F" } },
            row("Rest") { c -> listOfNotNull(c.effectiveRestMinutes?.let { Fmt.duration(it.toLong()) }, c.restLocation?.label).joinToString(", ").ifBlank { null } },
            row("Rating") { c -> c.rating?.let { "★".repeat(it) + "☆".repeat(5 - it) } },
            row("Result") { it.resultNotes.ifBlank { null } },
            row("Next time") { it.nextCookNotes.ifBlank { null } },
        )
        // Hide measures no cook has.
        return rows.filter { r -> r.label == "Date" || r.values.any { it.isNotBlank() } }
    }

    /** Longest span the overlay chart shows, in hours; later readings are left off. */
    const val CHART_HOURS = 36.0

    /** A chart line breaks where readings are more than this many hours apart. */
    const val GAP_HOURS = 1.0

    /** Main-probe curve as (hours since the meat went on, °F), for the overlay chart. */
    fun curve(cook: Cook, readings: List<TempReading>): List<Pair<Double, Double>> {
        val sorted = readings.sortedBy { it.time }
        val t0 = cook.startTime ?: sorted.firstOrNull()?.time ?: return emptyList()
        return sorted.mapNotNull { r -> r.mainProbeF?.let { (r.time - t0) / 3_600_000.0 to it } }
            .filter { it.first in 0.0..CHART_HOURS }
    }
}
