package com.example.announce

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Building blocks for the settings screen: small headings and grouped, rounded tiles.

/** Material 3, coloured from the wallpaper on Android 12 and up. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = Color(0xFFA8C7FA))
        else -> lightColorScheme(primary = Color(0xFF0B57D0))
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp),
    )
}

/** Background for tile [index] of [count]: large corners at the ends of a group, small ones between. */
@Composable
fun Modifier.tile(index: Int, count: Int): Modifier {
    val top = if (index == 0) 24.dp else 4.dp
    val bottom = if (index == count - 1) 24.dp else 4.dp
    return fillMaxWidth()
        .padding(bottom = if (index == count - 1) 0.dp else 2.dp)
        .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
        .background(MaterialTheme.colorScheme.surfaceContainer)
}

@Composable
fun TitleAndSummary(title: String, summary: String?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (summary != null) {
            Text(
                summary, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun ActionTile(index: Int, count: Int, title: String, summary: String, onClick: () -> Unit) {
    TitleAndSummary(
        title, summary,
        Modifier.tile(index, count).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
    )
}

@Composable
fun SwitchTile(
    index: Int, count: Int, title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.tile(index, count).clickable { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitleAndSummary(title, summary, Modifier.weight(1f).padding(end = 16.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** A slider that shows its value while dragging and reports it through [onDone] when released. */
@Composable
fun SliderTile(
    index: Int, count: Int, title: String, summary: String?, value: Float, range: ClosedFloatingPointRange<Float>,
    steps: Int, format: (Float) -> String, onDone: (Float) -> Unit,
) {
    var current by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.tile(index, count).padding(horizontal = 20.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TitleAndSummary(title, summary, Modifier.weight(1f).padding(end = 16.dp))
            Text(
                format(current), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = current, onValueChange = { current = it }, valueRange = range, steps = steps,
            onValueChangeFinished = { onDone(current) }, modifier = Modifier.height(36.dp),
        )
    }
}

@Composable
fun RadioRow(title: String, summary: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        TitleAndSummary(title, summary, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

/** Heading that opens and closes a list of apps. */
@Composable
fun GroupHeader(title: String, count: Int, open: Boolean, onToggle: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp).clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onToggle).padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Text("$count", style = MaterialTheme.typography.bodyMedium, color = muted)
        Spacer(Modifier.size(8.dp))
        Icon(
            Icons.Filled.KeyboardArrowDown, contentDescription = if (open) "Collapse" else "Expand",
            tint = muted, modifier = Modifier.rotate(if (open) 180f else 0f),
        )
    }
}
