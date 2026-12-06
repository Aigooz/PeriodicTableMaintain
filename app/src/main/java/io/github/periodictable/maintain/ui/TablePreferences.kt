package io.github.periodictable.maintain.ui

enum class PeriodicTableForm(
    val storageValue: String,
    val displayName: String,
    val controlLabel: String,
    val description: String,
    val previewLabel: String,
) {
    IUPAC("iupac", "IUPAC 18 族表", "IUPAC", "现代标准周期表，默认视图", "18 族"),
    SHORT("short", "短式表", "短式", "经典压缩分组短表", "10 列"),
    GROUPED("grouped", "分组长式表", "分组", "按 s/p/d/f 区块分栏", "区块"),
    LIST("list", "元素列表", "列表", "按原子序数或科研属性顺序浏览", "列表"),
    ;

    companion object {
        fun fromStorage(value: String?): PeriodicTableForm =
            entries.firstOrNull { it.storageValue == value } ?: IUPAC
    }
}

enum class ElementCellMetric(
    val storageValue: String,
    val displayName: String,
    val shortName: String,
) {
    ATOMIC_MASS("atomic_mass", "相对原子质量", "原子量"),
    ELECTRON_SHELLS("electron_shells", "电子层排布", "电子层"),
    ELECTRONEGATIVITY("electronegativity", "电负性", "电负性"),
    DENSITY("density", "密度", "密度"),
    MELTING_POINT("melting_point", "熔点", "熔点"),
    BOILING_POINT("boiling_point", "沸点", "沸点"),
    ATOMIC_RADIUS("atomic_radius", "原子半径", "原子半径"),
    COVALENT_RADIUS("covalent_radius", "共价半径", "共价半径"),
    FIRST_IONIZATION("first_ionization", "第一电离能", "电离能"),
    NONE("none", "中文名称", "中文名"),
    ;

    companion object {
        fun fromStorage(value: String?): ElementCellMetric =
            entries.firstOrNull { it.storageValue == value } ?: NONE
    }
}

/**
 * Complete state payload for the advanced table. It is deliberately platform
 * neutral so the host can persist it through SavedStateHandle, DataStore, or
 * another existing storage mechanism.
 */
data class PeriodicTablePreferences(
    val form: PeriodicTableForm = PeriodicTableForm.IUPAC,
    val cellMetric: ElementCellMetric = ElementCellMetric.NONE,
    val lanthanidesExpanded: Boolean = true,
    val actinidesExpanded: Boolean = true,
    val sortField: io.github.periodictable.maintain.data.ElementSortField? = null,
    val sortAscending: Boolean = true,
    val zoom: Float = DEFAULT_ZOOM,
) {
    fun normalized(): PeriodicTablePreferences = copy(
        zoom = normalizedPeriodicTableZoom(zoom),
    )

    fun toStorageString(): String = buildString {
        append("v=").append(PERSISTENCE_VERSION)
        append(";form=").append(form.storageValue)
        append(";metric=").append(cellMetric.storageValue)
        append(";lanthanides=").append(if (lanthanidesExpanded) 1 else 0)
        append(";actinides=").append(if (actinidesExpanded) 1 else 0)
        append(";sort=").append(sortField?.name.orEmpty())
        append(";sortAscending=").append(if (sortAscending) 1 else 0)
        append(";zoom=").append(normalizedPeriodicTableZoom(zoom))
    }

    companion object {
        const val PERSISTENCE_VERSION = 1
        const val MIN_ZOOM = 0.6f
        const val MAX_ZOOM = 5f
        const val DEFAULT_ZOOM = 1.15f

        fun fromStorageString(raw: String?): PeriodicTablePreferences {
            if (raw.isNullOrBlank()) return PeriodicTablePreferences()
            val values = raw
                .split(';')
                .mapNotNull { part ->
                    val separator = part.indexOf('=')
                    if (separator <= 0) {
                        null
                    } else {
                        part.substring(0, separator).trim() to
                            part.substring(separator + 1).trim()
                    }
                }
                .toMap()

            fun boolean(key: String, fallback: Boolean): Boolean =
                when (values[key]?.lowercase()) {
                    "1", "true", "yes" -> true
                    "0", "false", "no" -> false
                    else -> fallback
                }

            return PeriodicTablePreferences(
                form = PeriodicTableForm.fromStorage(values["form"]),
                cellMetric = ElementCellMetric.fromStorage(values["metric"]),
                lanthanidesExpanded = boolean("lanthanides", true),
                actinidesExpanded = boolean("actinides", true),
                sortField = values["sort"]
                    ?.let { value ->
                        io.github.periodictable.maintain.data.ElementSortField.entries
                            .firstOrNull { it.name == value }
                    },
                sortAscending = boolean("sortAscending", true),
                zoom = normalizedPeriodicTableZoom(values["zoom"]?.toFloatOrNull()),
            ).normalized()
        }
    }
}

internal fun normalizedPeriodicTableZoom(value: Float?): Float =
    value
        ?.takeIf(Float::isFinite)
        ?.coerceIn(
            PeriodicTablePreferences.MIN_ZOOM,
            PeriodicTablePreferences.MAX_ZOOM,
        )
        ?: PeriodicTablePreferences.DEFAULT_ZOOM
