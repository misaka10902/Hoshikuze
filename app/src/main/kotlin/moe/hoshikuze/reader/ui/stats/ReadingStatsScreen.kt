package moe.hoshikuze.reader.ui.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import moe.hoshikuze.reader.ui.components.AppIcons
import moe.hoshikuze.reader.ui.components.appTabRowWidth
import moe.hoshikuze.reader.ui.components.AppScaffold
import moe.hoshikuze.reader.ui.components.AppTopBar
import moe.hoshikuze.reader.ui.components.BookCover
import moe.hoshikuze.reader.ui.components.Dimens
import moe.hoshikuze.reader.ui.components.EmptyState
import moe.hoshikuze.reader.ui.components.EmptyStateKind
import moe.hoshikuze.reader.ui.components.LoadingState
import moe.hoshikuze.reader.ui.components.LocalSettingsLayout
import moe.hoshikuze.reader.ui.components.SectionHeader
import moe.hoshikuze.reader.ui.components.SettingsSectionSpacer
import moe.hoshikuze.reader.ui.components.animationsEnabled
import moe.hoshikuze.reader.ui.components.cardMargin
import moe.hoshikuze.reader.ui.components.horizontalOnly
import moe.hoshikuze.reader.ui.components.pageScroll
import moe.hoshikuze.reader.ui.components.rememberAppTopBarScroll
import moe.hoshikuze.reader.ui.components.rememberWindowSizeDp
import moe.hoshikuze.reader.ui.components.isWideWindow
import moe.hoshikuze.reader.ui.components.settingsCardColor
import moe.hoshikuze.reader.ui.components.settingsPageColor
import moe.hoshikuze.reader.ui.theme.AppShapes
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

private val EmphasizedEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

@Composable
private fun rememberCountUp(
    target: Float,
    durationMillis: Int = 1100,
    delayMillis: Int = 0,
): State<Float> {
    val enabled = animationsEnabled()
    val value = remember { Animatable(if (enabled) 0f else target) }
    LaunchedEffect(target, enabled) {
        if (!enabled) {
            value.snapTo(target)
            return@LaunchedEffect
        }
        if (value.value == 0f && delayMillis > 0) delay(delayMillis.toLong())
        value.animateTo(target, tween(durationMillis, easing = EmphasizedEasing))
    }
    return value.asState()
}

@Composable
fun ReadingStatsScreen(
    onBack: () -> Unit,
    viewModel: ReadingStatsViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pageColor = settingsPageColor()
    val topBarScroll = rememberAppTopBarScroll()
    AppScaffold(
        topBarScroll = topBarScroll,
        containerColor = pageColor,
        topBar = {
            AppTopBar("阅读时长", topBarScroll, onBack = onBack, containerColor = pageColor)
        },
    ) { padding ->
        val ui = state
        when {
            ui == null -> LoadingState(Modifier.padding(padding))
            ui.summary.isEmpty -> EmptyState(
                EmptyStateKind.NoReadingHistory,
                modifier = Modifier.padding(padding),
            )
            else -> StatsContent(ui, padding, viewModel::selectRange)
        }
    }
}

