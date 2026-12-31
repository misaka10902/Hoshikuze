package moe.hoshikuze.reader.data.prefs
import android.content.pm.ActivityInfo
internal enum class ReaderOrientation(val requestedOrientation: Int, val label: String) {
    SYSTEM(ActivityInfo.SCREEN_ORIENTATION_USER, "跟随系统"),
    SENSOR(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR, "跟随传感器"),
    LANDSCAPE(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, "横屏"),
    PORTRAIT(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, "竖屏"),
}
