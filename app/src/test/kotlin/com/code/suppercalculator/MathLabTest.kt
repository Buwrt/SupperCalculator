package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

class MathLabTest {

    @Before fun useRadians() { GlobalSettings.isDEG = false }

    @Test fun `complex arithmetic`() {
        val a = Complex(3.0, 4.0)
        val b = Complex(1.0, -2.0)
        assertEquals(11.0, (a * b).re, 1e-9)
        assertEquals(-2.0, (a * b).im, 1e-9)
        assertEquals(5.0, a.modulus(), 1e-9)
        assertEquals(4.0, (a + b).re, 1e-9)   // (3+4i)+(1-2i) = 4+2i
        assertEquals(2.0, (a + b).im, 1e-9)
        assertEquals(2.0, (a - b).re, 1e-9)   // (3+4i)-(1-2i) = 2+6i
        assertEquals(6.0, (a - b).im, 1e-9)
    }

    @Test fun `matrix determinant inverse rank and solve`() {
        val m2 = Matrix.parse("1,2;3,4")!!
        assertEquals(-2.0, m2.determinant(), 1e-9)
        assertEquals(2, m2.rank())
        assertEquals(-2.0, m2.inverse()!!.a[0][0], 1e-9)
        assertEquals(1.5, m2.inverse()!!.a[1][0], 1e-9)

        val m3 = Matrix.parse("2,-1,0;-1,2,-1;0,-1,2")!!
        assertEquals(4.0, m3.determinant(), 1e-9)

        val x = Matrix.parse("2,1;1,3")!!.solve(doubleArrayOf(5.0, 10.0))!!
        assertEquals(1.0, x[0], 1e-9)
        assertEquals(3.0, x[1], 1e-9)

        assertEquals(0.0, Matrix.parse("1,2;2,4")!!.determinant(), 1e-9)
        assertNull(Matrix.parse("1,2;2,4")!!.inverse())
    }

    @Test fun `calculus reuses expression engine`() {
        assertEquals(2.0, Calculus.integral("sin(x)", 0.0, PI), 1e-7)
        assertEquals(6.0, Calculus.derivative("x^2", 3.0), 1e-5)
        assertEquals(sqrt(2.0), Calculus.bisect("x^2-2", 0.0, 2.0)!!, 1e-8)
        val (k, c) = Calculus.tangent("x^2", 3.0)
        assertEquals(6.0, k, 1e-5)
        assertEquals(-9.0, c, 1e-5)
    }

    @Test fun `implicit multiplication and new functions`() {
        assertEquals(6.0, MathEvaluator("2x").evaluateAt(3.0), 1e-9)
        assertEquals(9.0, MathEvaluator("3(1+2)").evaluateAt(0.0), 1e-9)
        assertEquals(21.0, MathEvaluator("(1+2)(3+4)").evaluateAt(0.0), 1e-9)
        assertEquals(8.0, MathEvaluator("cbrt(512)").evaluateAt(0.0), 1e-9)
        assertEquals(3.0, MathEvaluator("lb(8)").evaluateAt(0.0), 1e-9)
    }

    @Test fun `degree mode applies to inverse trig`() {
        GlobalSettings.isDEG = true
        assertEquals(0.5, MathEvaluator("sin(30)").evaluateAt(0.0), 1e-9)
        assertEquals(30.0, MathEvaluator("asin(0.5)").evaluateAt(0.0), 1e-9)
        GlobalSettings.isDEG = false
    }

    @Test fun `number theory and statistics`() {
        assertEquals(6L, NumberTheory.gcd(48, 18))
        assertEquals(144L, NumberTheory.lcm(48, 18))
        assertEquals(24L, NumberTheory.modPow(2, 10, 1000))
        assertEquals(120L, NumberTheory.comb(10, 3).toLong())
        assertEquals("2^3 × 3^2 × 5", NumberTheory.factorText(360))
        assertTrue(NumberTheory.isPrime(97))
        assertFalse(NumberTheory.isPrime(91))

        val pts = listOf(0.0 to 1.0, 1.0 to 3.0, 2.0 to 5.0, 3.0 to 7.0)
        val (slope, intercept) = Statistics.linearRegression(pts)
        assertEquals(2.0, slope, 1e-9)
        assertEquals(1.0, intercept, 1e-9)
        assertEquals(1.0, Statistics.correlation(pts), 1e-9)
        assertTrue(abs(Statistics.stdDev(listOf(1.0, 2.0, 3.0)) - sqrt(2.0 / 3.0)) < 1e-9)
    }
}
