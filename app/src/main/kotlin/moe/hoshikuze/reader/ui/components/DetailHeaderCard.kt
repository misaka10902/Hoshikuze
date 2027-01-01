package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import moe.hoshikuze.reader.data.comic.applyComicHeaders
import moe.hoshikuze.reader.ui.components.sinkOnPress
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
private val HeaderBlurRadius = 36.dp
data class DetailHeaderPill(
    val text: String,
    val emphasized: Boolean = false,
    val onClick: (() -> Unit)? = null,
)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailHeaderCard(
    title: String,
    coverModel: Any?,
    modifier: Modifier = Modifier,
    authors: List<DetailHeaderPill> = emptyList(),
    info: List<DetailHeaderPill> = emptyList(),
    categories: List<String> = emptyList(),
    titleModifier: Modifier = Modifier,
    coverHeaders: Map<String, String>? = null,
    onCoverResult: ((coil3.compose.AsyncImagePainter.State) -> Unit)? = null,
    wide: Boolean = false,
    fillHeight: Boolean = wide,
) {
    SettingCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = cardMargin()),
    ) {
        Box(if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
            if (coverModel != null) {
                BlurredCoverBackdrop(
                    coverModel = coverModel,
                    headers = coverHeaders,
                    modifier = Modifier.matchParentSize(),
                )
            }
            Column(if (fillHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
                if (wide) {
                    WideHeaderContent(
                        title = title,
                        authors = authors,
                        info = info,
                        coverModel = coverModel,
                        titleModifier = titleModifier,
                        coverHeaders = coverHeaders,
                        onCoverResult = onCoverResult,
                        fillHeight = fillHeight,
                        modifier = if (fillHeight) Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth(),
                    )
                } else {
                    PortraitHeaderContent(
                        title = title,
                        authors = authors,
                        info = info,
                        coverModel = coverModel,
                        titleModifier = titleModifier,
                        coverHeaders = coverHeaders,
                        onCoverResult = onCoverResult,
                    )
                }
                if (categories.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(horizontal = Dimens.gapL))
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Dimens.gapL, vertical = Dimens.gapM),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.gapXS),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gapXS),
                    ) {
                        categories.forEach { DetailPill(it) }
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PortraitHeaderContent(
    title: String,
    authors: List<DetailHeaderPill>,
    info: List<DetailHeaderPill>,
    coverModel: Any?,
    titleModifier: Modifier,
    coverHeaders: Map<String, String>?,
    onCoverResult: ((coil3.compose.AsyncImagePainter.State) -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(Dimens.gapL),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
    ) {
        BookCover(
            coverModel = coverModel,
            modifier = Modifier
                .weight(0.42f)
                .aspectRatio(0.72f),
            headers = coverHeaders,
            onCoverResult = onCoverResult,
            contentDescription = null,
        )
        Column(
            Modifier
                .weight(0.58f)
                .align(Alignment.Top),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
        ) {
            Text(
                title,
                modifier = titleModifier,
                style = MiuixTheme.textStyles.title3,
                color = MiuixTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (authors.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapXS),
                    verticalArrangement = Arrangement.spacedBy(Dimens.gapXS),
                ) {
                    authors.forEach { pill -> DetailPill(pill.text, pill.emphasized, pill.onClick) }
                }
            }
            info.forEach { pill -> DetailPill(pill.text, pill.emphasized, pill.onClick) }
        }
    }
}
@Composable
private fun WideHeaderContent(
    title: String,
    authors: List<DetailHeaderPill>,
    info: List<DetailHeaderPill>,
    coverModel: Any?,
    titleModifier: Modifier,
    coverHeaders: Map<String, String>?,
    onCoverResult: ((coil3.compose.AsyncImagePainter.State) -> Unit)?,
    fillHeight: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.padding(vertical = Dimens.gapL),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
    ) {
        if (fillHeight) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.gapL),
                contentAlignment = Alignment.Center,
            ) {
                BookCover(
                    coverModel = coverModel,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(0.72f, matchHeightConstraintsFirst = true),
                    headers = coverHeaders,
                    onCoverResult = onCoverResult,
                    contentDescription = null,
                )
            }
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.gapL),
                contentAlignment = Alignment.Center,
            ) {
                BookCover(
                    coverModel = coverModel,
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .aspectRatio(0.72f),
                    headers = coverHeaders,
                    onCoverResult = onCoverResult,
                    contentDescription = null,
                )
            }
        }
        Text(
            title,
            modifier = titleModifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.gapL),
            style = MiuixTheme.textStyles.title3,
            color = MiuixTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        val pills = authors + info
        if (pills.isNotEmpty()) {
            CenteredPillRow(pills)
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CenteredPillRow(pills: List<DetailHeaderPill>) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.gapL),
        horizontalArrangement = Arrangement.spacedBy(Dimens.gapXS, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(Dimens.gapXS),
    ) {
        pills.forEach { pill -> DetailPill(pill.text, pill.emphasized, pill.onClick, compact = true) }
    }
}
@Composable
private fun BlurredCoverBackdrop(
    coverModel: Any?,
    headers: Map<String, String>?,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val request = remember(coverModel, headers, context) {
        ImageRequest.Builder(context)
            .data(coverModel)
            .apply { if (headers != null) applyComicHeaders(headers) }
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
    val scrimColor = settingsCardColor()
    Box(
        modifier
            .fillMaxSize()
            .blur(HeaderBlurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle),
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
    Box(
        modifier
            .fillMaxSize()
            .background(scrimColor.copy(alpha = 0.62f)),
    )
}
@Composable
private fun DetailPill(
    text: String,
    emphasized: Boolean = false,
    onClick: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val scheme = MiuixTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier
            .heightIn(min = Dimens.chipHeight)
            .sinkOnPress(press)
            .squircleSurface(
                if (emphasized) scheme.tertiaryContainer else scheme.secondaryVariant,
                Dimens.chipHeight / 2,
            )
            .clickable(
                enabled = onClick != null,
                interactionSource = press,
                indication = null,
                role = Role.Button,
                onClick = onClick ?: {},
            )
            .padding(
                horizontal = if (compact) Dimens.gapS else Dimens.gapM,
                vertical = Dimens.gapXS,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = if (compact) MiuixTheme.textStyles.footnote2 else MiuixTheme.textStyles.footnote1,
            color = if (emphasized) scheme.onTertiaryContainer else scheme.onSecondaryVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
