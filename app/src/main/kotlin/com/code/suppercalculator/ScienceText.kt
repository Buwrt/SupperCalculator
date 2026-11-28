package com.code.suppercalculator

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * v2.6.2：「好多地方不能显示小数字」的统一修复层。
 *
 * 根因有两层：
 *  1) 代码里大量使用 Unicode 上下标字符（₂₃₄、⁰¹²³、₁₂、⁻¹）。Android 系统字体
 *     常常不包含 U+2080~U+2089 这组字形，于是显示成豆腐块或直接空白；
 *  2) 化学式写成 ASCII 的 `CO2 / Ca(OH)2`，普通 Text 不会把数字压成下标。
 *
 * 这里不依赖任何特殊字形：把 Unicode 上下标**还原成普通 ASCII 数字**，再用
 * Compose 的 SpanStyle(baselineShift) 真正画成上/下标；同时把 ASCII 化学式里的
 * 数字也自动识别成下标。系数（如 2H2 前面的 2）保持正常大小。
 *
 * parseSciSpans 是纯 Kotlin，不依赖 Android，可在 JVM 单测里覆盖。
 */

enum class SciKind { NORMAL, SUB, SUP }

data class SciSpan(val text: String, val kind: SciKind)

private val SUB_DIGITS = mapOf(
    '₀' to '0', '₁' to '1', '₂' to '2', '₃' to '3', '₄' to '4',
    '₅' to '5', '₆' to '6', '₇' to '7', '₈' to '8', '₉' to '9'
)

private val SUP_CHARS = mapOf(
    '⁰' to '0', '¹' to '1', '²' to '2', '³' to '3', '⁴' to '4',
    '⁵' to '5', '⁶' to '6', '⁷' to '7', '⁸' to '8', '⁹' to '9',
    '⁻' to '-', '⁺' to '+'
)

/** 大写字母开头的化学式片段：C2H6、Ca(OH)2、H2SO4、CO2… */
private val CHEM_TOKEN = Regex("""[A-Z][a-zA-Z0-9()]*""")

/**
 * 把一段文本切成「正常 / 下标 / 上标」片段。
 * 规则（保守，避免把「共 20 个头」「1 / 1」这类普通数字误变下标）：
 *  - Unicode 下标数字 → 下标；Unicode 上标数字/正负号 → 上标
 *  - ASCII 数字仅当它落在「以大写字母开头、且至少含一个数字」的化学式片段内才做下标
 */
fun parseSciSpans(text: String): List<SciSpan> {
    if (text.isEmpty()) return emptyList()

    val chemDigit = BooleanArray(text.length)
    for (m in CHEM_TOKEN.findAll(text)) {
        val token = m.value
        if (!token.any { it.isDigit() }) continue
        for (i in m.range) if (text[i].isDigit()) chemDigit[i] = true
    }

    val out = mutableListOf<SciSpan>()
    fun push(s: String, kind: SciKind) {
        if (s.isEmpty()) return
        val last = out.lastOrNull()
        if (last != null && last.kind == kind) out[out.size - 1] = SciSpan(last.text + s, kind)
        else out += SciSpan(s, kind)
    }

    for (i in text.indices) {
        val c = text[i]
        when {
            SUB_DIGITS.containsKey(c) -> push(SUB_DIGITS.getValue(c).toString(), SciKind.SUB)
            SUP_CHARS.containsKey(c) -> push(SUP_CHARS.getValue(c).toString(), SciKind.SUP)
            c.isDigit() && chemDigit[i] -> push(c.toString(), SciKind.SUB)
            else -> push(c.toString(), SciKind.NORMAL)
        }
    }
    return out
}

/** 由片段组装富文本；下标 0.80 倍、上标 0.78 倍，比旧版 0.72 更清楚且不易被裁切 */
fun buildSciAnnotated(spans: List<SciSpan>, baseSize: TextUnit = 14.sp): AnnotatedString =
    buildAnnotatedString {
        for (sp in spans) {
            when (sp.kind) {
                SciKind.SUB -> withStyle(
                    SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = baseSize * 0.80f)
                ) { append(sp.text) }
                SciKind.SUP -> withStyle(
                    SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = baseSize * 0.78f)
                ) { append(sp.text) }
                SciKind.NORMAL -> append(sp.text)
            }
        }
    }

fun buildSciAnnotated(text: String, baseSize: TextUnit = 14.sp): AnnotatedString =
    buildSciAnnotated(parseSciSpans(text), baseSize)

/**
 * 输入框用的视觉转换：输入 `CO2` 就直接看见 `CO₂` 效果，
 * 但底层仍是 ASCII（长度 1:1，OffsetMapping.Identity 保证光标不错位），
 * 也不依赖系统是否有 Unicode 下标字形。
 */
object ChemicalVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(buildSciAnnotated(text.text, 15.sp), OffsetMapping.Identity)
}

/**
 * 全 App 统一的科学文本组件，签名与 material3 Text 常用参数保持一致，
 * 方便把已有的普通文本组件直接换过来：化学式数字自动下标、Unicode 上下标自动还原。
 */
@Composable
fun ScienceText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    style: TextStyle = LocalTextStyle.current
) {
    val effective: TextUnit = when {
        fontSize != TextUnit.Unspecified -> fontSize
        style.fontSize != TextUnit.Unspecified -> style.fontSize
        else -> 14.sp
    }
    Text(
        text = buildSciAnnotated(parseSciSpans(text), effective),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        style = style
    )
}
