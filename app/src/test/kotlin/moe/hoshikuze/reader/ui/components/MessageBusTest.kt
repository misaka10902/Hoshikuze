package moe.hoshikuze.reader.ui.components
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
@OptIn(ExperimentalCoroutinesApi::class)
class MessageBusTest {
    @Test
    fun `identical consecutive messages are all delivered`() = runTest {
        val bus = MessageBus()
        val received = mutableListOf<String>()
        val job = launch { bus.messages.collect { received += it } }
        runCurrent()
        bus.emit("新增 1 个来源")
        bus.emit("新增 1 个来源")
        bus.emit("新增 1 个来源")
        runCurrent()
        job.cancel()
        assertEquals(3, received.size)
        assertEquals(listOf("新增 1 个来源", "新增 1 个来源", "新增 1 个来源"), received)
    }
}
