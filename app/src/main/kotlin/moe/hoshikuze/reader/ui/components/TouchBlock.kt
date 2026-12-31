package moe.hoshikuze.reader.ui.components
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
fun Modifier.blockTouchesBelow(): Modifier = this.pointerInput(Unit) {}
