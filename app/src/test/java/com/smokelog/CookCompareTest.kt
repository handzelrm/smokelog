package com.smokelog

import com.smokelog.data.Cook
import com.smokelog.data.CookCompare
import com.smokelog.data.TempReading
import com.smokelog.data.WrapMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CookCompareTest {
    private val h = 3_600_000L
    private fun cook(id: Long, meat: String, cut: String = "", start: Long = id * 86_400_000L) =
        Cook(id = id, meat = meat, cut = cut, startTime = start, createdAt = start)

    @Test fun matchesSameMeatAndCutNewestFirst() {
        val all = listOf(
            cook(1, "Brisket", "Whole packer"), cook(2, "brisket ", "whole packer"), cook(3, "Brisket", "Flat"),
            cook(4, "Pork butt / shoulder"), cook(5, "Brisket", "Whole packer"),
        )
        val base = all[0]
        assertEquals(listOf(5L, 2L, 1L), CookCompare.matches(all, base).map { it.id })
        assertEquals(listOf(5L, 3L, 2L, 1L), CookCompare.matches(all, base, allCuts = true).map { it.id })
        // No cut chosen: every cut of that meat.
        assertEquals(4, CookCompare.matches(all, cook(9, "Brisket")).size)
        // No meat chosen: nothing to compare with.
        assertEquals(listOf(9L), CookCompare.matches(all, cook(9, "")).map { it.id })
    }

    @Test fun defaultSelectionKeepsThisCookAndTheNewestOthers() {
        val all = (1L..8L).map { cook(it, "Brisket") }
        val matches = CookCompare.matches(all, all[0])
        val sel = CookCompare.defaultSelection(matches, all[0])
        assertEquals(CookCompare.MAX, sel.size)
        assertTrue(1L in sel && 8L in sel && 7L in sel)
    }

    private fun readings(vararg pts: Pair<Double, Double>) =
        pts.map { (hours, f) -> TempReading(cookId = 1, time = (hours * h).toLong(), probeF = f) }

    @Test fun stallIsTheLongestFlatStretch() {
        // Climbs to 158, sits 158–164 for 3 hours, then climbs on.
        val r = readings(0.0 to 40.0, 2.0 to 120.0, 3.0 to 150.0, 4.0 to 158.0, 5.0 to 160.0, 6.0 to 162.0, 7.0 to 164.0, 8.0 to 180.0, 9.0 to 200.0)
        assertEquals(180L, CookCompare.stallMinutes(r))
        // Steady climb through the range: no stall.
        assertEquals(0L, CookCompare.stallMinutes(readings(0.0 to 140.0, 0.25 to 150.0, 0.5 to 160.0, 0.75 to 170.0, 1.0 to 180.0)))
        assertNull(CookCompare.stallMinutes(readings(0.0 to 40.0, 1.0 to 100.0)))
    }

    @Test fun tableHidesMeasuresNoCookHas() {
        val a = cook(1, "Brisket").copy(weightLb = 14.0, offTime = 12 * h + 86_400_000L, wrapMethod = WrapMethod.NONE, rating = 4)
        val b = cook(2, "Brisket").copy(weightLb = 12.0)
        val rows = CookCompare.table(listOf(a, b), emptyMap()).associate { it.label to it.values }
        assertEquals(listOf("14 lb", "12 lb"), rows["Weight"])
        assertEquals(listOf("Not wrapped", ""), rows["Wrap"])
        assertEquals(listOf("★★★★☆", ""), rows["Rating"])
        assertEquals("0.86", rows["Hours per lb"]!![0])
        assertTrue("Smoker" !in rows && "Stall" !in rows)
    }
}
