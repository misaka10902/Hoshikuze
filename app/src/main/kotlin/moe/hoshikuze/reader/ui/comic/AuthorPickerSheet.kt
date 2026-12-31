package moe.hoshikuze.reader.ui.comic
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.hoshikuze.reader.data.comic.ComicAuthor
import moe.hoshikuze.reader.ui.components.AppBottomSheet
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.LocalAppSheetTopInset
import moe.hoshikuze.reader.ui.components.LocalSheetContentBottomInset
import moe.hoshikuze.reader.ui.components.TopBarGlassAction
import moe.hoshikuze.reader.ui.components.TopBarSymbols
import moe.hoshikuze.reader.ui.components.settingsCardColor
import moe.hoshikuze.reader.ui.theme.AppShapes
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.utils.overScrollVertical
@Composable
fun AuthorPickerSheet(
    authors: List<ComicAuthor>,
    onDismiss: () -> Unit,
    onPick: (ComicAuthor) -> Unit,
) {
    val scrollState = rememberScrollState()
    val scheme = MiuixTheme.colorScheme
    AppBottomSheet(
        onDismissRequest = onDismiss,
        title = "选择作者",
        progressiveHeader = true,
        scrollOffset = { scrollState.value.toFloat() },
        immersive = true,
        startAction = {
            TopBarGlassAction(
                symbol = TopBarSymbols.Close,
                description = "关闭",
                onClick = { dismiss() },
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .overScrollVertical(isEnabled = { scrollState.maxValue > 0 })
                .verticalScroll(scrollState, overscrollEffect = null)
                .padding(top = LocalAppSheetTopInset.current + Dimens.gapS)
                .padding(bottom = LocalSheetContentBottomInset.current),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .squircleSurface(settingsCardColor(), AppShapes.radiusLarge)
                    .padding(vertical = 8.dp),
            ) {
                authors.forEach { author ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                onPick(author)
                                dismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            AppIcons.ContactsCircleFill,
                            contentDescription = null,
                            modifier = Modifier.size(23.dp),
                            tint = scheme.onSurface.copy(alpha = 0.92f),
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            author.name,
                            color = scheme.onSurface,
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
