package moe.hoshikuze.reader.ui.components
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
@Composable
fun WideDetailLayout(
    topInset: Dp,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    unifiedScroll: Boolean = false,
    leftWeight: Float = 1f,
    rightWeight: Float = 2f,
    left: @Composable ColumnScope.() -> Unit,
    right: @Composable () -> Unit,
) {
    if (unifiedScroll) {
        Row(
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(
                    top = topInset + Dimens.screenPadding,
                    bottom = bottomInset + Dimens.screenPadding,
                ),
        ) {
            Column(
                modifier = Modifier.weight(leftWeight),
                verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
                content = left,
            )
            Box(Modifier.weight(rightWeight)) { right() }
        }
        return
    }
    Row(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(leftWeight)
                .fillMaxHeight()
                .padding(
                    top = topInset + Dimens.screenPadding,
                    bottom = bottomInset + Dimens.screenPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.gapM),
            content = left,
        )
        Box(Modifier.weight(rightWeight).fillMaxHeight()) {
            right()
        }
    }
}
