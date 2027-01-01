package moe.hoshikuze.reader.ui.settings
import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.LayoutDirection
import moe.hoshikuze.reader.ui.components.ColorSwatchChoice
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.settingsCardColor
import moe.hoshikuze.reader.ui.theme.AppThemes
import moe.hoshikuze.reader.ui.theme.ThemePreset
import moe.hoshikuze.reader.ui.theme.rememberWallpaperColors
@Composable
internal fun ThemePresetPicker(
    dark: Boolean,
    presets: List<ThemePreset>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val wallpaper = if (selectedId == AppThemes.DYNAMIC || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        rememberWallpaperColors(dark)
    } else {
        null
    }
    val wallpaperSwatch = if (wallpaper != null) {
        wallpaper.background to wallpaper.primary
    } else if (dark) {
        colorResource(android.R.color.system_neutral1_900) to colorResource(android.R.color.system_accent1_200)
    } else {
        colorResource(android.R.color.system_neutral1_10) to colorResource(android.R.color.system_accent1_600)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Dimens.gapS, bottom = Dimens.gapM),
    ) {
        PresetRow(
            presets = presets,
            wallpaper = wallpaperSwatch,
            selectedId = selectedId,
            onSelect = onSelect,
        )
    }
}
@Composable
private fun PresetRow(
    presets: List<ThemePreset>,
    wallpaper: Pair<Color, Color>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    val scroll = rememberScrollState()
    val selectedRequester = remember { BringIntoViewRequester() }
    var previousSelected by remember { mutableStateOf(selectedId) }
    LaunchedEffect(selectedId) {
        if (previousSelected == selectedId) return@LaunchedEffect
        previousSelected = selectedId
        withFrameNanos { }
        selectedRequester.bringIntoView()
    }
    val fade = settingsCardColor()
    Row(
        Modifier
            .drawWithCache {
                val width = Dimens.gapXL.toPx().coerceAtMost(size.width / 2f)
                val strip = Size(width, size.height)
                val right = Offset(size.width - width, 0f)
                val clear = fade.copy(alpha = 0f)
                val leftFade = Brush.horizontalGradient(listOf(fade, clear), endX = width)
                val rightFade = Brush.horizontalGradient(listOf(clear, fade), startX = right.x, endX = size.width)
                val rtl = layoutDirection == LayoutDirection.Rtl
                onDrawWithContent {
                    drawContent()
                    val showLeft = if (rtl) scroll.canScrollForward else scroll.canScrollBackward
                    val showRight = if (rtl) scroll.canScrollBackward else scroll.canScrollForward
                    if (showLeft) drawRect(leftFade, size = strip)
                    if (showRight) drawRect(rightFade, right, strip)
                }
            }
            .horizontalScroll(scroll)
            .selectableGroup()
            .padding(horizontal = Dimens.listHorizontal),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
    ) {
        val bring = { id: String ->
            if (selectedId == id) Modifier.bringIntoViewRequester(selectedRequester) else Modifier
        }
        ColorSwatchChoice(
            bg = wallpaper.first,
            accent = wallpaper.second,
            label = "跟随壁纸",
            selected = selectedId == AppThemes.DYNAMIC,
            onClick = { onSelect(AppThemes.DYNAMIC) },
            modifier = bring(AppThemes.DYNAMIC),
        )
        presets.forEach { preset ->
            ColorSwatchChoice(
                bg = preset.previewBg,
                accent = preset.previewAccent,
                label = preset.label,
                selected = selectedId == preset.id,
                onClick = { onSelect(preset.id) },
                modifier = bring(preset.id),
            )
        }
    }
}
