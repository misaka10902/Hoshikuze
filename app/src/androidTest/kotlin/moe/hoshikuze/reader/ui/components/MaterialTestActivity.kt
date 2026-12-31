package moe.hoshikuze.reader.ui.components
import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import moe.hoshikuze.reader.MainActivity
internal fun withMainActivity(block: (MainActivity) -> Unit) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    val launcher = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)?.component)
    val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
    val activity = try {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        val command = "am start -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_LAUNCHER} " +
            "-f $flags -n ${launcher.flattenToShortString()}"
        instrumentation.uiAutomation.executeShellCommand(command).use {
            checkNotNull(monitor.waitForActivityWithTimeout(10_000) as? MainActivity) {
                "未能通过 ${launcher.flattenToShortString()} 启动 MainActivity"
            }
        }
    } finally {
        instrumentation.removeMonitor(monitor)
    }
    try {
        block(activity)
    } finally {
        instrumentation.runOnMainSync { activity.finish() }
        instrumentation.waitForIdleSync()
    }
}
