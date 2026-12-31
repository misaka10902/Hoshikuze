package moe.hoshikuze.reader.ui.components
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ContactsFill
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Activity
import top.yukonga.miuix.kmp.icon.symbol.AddBookmark
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Battery10
import top.yukonga.miuix.kmp.icon.symbol.Battery10Charging
import top.yukonga.miuix.kmp.icon.symbol.Battery20
import top.yukonga.miuix.kmp.icon.symbol.Battery20Charging
import top.yukonga.miuix.kmp.icon.symbol.Battery30
import top.yukonga.miuix.kmp.icon.symbol.Battery30Charging
import top.yukonga.miuix.kmp.icon.symbol.Battery40
import top.yukonga.miuix.kmp.icon.symbol.Battery40Charging
import top.yukonga.miuix.kmp.icon.symbol.Battery50
import top.yukonga.miuix.kmp.icon.symbol.Battery50Charging
import top.yukonga.miuix.kmp.icon.symbol.Battery60
import top.yukonga.miuix.kmp.icon.symbol.Battery60Charging
import top.yukonga.miuix.kmp.icon.symbol.Battery70
import top.yukonga.miuix.kmp.icon.symbol.Battery70Charging
import top.yukonga.miuix.kmp.icon.symbol.Battery80
import top.yukonga.miuix.kmp.icon.symbol.Battery80Charging
import top.yukonga.miuix.kmp.icon.symbol.Battery90
import top.yukonga.miuix.kmp.icon.symbol.Battery90Charging
import top.yukonga.miuix.kmp.icon.symbol.Battery100
import top.yukonga.miuix.kmp.icon.symbol.Battery100Charging
import top.yukonga.miuix.kmp.icon.symbol.Background
import top.yukonga.miuix.kmp.icon.symbol.Blocklist
import top.yukonga.miuix.kmp.icon.symbol.BrowsingHistory
import top.yukonga.miuix.kmp.icon.symbol.Clipboard
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircleFill
import top.yukonga.miuix.kmp.icon.symbol.FileDownloads
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.Stitching
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.Bookmark
import top.yukonga.miuix.kmp.icon.symbol.BookmarkFill
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Clear
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.SunFill
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Merge
import top.yukonga.miuix.kmp.icon.symbol.MessagesFill
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.NewArrivals
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.NotesFill
import top.yukonga.miuix.kmp.icon.symbol.PageDown
import top.yukonga.miuix.kmp.icon.symbol.PageUp
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Clock
import top.yukonga.miuix.kmp.icon.symbol.RecentTasks
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Replace
import top.yukonga.miuix.kmp.icon.symbol.Report
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchDevice
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Sort
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.icon.symbol.FindText
import top.yukonga.miuix.kmp.icon.symbol.Timer
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Unlock
import top.yukonga.miuix.kmp.icon.symbol.Update
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.icon.symbol.VolumeUp
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
internal object AppIcons {
    val ContactsFill by lazy { MiuixIcons.Symbol.ContactsFill.toImageVector() }
    val Add by lazy { MiuixIcons.Symbol.Add.toImageVector() }
    val Activity by lazy { MiuixIcons.Symbol.Activity.toImageVector() }
    val BrowsingHistory by lazy { MiuixIcons.Symbol.BrowsingHistory.toImageVector() }
    val Clipboard by lazy { MiuixIcons.Symbol.Clipboard.toImageVector() }
    val ContactsCircleFill by lazy { MiuixIcons.Symbol.ContactsCircleFill.toImageVector() }
    val FolderFill by lazy { MiuixIcons.Symbol.FolderFill.toImageVector() }
    val Profile by lazy { MiuixIcons.Symbol.Profile.toImageVector() }
    val Stitching by lazy { MiuixIcons.Symbol.Stitching.toImageVector() }
    val AddBookmark by lazy { MiuixIcons.Symbol.AddBookmark.toImageVector() }
    val Book by lazy { MiuixIcons.Symbol.Book.toImageVector() }
    val FileDownloads by lazy { MiuixIcons.Symbol.FileDownloads.toImageVector() }
    val Bookmark by lazy { MiuixIcons.Symbol.Bookmark.toImageVector() }
    val FindText by lazy { MiuixIcons.Symbol.FindText.toImageVector() }
    val BookmarkFill by lazy { MiuixIcons.Symbol.BookmarkFill.toImageVector() }
    val ArrowRight by lazy { MiuixIcons.Symbol.Next.toImageVector(weight = SymbolWeights.Light, defaultSize = 16.dp) }
    val Back by lazy { MiuixIcons.Symbol.Back.toImageVector() }
    val ChevronBackward by lazy {
        MiuixIcons.Symbol.ChevronBackward.toImageVector(weight = SymbolWeights.Normal)
    }
    val ChevronForward by lazy {
        MiuixIcons.Symbol.ChevronForward.toImageVector(weight = SymbolWeights.Normal)
    }
    val Background by lazy { MiuixIcons.Symbol.Background.toImageVector() }
    val Blocklist by lazy { MiuixIcons.Symbol.Blocklist.toImageVector() }
    val Brightness by lazy { MiuixIcons.Symbol.SunFill.toImageVector() }
    val Clear by lazy { MiuixIcons.Symbol.Clear.toImageVector() }
    val Close by lazy { MiuixIcons.Symbol.Close.toImageVector() }
    val Clock: ImageVector get() = Recent
    val CloudFill by lazy { MiuixIcons.Symbol.CloudFill.toImageVector() }
    val Copy by lazy { MiuixIcons.Symbol.Copy.toImageVector() }
    val Delete by lazy { MiuixIcons.Symbol.Delete.toImageVector() }
    val Download by lazy { MiuixIcons.Symbol.Download.toImageVector() }
    val Edit by lazy { MiuixIcons.Symbol.Edit.toImageVector() }
    val ExpandLess by lazy { MiuixIcons.Symbol.ExpandLess.toImageVector() }
    val ExpandMore by lazy { MiuixIcons.Symbol.ExpandMore.toImageVector() }
    val File by lazy { MiuixIcons.Symbol.File.toImageVector() }
    val Folder by lazy { MiuixIcons.Symbol.Folder.toImageVector() }
    val Forward by lazy { MiuixIcons.Symbol.Forward.toImageVector() }
    val Hide by lazy { MiuixIcons.Symbol.Hide.toImageVector() }
    val Import by lazy { MiuixIcons.Symbol.Import.toImageVector() }
    val Info by lazy { MiuixIcons.Symbol.Info.toImageVector() }
    val GridView by lazy { MiuixIcons.Symbol.GridView.toImageVector() }
    val ListView by lazy { MiuixIcons.Symbol.ListView.toImageVector() }
    val Merge by lazy { MiuixIcons.Symbol.Merge.toImageVector() }
    val MessagesFill by lazy { MiuixIcons.Symbol.MessagesFill.toImageVector() }
    val More by lazy { MiuixIcons.Symbol.More.toImageVector() }
    val NewArrivals by lazy { MiuixIcons.Symbol.NewArrivals.toImageVector() }
    val Notes by lazy { MiuixIcons.Symbol.Notes.toImageVector() }
    val NotesFill by lazy { MiuixIcons.Symbol.NotesFill.toImageVector() }
    val PageDown by lazy { MiuixIcons.Symbol.PageDown.toImageVector(weight = SymbolWeights.Normal) }
    val PageUp by lazy { MiuixIcons.Symbol.PageUp.toImageVector(weight = SymbolWeights.Normal) }
    val Ok by lazy { MiuixIcons.Symbol.Ok.toImageVector() }
    val Pause by lazy { MiuixIcons.Symbol.Pause.toImageVector() }
    val Play by lazy { MiuixIcons.Symbol.Play.toImageVector() }
    val Recent by lazy { MiuixIcons.Symbol.Clock.toImageVector() }
    val RecentTasks by lazy { MiuixIcons.Symbol.RecentTasks.toImageVector() }
    val Refresh by lazy { MiuixIcons.Symbol.Refresh.toImageVector() }
    val Replace by lazy { MiuixIcons.Symbol.Replace.toImageVector() }
    val Report by lazy { MiuixIcons.Symbol.Report.toImageVector() }
    val Search by lazy { MiuixIcons.Symbol.Search.toImageVector() }
    val SearchDevice by lazy { MiuixIcons.Symbol.SearchDevice.toImageVector() }
    val SelectAll by lazy { MiuixIcons.Symbol.SelectAll.toImageVector() }
    val Settings by lazy { MiuixIcons.Symbol.Settings.toImageVector() }
    val Share by lazy { MiuixIcons.Symbol.Share.toImageVector() }
    val Show by lazy { MiuixIcons.Symbol.Show.toImageVector() }
    val Sort by lazy { MiuixIcons.Symbol.Sort.toImageVector() }
    val Tasks by lazy { MiuixIcons.Symbol.Tasks.toImageVector() }
    val Timer by lazy { MiuixIcons.Symbol.Timer.toImageVector() }
    val Translate by lazy { MiuixIcons.Symbol.Translate.toImageVector() }
    val Tune by lazy { MiuixIcons.Symbol.Tune.toImageVector() }
    val Unlock by lazy { MiuixIcons.Symbol.Unlock.toImageVector() }
    val Update by lazy { MiuixIcons.Symbol.Update.toImageVector() }
    val UploadCloud by lazy { MiuixIcons.Symbol.UploadCloud.toImageVector() }
    val VolumeUp by lazy { MiuixIcons.Symbol.VolumeUp.toImageVector() }
    private val batteryNormalIcons by lazy {
        listOf(
        MiuixIcons.Symbol.Battery10.toImageVector(),
        MiuixIcons.Symbol.Battery20.toImageVector(),
        MiuixIcons.Symbol.Battery30.toImageVector(),
        MiuixIcons.Symbol.Battery40.toImageVector(),
        MiuixIcons.Symbol.Battery50.toImageVector(),
        MiuixIcons.Symbol.Battery60.toImageVector(),
        MiuixIcons.Symbol.Battery70.toImageVector(),
        MiuixIcons.Symbol.Battery80.toImageVector(),
        MiuixIcons.Symbol.Battery90.toImageVector(),
        MiuixIcons.Symbol.Battery100.toImageVector(),
        )
    }
    private val batteryChargingIcons by lazy {
        listOf(
        MiuixIcons.Symbol.Battery10Charging.toImageVector(),
        MiuixIcons.Symbol.Battery20Charging.toImageVector(),
        MiuixIcons.Symbol.Battery30Charging.toImageVector(),
        MiuixIcons.Symbol.Battery40Charging.toImageVector(),
        MiuixIcons.Symbol.Battery50Charging.toImageVector(),
        MiuixIcons.Symbol.Battery60Charging.toImageVector(),
        MiuixIcons.Symbol.Battery70Charging.toImageVector(),
        MiuixIcons.Symbol.Battery80Charging.toImageVector(),
        MiuixIcons.Symbol.Battery90Charging.toImageVector(),
        MiuixIcons.Symbol.Battery100Charging.toImageVector(),
        )
    }
    fun batteryIcon(level: Int, charging: Boolean): ImageVector {
        val index = (((level.coerceIn(0, 100) + 5) / 10).coerceIn(1, 10)) - 1
        return if (charging) batteryChargingIcons[index] else batteryNormalIcons[index]
    }
}
