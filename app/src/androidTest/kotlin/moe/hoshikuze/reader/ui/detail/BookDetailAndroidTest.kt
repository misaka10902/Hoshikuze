package moe.hoshikuze.reader.ui.detail
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.LocalBarBackdrop
import moe.hoshikuze.reader.ui.components.LocalBarBlurDeferred
import moe.hoshikuze.reader.ui.components.LocalPageSettled
import moe.hoshikuze.reader.ui.components.rememberBarBlurDeferral
import moe.hoshikuze.reader.ui.components.withMainActivity
import moe.hoshikuze.reader.ui.theme.HoshikuzeTheme
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class BookDetailAndroidTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    @Test
    @SdkSuppress(minSdkVersion = 33)
    fun headerDefersOnlyAtTopAndKeepsGlassWhenReturningToScrolledContent() = withMainActivity { activity ->
        class Frame(
            val index: Int = 0,
            val offset: Int = 0,
            val settled: Boolean = false,
            val blurBars: Boolean = true,
        ) {
            val list = LazyListState(index, offset)
            val committed = CountDownLatch(1)
            var sampling = false
            var deferred = false
            var deferAtTop = false
        }
        var frame by mutableStateOf<Frame?>(null)
        instrumentation.runOnMainSync {
            activity.setContent {
                val current = frame ?: return@setContent
                HoshikuzeTheme {
                    CompositionLocalProvider(
                        LocalPageSettled provides current.settled,
                    ) {
                        val defer = rememberBarBlurDeferral(current.list)
                        AppScaffold(blurBars = current.blurBars, deferBarBlur = defer, topBar = {
                            val sampling = LocalBarBackdrop.current != null
                            val deferred = LocalBarBlurDeferred.current
                            SideEffect {
                                if (!current.settled || sampling) {
                                    current.deferAtTop = defer
                                    current.sampling = sampling
                                    current.deferred = deferred
                                    current.committed.countDown()
                                }
                            }
                        }) { }
                    }
                }
            }
        }
        val entering = Frame()
        val frames = listOf(
            entering, Frame(offset = 1), Frame(index = 12),
            Frame(blurBars = false), Frame(settled = true),
        )
        for (step in frames) {
            instrumentation.runOnMainSync { frame = step }
            assertTrue("顶栏未按转场启停取样", step.committed.await(10, TimeUnit.SECONDS))
            assertEquals(step.index == 0 && step.offset == 0, step.deferAtTop)
            assertEquals(step.blurBars && step !== entering, step.sampling)
            assertEquals(step === entering, step.deferred)
        }
    }
    private fun AccessibilityNodeInfo.findVisible(match: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (isVisibleToUser && match(this)) return this
        for (i in 0 until childCount) getChild(i)?.findVisible(match)?.let { return it }
        return null
    }
}