@Composable
private fun StatsContent(
    ui: ReadingStatsUi,
    padding: PaddingValues,
    onSelectRange: (StatsRange) -> Unit,
) {
    val s = ui.summary
    val chartBackdrop = rememberLayerBackdrop()
    val wide = isWideWindow(rememberWindowSizeDp())
    CompositionLocalProvider(LocalSettingsLayout provides true) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding.horizontalOnly())
                .pageScroll()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(top = padding.calculateTopPadding() + 4.dp, bottom = Dimens.gapXL + padding.calculateBottomPadding()),
        ) {
            if (wide) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = cardMargin(), end = cardMargin(), top = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapM),
                ) {
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Dimens.gapS),
                    ) {
                        StatTile("今天", s.todayMillis, Modifier.fillMaxWidth())
                        StatTile("本周", s.weekMillis, Modifier.fillMaxWidth())
                        StatTile("累计", s.totalMillis, Modifier.fillMaxWidth())
                        GlassSegmentedTabRow(
                            tabs = StatsRange.entries.map { it.label },
                            selectedIndex = ui.range.ordinal,
                            onSelect = { onSelectRange(StatsRange.entries[it]) },
                            backdrop = chartBackdrop,
                            surfaceAlpha = 0f,
                            shadow = null,
                            modifier = Modifier.fillMaxWidth().appTabRowWidth(),
                        )
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = AppShapes.radiusLarge,
                            colors = CardDefaults.defaultColors(color = settingsCardColor()),
                        ) {
                            ReadingHeatmap(
                                daily = ui.rangeSummary.daily,
                                today = ui.today,
                                from = ui.from,
                                modifier = Modifier.padding(Dimens.gapL),
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        if (ui.topBooks.isNotEmpty()) {
                            SmallTitle(
                                text = "阅读排行",
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(
                                    start = 0.dp,
                                    end = 0.dp,
                                    top = Dimens.settingsTitleVertical,
                                    bottom = Dimens.settingsTitleVertical,
                                ),
                            )
                            ui.topBooks.forEachIndexed { index, book ->
                                RankingBookRow(
                                    book,
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = if (index == 0) 0.dp else Dimens.gapXS, bottom = Dimens.gapXS),
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = cardMargin(), end = cardMargin(), top = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.gapS),
                ) {
                    StatTile("今天", s.todayMillis, Modifier.weight(1f))
                    StatTile("本周", s.weekMillis, Modifier.weight(1f))
                    StatTile("累计", s.totalMillis, Modifier.weight(1f))
                }
                Spacer(Modifier.height(Dimens.settingsSectionGap))
                GlassSegmentedTabRow(
                    tabs = StatsRange.entries.map { it.label },
                    selectedIndex = ui.range.ordinal,
                    onSelect = { onSelectRange(StatsRange.entries[it]) },
                    backdrop = chartBackdrop,
                    surfaceAlpha = 0f,
                    shadow = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = cardMargin())
                        .appTabRowWidth(),
                )
                SettingsSectionSpacer()
                Card(
                    modifier = Modifier.padding(horizontal = cardMargin()),
                    cornerRadius = AppShapes.radiusLarge,
                    colors = CardDefaults.defaultColors(color = settingsCardColor()),
                ) {
                    ReadingHeatmap(
                        daily = ui.rangeSummary.daily,
                        today = ui.today,
                        from = ui.from,
                        modifier = Modifier.padding(Dimens.gapL),
                    )
                }
                if (ui.topBooks.isNotEmpty()) {
                    SettingsSectionSpacer()
                    SectionHeader("阅读排行")
                    ui.topBooks.forEachIndexed { index, book ->
                        RankingBookRow(
                            book,
                            Modifier.padding(
                                start = cardMargin(),
                                end = cardMargin(),
                                top = if (index == 0) 0.dp else Dimens.gapXS,
                                bottom = Dimens.gapXS,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DurationFigure(millis: Long, numberSize: Int, modifier: Modifier = Modifier) {
    val animated by rememberCountUp(millis.toFloat(), durationMillis = 1300)
    val (number, unit) = durationParts(animated.toLong())
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = number,
            fontSize = numberSize.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = unit,
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(start = 3.dp, bottom = (numberSize / 7).dp),
            maxLines = 1,
        )
    }
}

private fun durationParts(millis: Long): Pair<String, String> =
    if (millis < 3_600_000L) {
        (millis / 60_000L).toString() to "分钟"
    } else {
        val hours = millis / 3_600_000L
        val remainder = (millis % 3_600_000L) / 600_000L
        if (remainder == 0L) "$hours" to "小时" else "$hours.$remainder" to "小时"
    }

@Composable
private fun RankingBookRow(book: TopBook, modifier: Modifier) {
    val scheme = MiuixTheme.colorScheme
    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        cornerRadius = AppShapes.radiusLarge,
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = CardDefaults.defaultColors(color = settingsCardColor()),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(42.dp).aspectRatio(3f / 4f)) {
                BookCover(
                    coverModel = book.coverModel,
                    modifier = Modifier.fillMaxSize(),
                    headers = book.coverHeaders,
                    contentDescription = null,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    book.title,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildString {
                    if (book.author.isNotBlank()) append(book.author).append(" | ")
                    append(formatDuration(book.millis))
                }
                Text(
                    subtitle,
                    style = MiuixTheme.textStyles.footnote1,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StatTile(label: String, millis: Long, modifier: Modifier) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {},
        cornerRadius = AppShapes.radiusLarge,
        insideMargin = PaddingValues(horizontal = Dimens.gapM, vertical = Dimens.gapM),
        colors = CardDefaults.defaultColors(color = settingsCardColor()),
    ) {
        Column {
            Text(label, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Spacer(Modifier.height(2.dp))
            DurationFigure(millis, numberSize = 24)
        }
    }
}

@Composable
private fun ReadingHeatmap(daily: Map<Long, Long>, today: LocalDate, from: LocalDate?, modifier: Modifier) {
    val scheme = MiuixTheme.colorScheme
    val levels = listOf(
        scheme.surfaceContainerHighest,
        scheme.primary.copy(alpha = 0.30f),
        scheme.primary.copy(alpha = 0.50f),
        scheme.primary.copy(alpha = 0.75f),
        scheme.primary,
    )
    val cellShape = AppShapes.extraSmall
    Column(modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = Dimens.gapXS
            val weeks = ((maxWidth + gap) / (HEAT_CELL_TARGET + gap)).toInt().coerceIn(MIN_WEEKS, MAX_WEEKS)
            val cell = (maxWidth - gap * (weeks - 1)) / weeks
            val startOfWeek = TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
            val lastMonday = today.with(startOfWeek)
            val firstMonday = from?.with(startOfWeek) ?: lastMonday.minusWeeks(weeks - 1L)
            val weekCount = ChronoUnit.WEEKS.between(firstMonday, lastMonday).toInt() + 1
            val startDay = (from ?: firstMonday).toEpochDay()
            val endDay = today.toEpochDay()
            val readDays = daily.count { (day, time) -> day in startDay..endDay && heatLevel(time) > 0 }
            val scroller = androidx.compose.runtime.key(firstMonday, lastMonday, weeks) {
                rememberLazyListState(initialFirstVisibleItemIndex = (weekCount - weeks).coerceAtLeast(0))
            }
            Column(
                Modifier.semantics {
                    contentDescription = if (from == null) "近${weeks}周有${readDays}天在读" else "所选日期有${readDays}天在读"
                },
            ) {
                LazyRow(state = scroller, horizontalArrangement = Arrangement.spacedBy(gap)) {
                    items(weekCount) { w ->
                        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                            for (d in 0 until 7) {
                                val date = firstMonday.plusWeeks(w.toLong()).plusDays(d.toLong())
                                val color = if (date.isAfter(today) || (from != null && date.isBefore(from))) Color.Transparent
                                else levels[heatLevel(daily[date.toEpochDay()] ?: 0L)]
                                Box(
                                    Modifier
                                        .size(cell)
                                        .clip(cellShape)
                                        .background(color),
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = Dimens.gapM),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${firstMonday.monthValue}月${firstMonday.dayOfMonth}日起",
                        style = MiuixTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                        modifier = Modifier.weight(1f),
                    )
                    Text("少", style = MiuixTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
                    levels.forEach { c ->
                        Spacer(Modifier.width(Dimens.gapXS))
                        Box(
                            Modifier
                                .size(Dimens.gapM)
                                .clip(cellShape)
                                .background(c),
                        )
                    }
                    Spacer(Modifier.width(Dimens.gapXS))
                    Text("多", style = MiuixTheme.textStyles.footnote1, color = scheme.onSurfaceVariantSummary)
                }
            }
        }
    }
}

private val HEAT_CELL_TARGET = Dimens.gapL
private const val MIN_WEEKS = 8
private const val MAX_WEEKS = 53
