package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import moe.hoshikuze.reader.ui.theme.AppShapes
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    GlassDialogButton(
        onClick = rememberHapticClick(onClick, enabled && !loading),
        enabled = enabled && !loading,
        role = GlassDialogButtonRole.Primary,
        cornerRadius = GlassDialogButtonDefaults.CornerRadius,
        minHeight = GlassDialogButtonDefaults.MinHeight,
        insideMargin = GlassDialogButtonDefaults.InsideMargin,
        interactionSource = interaction,
        modifier = modifier.appPopupAnchor().sinkOnPress(interaction),
    ) {
        ButtonContent(text, loading)
    }
}
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    GlassDialogButton(
        onClick = rememberHapticClick(onClick, enabled && !loading),
        enabled = enabled && !loading,
        role = GlassDialogButtonRole.Normal,
        cornerRadius = GlassDialogButtonDefaults.CornerRadius,
        minHeight = GlassDialogButtonDefaults.MinHeight,
        insideMargin = GlassDialogButtonDefaults.InsideMargin,
        interactionSource = interaction,
        modifier = modifier.appPopupAnchor().sinkOnPress(interaction),
    ) {
        ButtonContent(text, loading)
    }
}
@Composable
fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = Color.Unspecified,
    backgroundColor: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    val base = if (contentColor.isSpecified()) contentColor else LocalContentColor.current
    val tint = if (enabled) base else base.copy(alpha = base.alpha * DISABLED_ALPHA)
    val click = rememberHapticClick(onClick, enabled)
    val anchorScope = LocalAppPopupAnchor.current
    if (LocalInGlassTopBar.current) {
        val anchorModifier = modifier.appPopupAnchor()
        val surfaceAlpha = LocalTopBarIconSurfaceAlpha.current
        val iconContent: @Composable () -> Unit = {
            if (anchorScope != null) {
                val anchor = anchorScope.anchor
                SideEffect { anchorScope.anchorContent = content }
                Box(Modifier.glassPopupAnchorContent(anchor)) {
                    CompositionLocalProvider(LocalContentColor provides tint, content = content)
                }
            } else {
                CompositionLocalProvider(LocalContentColor provides tint, content = content)
            }
        }
        if (surfaceAlpha != null && surfaceAlpha <= 0f) {
            IconButton(
                onClick = click,
                modifier = anchorModifier,
                enabled = enabled,
                backgroundColor = Color.Transparent,
                minWidth = GlassTopAppBarDefaults.ButtonSize,
                minHeight = GlassTopAppBarDefaults.ButtonSize,
                content = iconContent,
            )
            return
        }
        GlassIconButton(
            onClick = click,
            modifier = anchorModifier,
            surfaceAlpha = surfaceAlpha ?: 1f,
            shadow = GlassShadows.Regular,
            content = iconContent,
        )
        return
    }
    if (anchorScope != null) {
        val anchor = anchorScope.anchor
        SideEffect { anchorScope.anchorContent = content }
        IconButton(
            onClick = click,
            modifier = modifier.appPopupAnchor(),
            enabled = enabled,
            backgroundColor = backgroundColor,
            minWidth = Dimens.touchTarget,
            minHeight = Dimens.touchTarget,
        ) {
            Box(Modifier.glassPopupAnchorContent(anchor)) {
                CompositionLocalProvider(LocalContentColor provides tint, content = content)
            }
        }
        return
    }
    IconButton(
        onClick = click,
        modifier = modifier.appPopupAnchor(),
        enabled = enabled,
        backgroundColor = backgroundColor,
        minWidth = Dimens.touchTarget,
        minHeight = Dimens.touchTarget,
    ) {
        CompositionLocalProvider(LocalContentColor provides tint, content = content)
    }
}
@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    AppIconButton(onClick = onClick, modifier = modifier) {
        TopBarIcon(
            imageVector = AppIcons.ChevronBackward,
            contentDescription = "返回",
            modifier = if (rtl) Modifier.graphicsLayer { scaleX = -1f } else Modifier,
        )
    }
}
@Composable
fun SectionActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MiuixTheme.colorScheme.primary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val color = if (enabled) contentColor else MiuixTheme.colorScheme.disabledPrimary
    Text(
        text = text,
        style = MiuixTheme.textStyles.subtitle,
        color = color,
        modifier = modifier
            .appPopupAnchor()
            .clip(RoundedCornerShape(50))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = rememberHapticClick(onClick, enabled),
            )
            .padding(start = 12.dp, top = 6.dp, end = 16.dp, bottom = 6.dp),
    )
}
@Composable
fun AppTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = Dimens.gapM),
    contentColor: Color = MiuixTheme.colorScheme.primary,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = rememberHapticClick(onClick, enabled),
        modifier = modifier.appPopupAnchor(),
        enabled = enabled,
        cornerRadius = AppShapes.radiusMedium,
        minWidth = Dimens.touchTarget,
        minHeight = Dimens.touchTarget,
        insideMargin = contentPadding,
        colors = ButtonDefaults.buttonColors(
            color = Color.Transparent,
            disabledColor = Color.Transparent,
            contentColor = contentColor,
            disabledContentColor = contentColor.copy(alpha = contentColor.alpha * DISABLED_ALPHA),
        ),
        content = content,
    )
}
@Composable
fun AppTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = Dimens.gapM),
    contentColor: Color = MiuixTheme.colorScheme.primary,
) {
    AppTextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding,
        contentColor = contentColor,
    ) {
        Text(text, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.Medium)
    }
}
@Composable
private fun ButtonContent(text: String, loading: Boolean) {
    Box(contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MiuixTheme.textStyles.button,
            color = if (loading) Color.Transparent else LocalContentColor.current,
            maxLines = 1,
        )
        if (loading) {
            AppLoadingIndicator(
                color = LocalContentColor.current,
                size = Dimens.buttonSpinner,
            )
        }
    }
}
private const val DISABLED_ALPHA = 0.38f
private fun Color.isSpecified(): Boolean = this != Color.Unspecified
