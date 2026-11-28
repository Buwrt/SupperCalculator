package com.code.suppercalculator

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BasicCalculatorScreen() {
    var expression by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }

    fun onKeyPress(key: String) {
        when (key) {
            "清空" -> { expression = ""; result = "" }
            "退格" -> { if (expression.isNotEmpty()) expression = expression.dropLast(1) }
            "=" -> {
                if (expression.isNotEmpty()) {
                    try {
                        val res = MathEvaluator(expression).evaluate(0f)
                        result = if (res.isNaN()) "表达式有误，请检查括号与运算符" else {
                            // 移除末尾多余的 .0
                            if (res % 1.0f == 0.0f) res.toInt().toString() else res.toString()
                        }
                    } catch (e: Exception) { result = "计算出错，请检查输入" }
                }
            }
            "sin", "cos", "tan" -> expression += "$key("
            "√" -> expression += "sqrt("
            "π" -> expression += "pi"
            else -> expression += key
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        // 显示区
        Box(Modifier.fillMaxWidth().weight(1f).background(CardBg, RoundedCornerShape(12.dp)).padding(16.dp), contentAlignment = Alignment.BottomEnd) {
            Column(horizontalAlignment = Alignment.End) {
                Text(expression, color = Ink, fontSize = 32.sp, fontFamily = FontFamily.Default)
                Spacer(Modifier.height(8.dp))
                Text(result, color = Brand, fontSize = 42.sp, fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold)
            }
        }
        
        Spacer(Modifier.height(16.dp))
        
        // 🔥 修复后的键盘区（补上了 0 和小数点）
        val keys = listOf(
            listOf("sin", "cos", "tan", "清空", "退格"),
            listOf("(", ")", "√", "π", "/"),
            listOf("7", "8", "9", "*", "^"),
            listOf("4", "5", "6", "-", "="),
            listOf("1", "2", "3", "0", ".")
        )
        
        keys.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    val btnColor = when (key) {
                        "=" -> Brand.copy(alpha = 0.9f)
                        "清空", "退格" -> Accent.copy(alpha = 0.12f)
                        "+", "-", "*", "/", "^", "(", ")", "." -> CardBg.copy(alpha = 0.8f)
                        else -> CardBg
                    }
                    val textColor = when (key) {
                        "=" -> CardBg
                        "清空", "退格" -> Accent
                        else -> Brand
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(60.dp)
                            .background(btnColor, RoundedCornerShape(8.dp))
                            .clickable { onKeyPress(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(key, color = textColor, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Default)
                    }
                }
            }
        }
    }
}