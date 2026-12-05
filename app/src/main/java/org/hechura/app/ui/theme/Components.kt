package org.hechura.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ButtonShape = RoundedCornerShape(6.dp)
private val ChipShape = RoundedCornerShape(4.dp)
private val CardShape = RoundedCornerShape(8.dp)

@Composable
fun TexturedBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.fillMaxSize().background(HechuraColors.Bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val weave = 3.dp.toPx()
            var x = 0.5f
            while (x < size.width) {
                drawLine(
                    HechuraColors.TextPrimary.copy(alpha = 0.022f),
                    Offset(x, 0f),
                    Offset(x, size.height),
                    strokeWidth = 1f,
                )
                x += weave
            }
            var y = 0.5f
            while (y < size.height) {
                drawLine(
                    HechuraColors.TextPrimary.copy(alpha = 0.014f),
                    Offset(0f, y),
                    Offset(size.width, y),
                    strokeWidth = 1f,
                )
                y += weave
            }
        }
        // Target 36 cannot opt out of edge-to-edge. Keep the weave under the
        // system bars and inset the controls.
        Box(Modifier.safeDrawingPadding()) {
            content()
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = HechuraColors.Accent,
    content: Color = HechuraColors.OnAccent,
) {
    val shape = ButtonShape
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(if (enabled) container else container.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = content, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
) {
    val borderColor = if (emphasized && enabled) HechuraColors.Accent else HechuraColors.StrokeStrong
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(ButtonShape)
            .background(if (emphasized) HechuraColors.Surface else Color.Transparent)
            .border(1.dp, borderColor, ButtonShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = HechuraColors.TextPrimary.copy(alpha = if (enabled) 1f else 0.4f),
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
        )
    }
}

@Composable
fun HechuraChip(
    label: String,
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val border = if (selected) HechuraColors.Accent else HechuraColors.StrokeStrong
    val fill = if (selected) HechuraColors.AccentSoft else Color.Transparent
    Box(
        modifier
            .heightIn(min = 44.dp)
            .clip(ChipShape)
            .background(fill)
            .border(1.dp, border, ChipShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = HechuraColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
        color = HechuraColors.TextTertiary,
    )
}

@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .clip(CardShape)
            .background(HechuraColors.Surface)
            .border(1.dp, HechuraColors.Stroke, CardShape),
        content = content,
    )
}

@Composable
fun ThinkingIndicator(message: String, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .clip(CardShape)
                .background(HechuraColors.Surface)
                .border(1.dp, HechuraColors.Stroke, CardShape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) {
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(HechuraColors.TextSecondary),
                )
            }
        }
        Text(
            message,
            modifier = Modifier.padding(top = 16.dp),
            color = HechuraColors.TextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}
