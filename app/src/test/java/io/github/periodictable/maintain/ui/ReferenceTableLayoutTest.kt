package io.github.periodictable.maintain.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReferenceTableLayoutTest {
    @Test
    fun compactRowsUseHeaderAsTheFirstVisibleColumn() {
        val columns = listOf(
            ReferenceColumn("element", "元素"),
            ReferenceColumn("value", "数值", numeric = true),
            ReferenceColumn("note", "说明"),
        )
        val row = ReferenceRow(
            id = "oxygen",
            header = "O · 氧",
            cells = listOf("3.44", "Pauling 标度"),
        )

        assertEquals(
            listOf("O · 氧", "3.44", "Pauling 标度"),
            referenceDisplayCells(columns, row),
        )
    }

    @Test
    fun completeRowsAreNotDuplicatedOrShifted() {
        val columns = listOf(
            ReferenceColumn("metal", "金属"),
            ReferenceColumn("potential", "E° / V", numeric = true),
        )
        val row = ReferenceRow(
            id = "zinc",
            header = "锌",
            cells = listOf("Zn²⁺ + 2e⁻ ⇌ Zn", "-0.7618"),
        )

        assertEquals(row.cells, referenceDisplayCells(columns, row))
    }

    @Test
    fun emptyColumnListDoesNotInventDisplayData() {
        val row = ReferenceRow("empty", "标题", listOf("值"))

        assertEquals(emptyList<String>(), referenceDisplayCells(emptyList(), row))
    }

    @Test
    fun electronShellRowsKeepLayerCountsSeparateFromAtomicNumber() {
        val columns = listOf(
            ReferenceColumn("element", "元素"),
            ReferenceColumn("shells", "各层电子数", numeric = true),
            ReferenceColumn("orbitals", "轨道组态"),
            ReferenceColumn("block", "区块"),
        )
        val row = ReferenceRow(
            id = "26",
            header = "26 Fe · 铁",
            cells = listOf("26 Fe · 铁", "2 · 8 · 14 · 2", "[Ar] 3d¹⁰ 4s²", "d"),
        )

        val parsed = parseElectronShellReferenceRow(columns, row)

        assertEquals(26, parsed.atomicNumber)
        assertEquals(listOf(2, 8, 14, 2), parsed.shells)
        assertEquals("[Ar] 3d¹⁰ 4s²", parsed.orbitalConfiguration)
        assertEquals("d", parsed.block)
    }

    @Test
    fun emissionSpectrumRowsParseOnlyWavelengthCells() {
        val columns = listOf(
            ReferenceColumn("element", "元素"),
            ReferenceColumn("lines", "主要谱线 nm", numeric = true),
            ReferenceColumn("source", "来源"),
        )
        val row = ReferenceRow(
            id = "1",
            header = "H · 氢",
            cells = listOf("H · 氢", "434.0 / 486.1 / 656.3", "NIST ASD"),
        )

        val parsed = parseSpectrumReferenceRow(columns, row)

        assertEquals(listOf(434.0, 486.1, 656.3), parsed.wavelengthsNm)
    }

    @Test
    fun indicatorRowsUsePhRangeAndColorColumns() {
        val columns = listOf(
            ReferenceColumn("name", "指示剂"),
            ReferenceColumn("range", "pH 区间", numeric = true),
            ReferenceColumn("acid", "酸式色"),
            ReferenceColumn("base", "碱式色"),
        )
        val row = ReferenceRow(
            id = "phenolphthalein",
            header = "酚酞 · Phenolphthalein",
            cells = listOf("8.2–10.0", "无色", "粉红色"),
        )

        val parsed = parseIndicatorReferenceRow(columns, row)

        assertEquals(8.2, parsed.phMin ?: 0.0, 0.0)
        assertEquals(10.0, parsed.phMax ?: 0.0, 0.0)
        assertEquals("无色", parsed.acidColor)
        assertEquals("粉红色", parsed.baseColor)
    }

    @Test
    fun potentialRowsSupportCompactAndRankedColumnLayouts() {
        val compactColumns = listOf(
            ReferenceColumn("reaction", "半反应"),
            ReferenceColumn("potential", "E° / V", numeric = true),
        )
        val compact = parsePotentialReferenceRow(
            compactColumns,
            ReferenceRow("zinc", "Zn²⁺ + 2e⁻ ⇌ Zn", listOf("Zn²⁺ + 2e⁻ ⇌ Zn", "-0.7618")),
        )
        val rankedColumns = listOf(
            ReferenceColumn("rank", "次序", numeric = true),
            ReferenceColumn("half", "还原半反应"),
            ReferenceColumn("potential", "E° / V", numeric = true),
        )
        val ranked = parsePotentialReferenceRow(
            rankedColumns,
            ReferenceRow("zinc", "锌", listOf("1", "Zn²⁺ + 2e⁻ ⇌ Zn", "-0.7618")),
        )

        assertEquals(-0.7618, compact?.potentialV ?: 0.0, 0.0)
        assertEquals("1", ranked?.rank)
        assertEquals(-0.7618, ranked?.potentialV ?: 0.0, 0.0)
    }

    @Test
    fun potentialSeriesRunsFromHighestToLowestStandardPotential() {
        val rows = listOf(
            PotentialRowData("zinc", "", "Zn²⁺ + 2e⁻ ⇌ Zn", -0.7618, ""),
            PotentialRowData("hydrogen", "", "2H⁺ + 2e⁻ ⇌ H₂", 0.0, ""),
            PotentialRowData("aluminium", "", "Al³⁺ + 3e⁻ ⇌ Al", -1.662, ""),
        )

        val sorted = sortPotentialRowsByDescending(rows)

        assertEquals(
            listOf("hydrogen", "zinc", "aluminium"),
            sorted.map { it.id },
        )
    }

    @Test
    fun metalActivityAndStandardElectrodePotentialUseDistinctViews() {
        val activity = ReferenceTable(
            id = "activity-series",
            categoryId = "electrochemistry",
            title = "金属活动性顺序",
            description = "测试",
            columns = emptyList(),
            rows = emptyList(),
        )
        val potential = ReferenceTable(
            id = "electrode-potential",
            categoryId = "electrochemistry",
            title = "标准电极电位",
            description = "测试",
            columns = emptyList(),
            rows = emptyList(),
        )

        assertEquals(ReferenceDisplayMode.METAL_ACTIVITY_SERIES, activity.resolvedDisplayMode())
        assertEquals(ReferenceDisplayMode.POTENTIAL_SERIES, potential.resolvedDisplayMode())
    }

    @Test
    fun metalActivityRowsKeepRankAndElementSemantics() {
        val columns = listOf(
            ReferenceColumn("rank", "次序", numeric = true),
            ReferenceColumn("symbol", "元素"),
            ReferenceColumn("name", "中文名"),
        )
        val row = ReferenceRow(
            id = "activity-zn",
            header = "Zn · 锌",
            cells = listOf("5", "Zn", "锌"),
        )

        val parsed = parseMetalActivityRow(columns, row)

        assertEquals("5", parsed.rank)
        assertEquals("Zn", parsed.symbol)
        assertEquals("锌", parsed.nameZh)
    }

    @Test
    fun metricViewsRequireAnExplicitNumericColumn() {
        val neutronColumns = listOf(
            ReferenceColumn("element", "元素"),
            ReferenceColumn("sigma", "截面 / b", numeric = true),
            ReferenceColumn("note", "说明"),
        )
        val qualitativeColumns = listOf(
            ReferenceColumn("target", "目标"),
            ReferenceColumn("observation", "现象"),
        )

        assertEquals(1, referenceMetricColumnIndex(neutronColumns) ?: -1)
        assertNull(referenceMetricColumnIndex(qualitativeColumns))
    }

    @Test
    fun zeroMetricValuesDoNotRenderAsPositiveBars() {
        assertEquals(0f, referenceMetricBarFraction(0.0, 10.0), 0f)
        assertEquals(0.5f, referenceMetricBarFraction(-5.0, 10.0), 0f)
        assertEquals(1f, referenceMetricBarFraction(12.0, 10.0), 0f)
    }

    @Test
    fun invalidIndicatorRangeDoesNotBecomeAPlausibleFallback() {
        assertNull(validIndicatorPhBounds(9.0, 8.0))
        assertNull(validIndicatorPhBounds(null, 8.0))
        assertNull(validIndicatorPhBounds(0.0, 14.1))
    }

    @Test
    fun numericReferenceRowsCanBeSortedFromInteractiveHeader() {
        val columns = listOf(
            ReferenceColumn("element", "元素"),
            ReferenceColumn("value", "数值", numeric = true),
        )
        val rows = listOf(
            ReferenceRow("oxygen", "O", listOf("O", "3.44")),
            ReferenceRow("hydrogen", "H", listOf("H", "2.20")),
            ReferenceRow("fluorine", "F", listOf("F", "3.98")),
        )

        val sorted = sortReferenceRows(columns, rows, columnIndex = 1, ascending = true)

        assertEquals(listOf("H", "O", "F"), sorted.map { it.header })
    }
}
