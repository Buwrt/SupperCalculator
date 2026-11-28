package com.code.suppercalculator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ChemistryScreen() {
    var input by remember { mutableStateOf("Ca(OH)2 + CO2 = CaCO3 + H2O") }
    var result by remember { mutableStateOf("等待输入...") }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "化学方程式配平", 
            color = Brand, 
            fontFamily = FontFamily.Default, 
            fontSize = 22.sp, 
            fontWeight = FontWeight.Bold, 
            modifier = Modifier.padding(top = 20.dp, bottom = 20.dp)
        )
        
        OutlinedTextField(
            value = input, 
            onValueChange = { input = it }, 
            label = { Text("输入方程式 (如 C2H6 + O2 = CO2 + H2O)") }, 
            textStyle = LocalTextStyle.current.copy(fontSize = 16.sp, fontFamily = FontFamily.Default), 
            modifier = Modifier.fillMaxWidth(), 
            shape = RoundedCornerShape(12.dp), 
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand, unfocusedBorderColor = Hairline)
        )
        
        Spacer(Modifier.height(30.dp))
        
        Button(
            onClick = { 
                // 调用算法引擎
                result = ChemBalancer.balance(input) 
            }, 
            modifier = Modifier.fillMaxWidth().height(50.dp), 
            shape = RoundedCornerShape(12.dp), 
            colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.2f))
        ) { 
            Text("配平", color = Brand, fontWeight = FontWeight.Bold, fontSize = 16.sp) 
        }
        
        Spacer(Modifier.height(40.dp))
        
        Box(
            Modifier.fillMaxWidth().weight(1f).background(CardBg, RoundedCornerShape(12.dp)).padding(16.dp), 
            contentAlignment = Alignment.Center
        ) {
            // 🔥 使用富文本组件渲染结果
            ChemicalRichText(
                text = result,
                color = Accent,
                fontSize = 22.sp
            )
        }
    }
}

// ================= 智能富文本转换器 =================
@Composable
fun ChemicalRichText(text: String, color: Color, fontSize: TextUnit) {
    val annotatedString = buildAnnotatedString {
        for (i in text.indices) {
            val char = text[i]
            if (char.isDigit()) {
                // 如果数字前面是字母或右括号，则判定为化学式里的下标，自动缩小并下沉
                val prevChar = if (i > 0) text[i - 1] else ' '
                if (prevChar.isLetter() || prevChar == ')') {
                    withStyle(
                        style = SpanStyle(
                            baselineShift = BaselineShift.Subscript, 
                            fontSize = fontSize * 0.75f
                        )
                    ) {
                        append(char)
                    }
                } else {
                    append(char) // 系数，正常大小显示
                }
            } else {
                append(char)
            }
        }
    }
    
    Text(
        text = annotatedString,
        color = color,
        fontSize = fontSize,
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}