package moe.hoshikuze.reader.ui.components
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision
import moe.hoshikuze.reader.core.util.htmlToPlainText
import moe.hoshikuze.reader.data.comic.applyComicHeaders
import moe.hoshikuze.reader.ui.theme.AppShapes
import moe.hoshikuze.reader.ui.theme.AppTheme
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
object LoadingStateSpec {
    val IndicatorSize = 24.dp
    val StrokeWidth = 2.5.dp
    val TextSpacing = 10.dp
    val TextSize = 12.sp
}
@Composable
fun LoadingState(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val fill = if (constraints.hasBoundedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
        Box(fill, contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AppLoadingIndicator()
                if (label != null) {
                    Spacer(Modifier.height(LoadingStateSpec.TextSpacing))
                    Text(
                        label,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        fontSize = LoadingStateSpec.TextSize,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
@Composable
fun AppLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.onSurfaceSecondary,
    size: Dp = LoadingStateSpec.IndicatorSize,
) {
    InfiniteProgressIndicator(
        modifier = modifier,
        color = color,
        size = size,
        strokeWidth = LoadingStateSpec.StrokeWidth,
        orbitingDotSize = LoadingStateSpec.StrokeWidth * (size.value / LoadingStateSpec.IndicatorSize.value),
    )
}
@Composable
fun BookCover(
    coverModel: Any?,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    fixedSize: DpSize? = null,
    headers: Map<String, String>? = null,
    onCoverResult: ((AsyncImagePainter.State) -> Unit)? = null,
) {
    val frame = if (contentDescription == null) modifier.clearAndSetSemantics {} else modifier
    Box(
        frame
            .clip(AppShapes.small)
            .background(MiuixTheme.colorScheme.surfaceContainerHigh),
    ) {
        if (coverModel == null) return@Box
        var loaded by remember(coverModel) { mutableStateOf(false) }
        val opacity = remember(coverModel) { Animatable(0f) }
        val spec = AppTheme.motionScheme.defaultEffectsSpec<Float>()
        LaunchedEffect(loaded) {
            if (loaded) opacity.animateTo(1f, spec)
        }
        val context = LocalPlatformContext.current
        val density = LocalDensity.current
        val request = remember(coverModel, context, fixedSize, density, headers) {
            ImageRequest.Builder(context)
                .data(coverModel)
                .apply {
                    applyComicHeaders(headers)
                    if (fixedSize != null) with(density) {
                        size(fixedSize.width.roundToPx(), fixedSize.height.roundToPx())
                    }
                }
                .precision(Precision.INEXACT)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (loaded) opacity.value else 0f },
            onSuccess = {
                loaded = true
                onCoverResult?.invoke(it)
            },
            onError = { onCoverResult?.invoke(it) },
        )
    }
}
private val REPEATED_SPACES = Regex(" {2,}")
internal fun plainBookCaption(caption: String?): String? =
    caption?.htmlToPlainText()
        ?.replace('\n', ' ')
        ?.replace(REPEATED_SPACES, " ")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
@Composable
fun BookIntro(
    intro: String,
    modifier: Modifier = Modifier,
    titleColor: Color = Color.Unspecified,
    bodyColor: Color = MiuixTheme.colorScheme.onSurfaceSecondary,
    showTitle: Boolean = true,
) {
    Column(modifier) {
        if (showTitle) {
            Text("简介", color = titleColor, style = MiuixTheme.textStyles.headline2, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(Dimens.gapXS))
        }
        Text(
            intro,
            style = MiuixTheme.textStyles.body2,
            color = bodyColor,
        )
    }
}
