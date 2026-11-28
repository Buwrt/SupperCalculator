package com.code.suppercalculator

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FractionScreen() {
    var num1 by remember { mutableStateOf("1") }; var den1 by remember { mutableStateOf("2") }
    var num2 by remember { mutableStateOf("3") }; var den2 by remember { mutableStateOf("4") }
    var selectedOp by remember { mutableStateOf("+") }; var result by remember { mutableStateOf("等待计算") }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("精确分数计算", color = Brand, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 40.dp, top = 20.dp))
        
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            FractionInput(num1, den1, { num1 = it }, { den1 = it })
            
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                FractionOpButton("+", selectedOp == "+") { selectedOp = "+" }
                FractionOpButton("-", selectedOp == "-") { selectedOp = "-" }
                FractionOpButton("×", selectedOp == "*") { selectedOp = "*" }
                FractionOpButton("÷", selectedOp == "/") { selectedOp = "/" }
            }
            
            FractionInput(num2, den2, { num2 = it }, { den2 = it })
        }
        
        Spacer(Modifier.height(50.dp))
        
        Button(onClick = {
            result = try {
                val n1 = num1.toIntOrNull() ?: 0; val d1 = den1.toIntOrNull() ?: 1
                val n2 = num2.toIntOrNull() ?: 0; val d2 = den2.toIntOrNull() ?: 1
                if (d1 == 0 || d2 == 0) "输入有误：\n分母不能为 0" else {
                    val f1 = Fraction(n1, d1); val f2 = Fraction(n2, d2)
                    when (selectedOp) { 
                        "+" -> (f1 + f2).toString()
                        "-" -> (f1 - f2).toString()
                        "*" -> (f1 * f2).toString()
                        "/" -> (f1 / f2).toString()
                        else -> "计算出错" 
                    }
                }
            } catch (e: Exception) { "计算出错" }
        }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.12f))) { 
            Text("开始计算", color = Brand, fontWeight = FontWeight.Bold, fontSize = 16.sp) 
        }
        
        Spacer(Modifier.height(32.dp))
        
        Box(Modifier.fillMaxWidth().height(140.dp).background(CardBg, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Text(result, fontSize = 48.sp, fontFamily = FontFamily.Default, color = Accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun FractionInput(num: String, den: String, onNumChange: (String) -> Unit, onDenChange: (String) -> Unit) {
    val filter: (String) -> Boolean = { it.length <= 5 && it.all { c -> c.isDigit() || c == '-' } }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(
            value = num, onValueChange = { if (filter(it)) onNumChange(it) }, 
            modifier = Modifier.width(85.dp), 
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center, fontFamily = FontFamily.Default, fontSize = 20.sp), 
            singleLine = true, 
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand, unfocusedBorderColor = Hairline)
        )
        HorizontalDivider(modifier = Modifier.width(85.dp).padding(vertical = 4.dp), color = Brand, thickness = 2.dp)
        OutlinedTextField(
            value = den, onValueChange = { if (filter(it)) onDenChange(it) }, 
            modifier = Modifier.width(85.dp), 
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center, fontFamily = FontFamily.Default, fontSize = 20.sp), 
            singleLine = true, 
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand, unfocusedBorderColor = Hairline)
        )
    }
}

@Composable
fun FractionOpButton(op: String, isSelected: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(45.dp).background(if (isSelected) Accent.copy(alpha = 0.12f) else CardBg, RoundedCornerShape(8.dp)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Text(text = op, color = if (isSelected) Accent else Ink.copy(alpha = 0.5f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}