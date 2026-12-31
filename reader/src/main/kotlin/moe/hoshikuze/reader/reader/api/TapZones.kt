package moe.hoshikuze.reader.reader.api
enum class TapAction(val label: String) {
    PREV("上一页"),
    NEXT("下一页"),
    MENU("菜单"),
    NONE("无动作"),
}
class TapZones private constructor(val cells: List<TapAction>) {
    fun at(col: Int, row: Int): TapAction = cells[row * 3 + col]
    fun with(index: Int, action: TapAction): TapZones =
        of(cells.toMutableList().also { it[index] = action })
    fun actionAt(x: Float, y: Float, width: Float, height: Float): TapAction {
        val col = (x / (width.coerceAtLeast(1f) / 3f)).toInt().coerceIn(0, 2)
        val row = (y / (height.coerceAtLeast(1f) / 3f)).toInt().coerceIn(0, 2)
        return at(col, row)
    }
    fun encode(): String = cells.joinToString(",") { it.name }
    override fun equals(other: Any?): Boolean = other is TapZones && other.cells == cells
    override fun hashCode(): Int = cells.hashCode()
    override fun toString(): String = "TapZones(${encode()})"
    enum class Preset(val label: String, val zones: TapZones) {
        LEFT_RIGHT(
            "左右分区",
            of(
                TapAction.PREV, TapAction.MENU, TapAction.NEXT,
                TapAction.PREV, TapAction.MENU, TapAction.NEXT,
                TapAction.PREV, TapAction.MENU, TapAction.NEXT,
            ),
        ),
        ALL_NEXT(
            "全屏下一页",
            of(
                TapAction.NEXT, TapAction.NEXT, TapAction.NEXT,
                TapAction.NEXT, TapAction.MENU, TapAction.NEXT,
                TapAction.NEXT, TapAction.NEXT, TapAction.NEXT,
            ),
        ),
        TOP_BOTTOM(
            "上下分区",
            of(
                TapAction.PREV, TapAction.PREV, TapAction.PREV,
                TapAction.PREV, TapAction.MENU, TapAction.NEXT,
                TapAction.NEXT, TapAction.NEXT, TapAction.NEXT,
            ),
        ),
    }
    companion object {
        const val CENTER = 4
        val DEFAULT: TapZones get() = Preset.LEFT_RIGHT.zones
        fun of(vararg cells: TapAction): TapZones = of(cells.toList())
        fun of(cells: List<TapAction>): TapZones {
            require(cells.size == 9) { "九宫格要9格，实际${cells.size}" }
            return TapZones(cells.toMutableList().also { it[CENTER] = TapAction.MENU })
        }
        fun decode(raw: String?): TapZones = decodeOrNull(raw) ?: DEFAULT
        fun decodeOrNull(raw: String?): TapZones? {
            val parts = raw?.split(",") ?: return null
            if (parts.size != 9) return null
            val cells = parts.map { name -> TapAction.entries.firstOrNull { it.name == name } ?: return null }
            return of(cells)
        }
    }
}
