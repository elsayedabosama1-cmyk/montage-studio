package studio.montage.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Forces left-to-right rendering so numbers are not reordered inside an Arabic (RTL) paragraph. */
fun ltr(s: String): String = "\u202A" + s + "\u202C"

/**
 * The one button used across the app.
 *
 * Every button is a real Material button: 48dp minimum touch target, ripple, visible container.
 * Nothing in this app is drawn as a bare clickable Text any more, because those read as disabled
 * and are easy to miss with a thumb.
 */
@Composable
fun Btn(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    glyph: String? = null,
    onClick: () -> Unit
) {
    val text: @Composable () -> Unit = {
        Text(
            if (glyph != null) "$glyph  $label" else label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
    if (primary) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
        ) { text() }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3C4655)),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Surface2, contentColor = OnDark)
        ) { text() }
    }
}

/** Full-width row of equal buttons. */
@Composable
fun BtnRow(vararg buttons: Pair<String, () -> Unit>) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        buttons.forEach { (label, action) -> Btn(label, Modifier.weight(1f)) { action() } }
    }
}

/** Square glyph button for the top bar and transport row. Always 48dp, always with a label for talkback and tests. */
@Composable
fun GlyphButton(
    glyph: String,
    label: String,
    selected: Boolean = false,
    tint: Color = OnDark,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.defaultMinSize(minWidth = 48.dp)) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = if (selected) Accent else Color.Transparent,
                contentColor = if (selected) Color.White else tint
            )
        ) {
            Text(glyph, fontSize = 18.sp, color = if (selected) Color.White else tint)
        }
        Text(label, fontSize = 9.sp, color = Muted, maxLines = 1)
    }
}

/** Selectable chip. Uses a Material FilterChip so the selected state is unmistakable. */
@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Surface2,
            labelColor = OnDark,
            selectedContainerColor = Accent,
            selectedLabelColor = Color.White
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Color(0xFF3C4655),
            selectedBorderColor = Accent
        ),
        modifier = Modifier.heightIn(min = 40.dp)
    )
}

/** Small pill used for presets and saved grades. */
@Composable
fun SmallChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Accent else Color(0xFF3C4655)),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Surface2, contentColor = OnDark),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    ) { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
}

/** Labelled slider with a live numeric read-out; [onDone] fires when the drag ends so the edit is one undo step. */
@Composable
fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
    fmt: (Float) -> String = { (it * 100).roundToInt().toString() }
) {
    Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = OnDark)
            Text(ltr(fmt(value)), style = MaterialTheme.typography.labelSmall, color = Accent2)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            onValueChangeFinished = onDone,
            colors = SliderDefaults.colors(
                thumbColor = Accent,
                activeTrackColor = Accent,
                inactiveTrackColor = Surface2
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun SectionTitle(text: String, hint: String? = null) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 12.dp, bottom = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.titleSmall, color = Accent)
            if (hint != null) {
                // a small info dot, not a wall of text: tap it for the two-line explanation
                androidx.compose.material3.IconButton(
                    onClick = { open = !open },
                    modifier = Modifier.size(34.dp)
                ) {
                    Text("ⓘ", color = if (open) Accent2 else Muted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        if (hint != null && open) {
            Text(hint, style = MaterialTheme.typography.labelSmall, color = OnDark,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp))
        }
    }
}

/** One-line explanation under a control group. The user asked for the app to explain itself. */
@Composable
fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = Muted.copy(alpha = 0.9f),
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp)
    )
}

/** Shown instead of an empty panel, with a way out. */
@Composable
fun EmptyState(text: String, actionLabel: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = Muted, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Box(Modifier.padding(top = 8.dp)) { Btn(actionLabel, primary = true) { onAction() } }
        }
    }
}

/** Thin divider used between control groups. */
@Composable
fun Sep() {
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).heightIn(min = 1.dp).background(Color(0xFF262E39)))
}
