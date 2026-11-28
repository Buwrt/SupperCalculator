package com.code.suppercalculator // ⚠️确保包名一致

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor

@Composable
fun PlotScreen() {
    var expression by remember { mutableStateOf("sin(x)") }
    var activeExpression by remember { mutableStateOf("sin(x)") }
    var tapX by remember { mutableStateOf<Float?>(null) }
    var infoText by remember { mutableStateOf("SYSTEM READY. 输入函数表达式并点击 PLOT...") }
    val scrollState = rememberScrollState()

    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val basePixelsPerUnit = 50f

    // 调用 MathEngine.kt 中的解析器
    fun calcY(x: Float): Float = MathEvaluator(activeExpression).evaluate(x)
    fun toMath(px: Float, py: Float, w: Float, h: Float): Offset = Offset((px - w / 2f - offset.x) / (basePixelsPerUnit * scale), -(py - h / 2f - offset.y) / (basePixelsPerUnit * scale))
    fun toPixel(mx: Float, my: Float, w: Float, h: Float): Offset = Offset(mx * basePixelsPerUnit * scale + w / 2f + offset.x, -my * basePixelsPerUnit * scale + h / 2f + offset.y)

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = expression, onValueChange = { expression = it },
                label = { Text("输入函数 (如 sin(x), x^2)") }, modifier = Modifier.weight(1f),
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace), singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonCyan, unfocusedBorderColor = GridGray)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { activeExpression = expression; tapX = null; infoText = "已绘制 y = $expression" },
                colors = ButtonDefaults.buttonColors(containerColor = NeonPink.copy(alpha = 0.2f)),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.height(56.dp)
            ) { Text("PLOT", color = NeonPink, fontWeight = FontWeight.Bold) }
        }
        
        // 快捷输入按钮
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState())) {
            PlotQuickBtn("sin") { expression += "sin(" }; PlotQuickBtn("cos") { expression += "cos(" }
            PlotQuickBtn("tan") { expression += "tan(" }; PlotQuickBtn("ln") { expression += "ln(" }
            PlotQuickBtn("x²") { expression += "^2" }; PlotQuickBtn("√") { expression += "sqrt(" }
            PlotQuickBtn("π") { expression += "pi" }
        }

        Spacer(Modifier.height(12.dp))
        
        // 无限画布
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(SurfaceDark)
            .pointerInput(Unit) { detectTransformGestures { _, pan, zoom, _ -> scale = (scale * zoom).coerceIn(0.05f, 100f); offset += pan } }
            .pointerInput(activeExpression, scale, offset) {
                detectTapGestures { tapOffset ->
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    val clickMath = toMath(tapOffset.x, tapOffset.y, w, h)
                    val xLeft = toMath(0f, 0f, w, h).x; val xRight = toMath(w, h, w, h).x
                    var bestX = clickMath.x; var minDistSq = Float.MAX_VALUE
                    val stepX = (xRight - xLeft) / 1000
                    for (i in 0..1000) {
                        val cx = xLeft + i * stepX; val cy = calcY(cx)
                        if (cy.isNaN() || cy.isInfinite()) continue
                        val sPos = toPixel(cx, cy, w, h)
                        val distSq = (sPos.x - tapOffset.x).let{it*it} + (sPos.y - tapOffset.y).let{it*it}
                        if (distSq < minDistSq) { minDistSq = distSq; bestX = cx }
                    }
                    tapX = bestX; val bestY = calcY(bestX)
                    infoText = "点击:(${"%.2f".format(clickMath.x)},${"%.2f".format(clickMath.y)}) | 吸附:X=${"%.3f".format(bestX)},Y=${"%.3f".format(bestY)}"
                }
            }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width; val h = size.height
                val xLeft = toMath(0f, 0f, w, h).x; val xRight = toMath(w, 0f, w, h).x
                val yTop = toMath(0f, 0f, w, h).y; val yBottom = toMath(0f, h, w, h).y
                val gridStep = if (scale < 0.2f) 10f else if (scale > 5f) 0.1f else 1f
                
                // 画网格
                var gridX = floor(xLeft / gridStep) * gridStep
                while (gridX <= xRight) { val px = toPixel(gridX, 0f, w, h).x; drawLine(GridGray, Offset(px, 0f), Offset(px, h), strokeWidth = 1f); gridX += gridStep }
                var gridY = floor(yBottom / gridStep) * gridStep
                while (gridY <= yTop) { val py = toPixel(0f, gridY, w, h).y; drawLine(GridGray, Offset(0f, py), Offset(w, py), strokeWidth = 1f); gridY += gridStep }
                
                // 画坐标轴
                val origin = toPixel(0f, 0f, w, h)
                if (origin.x in 0f..w) drawLine(NeonCyan.copy(alpha = 0.5f), Offset(origin.x, 0f), Offset(origin.x, h), strokeWidth = 2f)
                if (origin.y in 0f..h) drawLine(NeonCyan.copy(alpha = 0.5f), Offset(0f, origin.y), Offset(w, origin.y), strokeWidth = 2f)
                
                // 绘制曲线
                val path = Path(); var started = false; val stepX = (xRight - xLeft) / 500
                var x = xLeft
                while (x <= xRight) {
                    val y = calcY(x)
                    if (!y.isNaN() && !y.isInfinite()) {
                        val o = toPixel(x, y, w, h)
                        if (!started) { path.moveTo(o.x, o.y); started = true } else path.lineTo(o.x, o.y)
                    } else started = false
                    x += stepX
                }
                drawPath(path, NeonCyan.copy(alpha = 0.3f), style = Stroke(width = 8f)); drawPath(path, NeonCyan, style = Stroke(width = 3f))
                
                // 画吸附红点
                tapX?.let { tx ->
                    val ty = calcY(tx)
                    if (!ty.isNaN() && !ty.isInfinite()) {
                        val p = toPixel(tx, ty, w, h); drawCircle(NeonPink.copy(alpha = 0.3f), radius = 18f, center = p); drawCircle(NeonPink, radius = 8f, center = p)
                    }
                }
            }
        }
        
        // 底部信息栏
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(50.dp).background(SurfaceDark, RoundedCornerShape(8.dp)), contentAlignment = Alignment.CenterStart) {
            Text(infoText, fontFamily = FontFamily.Monospace, color = NeonCyan, fontSize = 14.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 12.dp).horizontalScroll(scrollState))
        }
    }
}

// 专属的快捷按钮
@Composable
fun PlotQuickBtn(text: String, onClick: () -> Unit) {
    Box(Modifier.background(SurfaceDark, RoundedCornerShape(6.dp)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(text, color = NeonCyan, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
    }
}