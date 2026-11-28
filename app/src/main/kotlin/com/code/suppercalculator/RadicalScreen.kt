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
fun RadicalScreen() {
    var input by remember { mutableStateOf("8") } 
    var result by remember { mutableStateOf("√8 = 2√2") }

    Column(
        Modifier.fillMaxSize().padding(16.dp), 
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "根式化简", 
            color = Brand, 
            fontFamily = FontFamily.Default, 
            fontSize = 22.sp, 
            fontWeight = FontWeight.Bold, 
            modifier = Modifier.padding(top = 20.dp, bottom = 40.dp)
        )
        
        OutlinedTextField(
            value = input, 
            onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) input = it }, 
            label = { Text("输入被开方数（如 8）") }, 
            textStyle = LocalTextStyle.current.copy(fontSize = 24.sp, fontFamily = FontFamily.Default, textAlign = TextAlign.Center), 
            modifier = Modifier.fillMaxWidth(), 
            shape = RoundedCornerShape(12.dp), 
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Brand, 
                unfocusedBorderColor = Hairline
            )
        )
        
        Spacer(Modifier.height(30.dp))
        
        Button(
            onClick = { 
                val n = input.toIntOrNull() ?: 0
                // 调用我们在 MathEngine.kt 里写好的根式化简算法
                result = "√$n = ${simplifySqrt(n)}" 
            }, 
            modifier = Modifier.fillMaxWidth().height(50.dp), 
            shape = RoundedCornerShape(12.dp), 
            colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.2f))
        ) { 
            Text("化简根式", color = Brand, fontWeight = FontWeight.Bold, fontSize = 16.sp) 
        }
        
        Spacer(Modifier.height(40.dp))
        
        Box(
            Modifier.fillMaxWidth().height(120.dp).background(CardBg, RoundedCornerShape(12.dp)), 
            contentAlignment = Alignment.Center
        ) {
            Text(
                result, 
                fontSize = 42.sp, 
                fontFamily = FontFamily.Default, 
                color = Accent, 
                fontWeight = FontWeight.Bold
            )
        }
    }
}