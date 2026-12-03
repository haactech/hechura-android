package org.hechura.app.ui

import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.hechura.app.R
import org.hechura.app.domain.ONBOARDING_PAGE_COUNT
import org.hechura.app.domain.clampOnboardingPage
import org.hechura.app.domain.parseHexColor
import org.hechura.app.ui.theme.HechuraColors
import org.hechura.app.ui.theme.PrimaryButton
import org.hechura.app.ui.theme.TexturedBackground

private val swatches = listOf("#3E5641", "#B87D4F", "#D4A017", "#CC6B49", "#D4C4A6")

@Composable
fun OnboardingScreen(startPage: Int, onFinish: () -> Unit) {
    val pager = rememberPagerState(initialPage = clampOnboardingPage(startPage)) { ONBOARDING_PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val pageLabel = stringResource(R.string.onb_page_of, page + 1, ONBOARDING_PAGE_COUNT)
    TexturedBackground {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.CenterEnd) {
                if (page < ONBOARDING_PAGE_COUNT - 1) {
                    Text(
                        stringResource(R.string.onb_skip),
                        color = HechuraColors.TextSecondary,
                        modifier = Modifier
                            .height(44.dp)
                            .clickable(onClick = onFinish)
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                    )
                } else {
                    Spacer(Modifier.height(44.dp))
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    OnboardingArt(index, active = pager.currentPage == index)
                    Text(
                        stringResource(pageTitle(index)),
                        color = HechuraColors.TextPrimary,
                        fontFamily = FontFamily.Serif,
                        fontSize = 28.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 24.dp),
                    )
                    Text(
                        stringResource(pageBody(index)),
                        color = HechuraColors.TextSecondary,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp,
                        modifier = Modifier.padding(top = 12.dp, start = 8.dp, end = 8.dp),
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .semantics { contentDescription = pageLabel },
                horizontalArrangement = Arrangement.Center,
            ) {
                repeat(ONBOARDING_PAGE_COUNT) { index ->
                    val current = index == page
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .height(6.dp)
                            .width(if (current) 22.dp else 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (current) HechuraColors.Accent else HechuraColors.StrokeStrong),
                    )
                }
            }
            PrimaryButton(
                text = stringResource(if (page < ONBOARDING_PAGE_COUNT - 1) R.string.onb_next else R.string.onb_open_camera),
                onClick = {
                    if (page < ONBOARDING_PAGE_COUNT - 1) {
                        scope.launch { pager.animateScrollToPage(page + 1) }
                    } else {
                        onFinish()
                    }
                },
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp),
            )
        }
    }
}

private fun pageTitle(index: Int) = when (index) {
    0 -> R.string.onb1_title
    1 -> R.string.onb2_title
    else -> R.string.onb3_title
}

private fun pageBody(index: Int) = when (index) {
    0 -> R.string.onb1_body
    1 -> R.string.onb2_body
    else -> R.string.onb3_body
}

@Composable
private fun OnboardingArt(index: Int, active: Boolean) {
    val reduceMotion = reduceMotion()
    Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
        when (index) {
            0 -> WhatWeDoArt(active, reduceMotion)
            1 -> PlacementArt(active, reduceMotion)
            else -> AutoCaptureArt(active, reduceMotion)
        }
    }
}

@Composable
private fun reduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

@Composable
private fun WhatWeDoArt(active: Boolean, reduceMotion: Boolean) {
    var shown by remember { mutableIntStateOf(if (reduceMotion) 3 else 0) }
    val tape by animateFloatAsState(if (shown > 0 || reduceMotion) 1f else 0f, tween(900), label = "tape")
    LaunchedEffect(active, reduceMotion) {
        if (!active) {
            shown = 0
            return@LaunchedEffect
        }
        if (reduceMotion) {
            shown = 3
            return@LaunchedEffect
        }
        shown = 0
        delay(150)
        repeat(3) { step ->
            shown = step + 1
            delay(350)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StepCard(stringResource(R.string.onb1_step_photo), shown >= 1) {
                Canvas(Modifier.size(72.dp, 96.dp)) { drawPath(figurePath(size.width, size.height), HechuraColors.TextPrimary, style = Stroke(2f)) }
            }
            StepCard(stringResource(R.string.onb1_step_palette), shown >= 2) {
                Column(Modifier.size(72.dp, 96.dp), verticalArrangement = Arrangement.Center) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        swatches.take(3).forEach { Swatch(it) }
                    }
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        swatches.drop(3).forEach { Swatch(it) }
                    }
                }
            }
            StepCard(stringResource(R.string.onb1_step_outfit), shown >= 3) {
                Column(Modifier.size(72.dp, 96.dp), verticalArrangement = Arrangement.Center) {
                    Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(4.dp)).background(HechuraColors.SurfaceRaised))
                    Text("1,078 MXN", color = HechuraColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Text("450 m", color = HechuraColors.Accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
            }
        }
        Canvas(Modifier.padding(top = 16.dp).fillMaxWidth().height(16.dp).padding(horizontal = 24.dp)) {
            val end = size.width * tape
            drawLine(HechuraColors.StrokeStrong, Offset(0f, size.height / 2), Offset(end, size.height / 2), 1f)
            drawLine(HechuraColors.Accent, Offset(0f, size.height / 2), Offset(end, size.height / 2), 2f)
        }
    }
}

