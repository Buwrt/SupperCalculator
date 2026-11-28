package com.code.suppercalculator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EquationScreen() {
    var equation by remember { mutableStateOf("x^2 - 5x + 6 = 0") }
    var result by remember { mutableStateOf("READY") }

    fun solveEquation(eq: String): String {
        try {
            // 简单清洗：替换空格，处理等号右边移项
            val cleanEq = eq.replace(" ", "").replace("-", "+-")
            val parts = cleanEq.split("=")
            if (parts.size != 2) return "格式错误，请使用 = 等号"

            // 这是一个极度简化的二次方程解析器 (ax^2+bx+c=0)
            // 将等号右边的表达式转移到左边 (这里做简单处理：提取所有系数)
            val fullExpr = parts[0] + "+" + parts[1].split("+").joinToString("+") { "-$it" } // 粗略移项
            
            var a = 0.0; var b = 0.0; var c = 0.0
            
            // 使用正则提取系数 (仅针对 ax^2, bx, c)
            val terms = fullExpr.split("+").filter { it.isNotEmpty() }
            for (term in terms) {
                if (term.contains("x^2")) {
                    val coef = term.replace("x^2", "")
                    a += if (coef == "" || coef == "+") 1.0 else if (coef == "-") -1.0 else coef.toDoubleOrNull() ?: 0.0
                } else if (term.contains("x")) {
                    val coef = term.replace("x", "")
                    b += if (coef == "" || coef == "+") 1.0 else if (coef == "-") -1.0 else coef.toDoubleOrNull() ?: 0.0
                } else {
                    c += term.toDoubleOrNull() ?: 0.0
                }
            }

            if (a == 0.0) {
                if (b == 0.0) return if (c == 0.0) "任意实数解" else "无解"
                return "x = ${-c / b}"
            }

            val delta = b * b - 4 * a * c
            if (delta < 0) return "Δ < 0，无实数根"
            
            val sqrtDelta = Math.sqrt(delta)
            if (sqrtDelta == Math.floor(sqrtDelta)) {
                val x1 = (-b + sqrtDelta) / (2 * a)
                val x2 = (-b - sqrtDelta) / (2 * a)
                return if (x1 == x2) "x₁ = x₂ = $x1" else "x₁ = $x1\nx₂ = $x2"
            } else {
                // 含有根号，利用 Fraction 约分
                return "x₁ = (-$b + √${delta.toInt()}) / ${2*a}\nx₂ = (-$b - √${delta.toInt()}) / ${2*a}\n(近似: ${"%.2f".format((-b+sqrtDelta)/(2*a))})"
            }
        } catch (e: Exception) {
            return "解析失败，请检查格式"
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("EQUATION SOLVER", color = NeonCyan, fontFamily = FontFamily.Monospace, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 20.dp))
        
        OutlinedTextField(
            value = equation, 
            onValueChange = { equation = it }, 
            label = { Text("输入方程 (例: x^2 - 5x + 6 = 0)") }, 
            textStyle = LocalTextStyle.current.copy(fontSize = 18.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center), 
            modifier = Modifier.fillMaxWidth(), 
            shape = RoundedCornerShape(12.dp), 
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonCyan, unfocusedBorderColor = GridGray)
        )
        
        Spacer(Modifier.height(30.dp))
        
        Button(
            onClick = { result = solveEquation(equation) }, 
            modifier = Modifier.fillMaxWidth().height(50.dp), 
            shape = RoundedCornerShape(12.dp), 
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan.copy(alpha = 0.2f))
        ) { 
            Text("SOLVE", color = NeonCyan, fontWeight = FontWeight.Bold) 
        }
        
        Spacer(Modifier.height(40.dp))
        
        Box(
            Modifier.fillMaxWidth().weight(1f).background(SurfaceDark, RoundedCornerShape(12.dp)), 
            contentAlignment = Alignment.Center
        ) {
            Text(result, fontSize = 24.sp, fontFamily = FontFamily.Monospace, color = NeonPink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}