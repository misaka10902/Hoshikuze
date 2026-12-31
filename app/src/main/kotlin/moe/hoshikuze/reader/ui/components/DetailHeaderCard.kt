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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import moe.hoshikuze.reader.data.comic.applyComicHeaders
import moe.hoshikuze.reader.ui.components.sinkOnPress
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val HeaderBlurRadius = 36.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailHeaderCard(
    title: String,
    author: String?,
    categories: List<String>,
    coverModel: Any?,
    onAuthorClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    coverHeaders: Map<String, String>? = null,
    onCoverResult: ((coil3.compose.AsyncImagePainter.State) -> Unit)? = null,
    updateText: String? = null,
) {
    SettingCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = cardMargin()),
    ) {
        Box(Modifier.fillMaxWidth()) {
            if (coverModel != null) {
                BlurredCoverBackdrop(
                    coverModel = coverModel,
                    headers = coverHeaders,
                    modifier = Modifier.matchParentSize(),
                )
            }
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
                    if (!author.isNullOrBlank()) {
                        DetailPill(author, emphasized = true, onClick = onAuthorClick)
                    }
                    if (categories.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gapXS),
                            verticalArrangement = Arrangement.spacedBy(Dimens.gapXS),
                        ) {
                            categories.forEach { DetailPill(it) }
                        }
                    }
                    if (!updateText.isNullOrBlank()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.gapXS),
                            verticalArrangement = Arrangement.spacedBy(Dimens.gapXS),
                        ) {
                            DetailPill(updateText)
                        }
                    }
                }
            }
        }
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
            .padding(horizontal = Dimens.gapM, vertical = Dimens.gapXS),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MiuixTheme.textStyles.footnote1,
            color = if (emphasized) scheme.onTertiaryContainer else scheme.onSecondaryVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