@Composable
private fun StepCard(label: String, visible: Boolean, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.then(if (visible) Modifier else Modifier.padding(top = 14.dp))) {
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(HechuraColors.Surface.copy(alpha = if (visible) 1f else 0f))
                .border(1.dp, HechuraColors.Stroke.copy(alpha = if (visible) 1f else 0f), RoundedCornerShape(8.dp))
                .padding(8.dp),
        ) { content() }
        Text(label, color = HechuraColors.TextSecondary.copy(alpha = if (visible) 1f else 0f), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Swatch(hex: String) {
    val rgb = parseHexColor(hex)
    val color = if (rgb == null) HechuraColors.SurfaceRaised else Color(rgb.red.toFloat(), rgb.green.toFloat(), rgb.blue.toFloat())
    Box(Modifier.size(18.dp).clip(RoundedCornerShape(3.dp)).background(color).border(1.dp, HechuraColors.Stroke, RoundedCornerShape(3.dp)))
}

@Composable
private fun PlacementArt(active: Boolean, reduceMotion: Boolean) {
    val progress by animateFloatAsState(if (active || reduceMotion) 1f else 0f, tween(if (reduceMotion) 0 else 900), label = "place")
    Canvas(Modifier.fillMaxWidth().height(220.dp).padding(horizontal = 12.dp)) {
        val floor = size.height * 0.78f
        drawLine(HechuraColors.StrokeStrong, Offset(0f, floor), Offset(size.width, floor), 1f)
        val tableX = size.width * 0.22f
        val tableW = size.width * 0.14f
        val tableTop = size.height * 0.48f
        drawLine(HechuraColors.Stroke, Offset(tableX, tableTop), Offset(tableX + tableW, tableTop), 2f)
        drawLine(HechuraColors.Stroke, Offset(tableX + 6f, tableTop), Offset(tableX + 6f, floor), 2f)
        drawLine(HechuraColors.TextPrimary, Offset(tableX + tableW - 10f, tableTop), Offset(tableX + tableW - 8f, tableTop - 28f), 4f)
        val figureX = size.width * 0.78f
        if (progress > 0.2f) {
            drawPath(figurePath(52f, 120f, Offset(figureX - 26f, floor - 120f)), HechuraColors.TextPrimary, style = Stroke(2f))
        }
        val tapeEnd = (figureX - tableX - tableW) * progress
        drawLine(HechuraColors.StrokeStrong, Offset(tableX + tableW, floor + 12f), Offset(tableX + tableW + tapeEnd, floor + 12f), 1f)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Tag("105 cm", progress > 0.85f)
        Tag("120 cm", progress > 0.85f)
    }
}

@Composable
private fun Tag(text: String, visible: Boolean) {
    Text(
        text,
        color = HechuraColors.TextPrimary.copy(alpha = if (visible) 1f else 0f),
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(HechuraColors.Surface.copy(alpha = if (visible) 1f else 0f))
            .border(1.dp, HechuraColors.Stroke.copy(alpha = if (visible) 1f else 0f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun AutoCaptureArt(active: Boolean, reduceMotion: Boolean) {
    var tick by remember { mutableIntStateOf(if (reduceMotion) 4 else 0) }
    LaunchedEffect(active, reduceMotion) {
        if (!active) return@LaunchedEffect
        if (reduceMotion) {
            tick = 4
            return@LaunchedEffect
        }
        tick = 0
        delay(400)
        tick = 1
        delay(700)
        repeat(3) { step ->
            tick = 2 + step
            delay(900)
        }
        tick = 5
    }
    val green = tick >= 1
    val count = when (tick) {
        2 -> 3
        3 -> 2
        4 -> 1
        else -> null
    }
    val ink = if (green) HechuraColors.Success else HechuraColors.TextPrimary
    Box(
        Modifier
            .size(150.dp, 250.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF2E2824))
            .border(1.dp, HechuraColors.StrokeStrong, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(80.dp, 170.dp)) {
            drawPath(figurePath(size.width, size.height), ink, style = Stroke(2.5f))
        }
        if (count != null) {
            Text("$count", color = HechuraColors.TextPrimary, fontSize = 28.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
        } else if (tick >= 5) {
            Text("✓", color = HechuraColors.Bg, fontSize = 22.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).clip(RoundedCornerShape(50)).background(HechuraColors.Success).padding(10.dp))
        }
    }
}

private fun figurePath(width: Float, height: Float, origin: Offset = Offset.Zero): Path {
    val right = listOf(
        0f to 0f, 0.24f to 0.07f, 0.35f to 0.40f, 0.22f to 0.93f, 0.76f to 1.52f,
        0.86f to 3.00f, 0.70f to 4.50f, 0.56f to 2.50f, 0.57f to 3.75f, 0.38f to 7.00f,
        0.12f to 7.00f, 0f to 4.05f,
    )
    val heads = 7f
    val wide = 3.15f
    val points = buildList {
        right.forEach { (x, y) -> add(Offset(origin.x + width / 2 + x / wide * width, origin.y + y / heads * height)) }
        right.drop(1).dropLast(1).reversed().forEach { (x, y) ->
            add(Offset(origin.x + width / 2 - x / wide * width, origin.y + y / heads * height))
        }
    }
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    points.drop(1).forEach { path.lineTo(it.x, it.y) }
    path.close()
    return path
}
