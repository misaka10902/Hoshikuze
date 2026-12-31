package moe.hoshikuze.reader.ui.mine
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.hoshikuze.reader.ui.components.settingsCardColor
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
val ProfileSectionSpacing = 20.dp
private val ProfileTitleStart = 26.dp
private val ProfileTitleEnd = 26.dp
private val ProfileCardStart = 16.dp
private val ProfileCardEnd = 16.dp
private val ProfileCardRadius = 20.dp
@Composable
fun ProfileSectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = MiuixTheme.colorScheme.onSurface,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(
            start = ProfileTitleStart,
            end = ProfileTitleEnd,
            top = 4.dp,
            bottom = 12.dp,
        ),
    )
}
@Composable
fun ProfileInfoCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    actionEnabled: Boolean = true,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        cornerRadius = ProfileCardRadius,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = ProfileCardStart, end = ProfileCardEnd)
            ,
        insideMargin = androidx.compose.foundation.layout.PaddingValues(0.dp),
        colors = CardDefaults.defaultColors(color = settingsCardColor()),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
                Spacer(Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = subtitle,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 14.sp,
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp)) {
                Spacer(Modifier.height(17.dp))
                ProfileCardAction(
                    label = actionLabel,
                    enabled = actionEnabled,
                    onClick = onAction,
                )
                Spacer(Modifier.height(17.dp))
            }
        }
    }
}
@Composable
private fun ProfileCardAction(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Text(
        text = label,
        color = if (enabled) scheme.primary else scheme.onSurfaceVariantSummary.copy(alpha = 0.5f),
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    )
}
