package moe.hoshikuze.reader.ui.home
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
class HomeDockGeometryTest {
    @Test
    fun `三个tab的单tab宽度为74dp`() {
        assertEquals(74.dp, HomeDockGeometry.tabWidth(3))
    }
    @Test
    fun `单tab宽度按胶囊上限公式计算`() {
        assertEquals(66.dp, HomeDockGeometry.tabWidth(1))
        assertEquals(72.dp, HomeDockGeometry.tabWidth(2))
        assertEquals(74.dp, HomeDockGeometry.tabWidth(3))
        assertEquals(75.dp, HomeDockGeometry.tabWidth(4))
        assertEquals(61.6f, HomeDockGeometry.tabWidth(5).value, 0.001f)
    }
    @Test
    fun `胶囊与整组宽度包含Miuix内边距和搜索按钮`() {
        assertEquals(238.dp, HomeDockGeometry.barWidth(3))
        assertEquals(302.dp, HomeDockGeometry.groupWidth(3, 52.dp))
    }
}
