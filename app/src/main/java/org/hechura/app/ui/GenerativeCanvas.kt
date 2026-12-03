package org.hechura.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlin.math.roundToInt
import org.hechura.app.R
import org.hechura.app.domain.mxnAmount
import org.hechura.app.domain.parseHexColor
import org.hechura.app.domain.snapTape
import org.hechura.app.domain.tapeFraction
import org.hechura.app.model.BudgetBarComponent
import org.hechura.app.model.PaletteComponent
import org.hechura.app.model.ProductCardComponent
import org.hechura.app.model.SliderComponent
import org.hechura.app.model.StepsComponent
import org.hechura.app.model.TextComponent
import org.hechura.app.model.TextRole
import org.hechura.app.model.UIComponent
import org.hechura.app.ui.theme.HechuraChip
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.PrimaryButton
import org.hechura.app.ui.theme.SectionLabel
import org.hechura.app.ui.theme.SurfaceCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenerativeCanvas(
    components: List<UIComponent>,
    interactive: Boolean,
    onChip: (id: String, label: String) -> Unit,
    onSliderConfirm: (id: String, value: String) -> Unit,
    onSubmitValues: (Map<String, String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isForm = components.any { it is UIComponent.Chips } && components.any { it is UIComponent.Slider }
    var choices by remember(components) { mutableStateOf<Map<String, String>>(emptyMap()) }
    val chipIds = components.mapNotNull { (it as? UIComponent.Chips)?.component?.id }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        components.forEach { component ->
            when (component) {
                is UIComponent.Text -> CanvasText(component.component)
                is UIComponent.Chips -> {
                    val chips = component.component
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        chips.options.forEach { option ->
                            HechuraChip(
                                label = option.label,
                                selected = choices[chips.id] == option.id,
                                onClick = if (!interactive) null else {
                                    {
                                        if (isForm) {
                                            choices = choices + (chips.id to option.id)
                                        } else {
                                            onChip(option.id, option.label)
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
                is UIComponent.Slider -> {
                    val ready = chipIds.all { choices[it] != null }
                    CanvasSlider(
                        component = component.component,
                        interactive = interactive,
                        canConfirm = !isForm || ready,
                        hint = if (isForm && !ready) stringResource(R.string.ui_pick_choice) else null,
                        onConfirm = { id, value ->
                            if (isForm) onSubmitValues(choices + (id to value))
                            else onSliderConfirm(id, value)
                        },
                    )
                }
                is UIComponent.Palette -> CanvasPalette(component.component)
                is UIComponent.Steps -> CanvasSteps(component.component)
                is UIComponent.ProductCard -> CanvasProduct(component.component)
                is UIComponent.BudgetBar -> CanvasBudget(component.component)
                is UIComponent.Unknown -> Unit
            }
        }
    }
}

@Composable
private fun CanvasText(component: TextComponent) {
    when (component.role) {
        TextRole.STYLIST -> Text(
            component.text,
            modifier = Modifier.fillMaxWidth(),
            color = HechuraColors.TextPrimary,
            fontSize = 22.sp,
            textAlign = TextAlign.Center,
        )
        TextRole.HEADING -> Text(
            component.text,
            modifier = Modifier.fillMaxWidth(),
            color = HechuraColors.TextPrimary,
            fontFamily = FontFamily.Serif,
            fontSize = 20.sp,
        )
        TextRole.BODY -> Text(
            component.text,
            modifier = Modifier.fillMaxWidth(),
            color = HechuraColors.TextSecondary,
            fontSize = 16.sp,
        )
    }
}

@Composable
private fun CanvasSlider(
    component: SliderComponent,
    interactive: Boolean,
    canConfirm: Boolean,
    hint: String?,
    onConfirm: (String, String) -> Unit,
) {
    val low = component.min
    val high = maxOf(component.max, low)
    val initial = (component.defaultValue ?: low).coerceIn(low, high)
    var value by remember(component.id) { mutableDoubleStateOf(initial) }
    val step = component.step ?: 0.0
    SurfaceCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(component.label)
            Text(
                amount(value, component.unit),
                color = HechuraColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp,
            )
            Tape(
                fraction = tapeFraction(value, low, high),
                modifier = Modifier.fillMaxWidth().height(28.dp),
            )
            Slider(
                value = value.toFloat(),
                onValueChange = { raw ->
                    value = snapTape(raw.toDouble(), low, high, step)
                },
                valueRange = low.toFloat()..high.toFloat(),
                enabled = interactive,
                colors = SliderDefaults.colors(
                    thumbColor = HechuraColors.Accent,
                    activeTrackColor = HechuraColors.Accent,
                    inactiveTrackColor = Color.Transparent,
                ),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(mxnAmount(low), color = HechuraColors.TextTertiary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Text(mxnAmount(high), color = HechuraColors.TextTertiary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
            PrimaryButton(
                text = stringResource(R.string.ui_continue),
                enabled = interactive && canConfirm,
                onClick = { onConfirm(component.id, value.roundToInt().toString()) },
            )
            if (hint != null) {
                Text(hint, color = HechuraColors.TextTertiary, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CanvasPalette(component: PaletteComponent) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            component.swatches.forEach { Swatch(it.hex, it.name, struck = false) }
        }
        if (!component.avoid.isNullOrEmpty()) {
            SectionLabel(stringResource(R.string.ui_avoid))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                component.avoid.forEach { Swatch(it.hex, it.name, struck = true) }
            }
        }
        if (!component.note.isNullOrBlank()) {
            Text(component.note, color = HechuraColors.TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Swatch(hex: String, name: String?, struck: Boolean) {
    val rgb = parseHexColor(hex)
    val color = if (rgb == null) HechuraColors.SurfaceRaised else Color(
        red = rgb.red.toFloat(),
        green = rgb.green.toFloat(),
        blue = rgb.blue.toFloat(),
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
                .border(1.dp, HechuraColors.Stroke, RoundedCornerShape(4.dp)),
        ) {
            if (struck) {
                Canvas(Modifier.matchParentSize()) {
                    drawPath(
                        Path().apply {
                            moveTo(size.width * 0.1f, size.height * 0.9f)
                            lineTo(size.width * 0.9f, size.height * 0.1f)
                        },
                        color = HechuraColors.Danger,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
        }
        Text(
            name.orEmpty(),
            color = HechuraColors.TextSecondary,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp).size(width = 60.dp, height = 32.dp),
        )
    }
}

@Composable
private fun CanvasSteps(component: StepsComponent) {
    Column {
        component.items.forEachIndexed { index, item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.Top) {
                Text(
                    "${index + 1}",
                    color = HechuraColors.Brass,
                    fontFamily = FontFamily.Serif,
                    fontSize = 22.sp,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Column {
                    Text(item.title, color = HechuraColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (!item.detail.isNullOrBlank()) {
                        Text(item.detail, color = HechuraColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
            if (index < component.items.lastIndex) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(HechuraColors.Stroke))
            }
        }
    }
}

@Composable
private fun CanvasProduct(component: ProductCardComponent) {
    val context = LocalContext.current
    val open = component.link?.let { link ->
        runCatching { Uri.parse(link) }.getOrNull()?.takeIf { it.scheme == "http" || it.scheme == "https" }
    }
    SurfaceCard(
        Modifier
            .fillMaxWidth()
            .then(if (open != null) Modifier.clickable { context.startActivity(Intent(Intent.ACTION_VIEW, open)) } else Modifier),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = component.imageUrl,
                contentDescription = null,
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(4.dp)).background(HechuraColors.SurfaceRaised),
                contentScale = ContentScale.Crop,
            )
            Column(Modifier.padding(start = 12.dp)) {
                Text(component.title, color = HechuraColors.TextPrimary, fontSize = 14.sp)
                if (component.priceMxn != null) {
                    Text(
                        amount(component.priceMxn, "MXN"),
                        color = HechuraColors.TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                }
                val meta = listOfNotNull(component.store, component.nearby?.name?.takeIf { it != component.store })
                    .joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(meta, color = HechuraColors.TextTertiary, fontSize = 12.sp)
                }
                component.nearby?.distanceM?.let { meters ->
                    Text(
                        "${mxnAmount(meters)} m",
                        color = HechuraColors.Accent,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun CanvasBudget(component: BudgetBarComponent) {
    val over = component.budgetMxn?.let { component.totalMxn > it } == true
    val value = if (component.budgetMxn == null) {
        amount(component.totalMxn, "MXN")
    } else {
        stringResource(
            R.string.ui_budget_format,
            amount(component.totalMxn, "MXN"),
            amount(component.budgetMxn, "MXN"),
        )
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!component.label.isNullOrBlank()) SectionLabel(component.label)
        Text(
            value,
            color = if (over) HechuraColors.Warning else HechuraColors.TextPrimary,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
        )
        val budget = component.budgetMxn
            if (budget != null && budget > 0) {
                Tape(
                    fraction = tapeFraction(component.totalMxn, 0.0, budget),
                    ink = if (over) HechuraColors.Warning else HechuraColors.Accent,
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                )
            }
    }
}

@Composable
private fun Tape(fraction: Float, modifier: Modifier = Modifier, ink: Color = HechuraColors.Accent) {
    Canvas(modifier) {
        val y = size.height * 0.45f
        val clamped = fraction.coerceIn(0f, 1f)
        drawLine(HechuraColors.StrokeStrong, Offset(0f, y), Offset(size.width, y), 1f)
        val ticks = 40
        for (i in 0..ticks) {
            val x = size.width * i / ticks
            val h = if (i % 5 == 0) 10f else 5f
            drawLine(HechuraColors.StrokeStrong, Offset(x, y), Offset(x, y + h), 1f)
        }
        drawLine(ink, Offset(0f, y), Offset(size.width * clamped, y), 2f)
        drawCircle(ink, radius = 8f, center = Offset(size.width * clamped, y))
    }
}

private fun amount(value: Double, unit: String?): String {
    val number = mxnAmount(value)
    return if (unit.isNullOrEmpty()) number else "$number $unit"
}
