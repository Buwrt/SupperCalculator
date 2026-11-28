package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PhysicsLabTest {

    private val g = PhysConstants.g
    private val rad30 = Math.toRadians(30.0)
    private val rad60 = Math.toRadians(60.0)

    /** 每个公式的一组自洽全量值，用于逐字段反解校验 */
    private val samples: Map<String, Map<String, Double>> by lazy {
        mapOf(
            "kin_v" to mapOf("v" to 14.0, "v0" to 2.0, "a" to 3.0, "t" to 4.0),
            "kin_s" to mapOf("s" to 32.0, "v0" to 2.0, "a" to 3.0, "t" to 4.0),
            "kin_v2" to mapOf("v" to 14.0, "v0" to 2.0, "a" to 3.0, "s" to 32.0),
            "free_fall" to mapOf("h" to 0.5 * g * 9.0, "t" to 3.0),
            "proj_R" to mapOf("R" to 400 * sin(rad60) / g, "v0" to 20.0, "theta" to 30.0),
            "proj_T" to mapOf("T" to 2 * 20 * sin(rad30) / g, "v0" to 20.0, "theta" to 30.0),
            "newton2" to mapOf("F" to 6.0, "m" to 2.0, "a" to 3.0),
            "ek" to mapOf("Ek" to 9.0, "m" to 2.0, "v" to 3.0),
            "ep" to mapOf("Ep" to 2.0 * g * 5.0, "m" to 2.0, "h" to 5.0),
            "momentum" to mapOf("p" to 6.0, "m" to 2.0, "v" to 3.0),
            "work" to mapOf("W" to 25.0, "F" to 10.0, "s" to 5.0, "theta" to 60.0),
            "pendulum" to mapOf("T" to 2 * PI * sqrt(1.0 / g), "L" to 1.0, "g" to g),
            "gravity" to mapOf(
                "F" to PhysConstants.G * 1000.0 * 1000.0,
                "m1" to 1000.0, "m2" to 1000.0, "r" to 1.0
            ),
            "collision" to mapOf(
                "m1" to 2.0, "m2" to 1.0, "u1" to 3.0, "u2" to 0.0,
                "v1" to 1.0, "v2" to 4.0
            ),
            "ohm" to mapOf("V" to 0.6, "I" to 2.0, "R" to 0.3),
            "r_series" to mapOf("R" to 60.0, "R1" to 10.0, "R2" to 20.0, "R3" to 30.0),
            "r_parallel" to mapOf("R" to 10.0 * 20.0 / 30.0, "R1" to 10.0, "R2" to 20.0),
            "power" to mapOf("P" to 24.0, "V" to 12.0, "I" to 2.0),
            "coulomb" to mapOf(
                "F" to PhysConstants.kCoulomb * 1e-6 * 2e-6 / (0.3 * 0.3),
                "q1" to 1e-6, "q2" to 2e-6, "r" to 0.3
            ),
            "heat" to mapOf("Q" to 41860.0, "c" to 4186.0, "m" to 1.0, "dT" to 10.0),
            "ideal_gas" to mapOf("P" to 101325.0, "V" to 22.414, "n" to 1.0, "T" to 273.15),
            "wave" to mapOf("v" to 340.0, "lambda" to 0.5, "f" to 680.0),
            "refraction" to mapOf(
                "n1" to 1.0, "theta1" to 30.0, "n2" to 1.5,
                "theta2" to Math.toDegrees(asin(sin(rad30) / 1.5))
            ),
            "lens" to mapOf("f" to 10.0, "u" to 30.0, "v" to 15.0)
        )
    }

    @Test fun `formula catalog is complete and ids unique`() {
        assertEquals(24, PhysicsFormulas.all.size)
        assertEquals(PhysicsFormulas.all.size, PhysicsFormulas.all.map { it.id }.toSet().size)
        PhysicsFormulas.groupOrder.forEach { group ->
            assertTrue("$group 应有公式", PhysicsFormulas.byGroup(group).isNotEmpty())
        }
        assertEquals(PhysicsFormulas.all.size, samples.size)
    }

    @Test fun `every formula can solve each supported unknown`() {
        PhysicsFormulas.all.forEach { spec ->
            val full = samples[spec.id] ?: error("缺少样本：${spec.id}")
            spec.fields.forEach { f ->
                assertTrue("${spec.id} 样本缺字段 ${f.key}", full.containsKey(f.key))
            }
            var solvable = 0
            spec.fields.forEach { f ->
                val known = full.filterKeys { it != f.key }
                val got = PhysicsFormulas.solve(spec, known, f.key) ?: return@forEach
                solvable++
                val expected = full.getValue(f.key)
                val tol = abs(expected) * 1e-4 + 1e-4
                assertEquals("${spec.id} 反解 ${f.key}", expected, got, tol)
            }
            assertTrue("${spec.id} 没有任何可解字段", solvable > 0)
        }
    }

    @Test fun `unit conversion`() {
        assertEquals(1000.0, UnitConverter.convert(1.0, "长度", "km", "m")!!, 1e-9)
        assertEquals(10.0, UnitConverter.convert(36.0, "速度", "km/h", "m/s")!!, 1e-9)
        assertEquals(PhysConstants.e, UnitConverter.convert(1.0, "能量", "eV", "J")!!, 1e-30)
        assertEquals(212.0, UnitConverter.convertTemperature(100.0, "℃", "℉")!!, 1e-9)
        assertEquals(273.15, UnitConverter.convertTemperature(0.0, "℃", "K")!!, 1e-9)
        assertNull(UnitConverter.convert(1.0, "长度", "kg", "m"))
    }

    @Test fun `constants match CODATA values`() {
        assertEquals(299792458.0, PhysConstants.c, 1e-9)
        assertEquals(6.67430e-11, PhysConstants.G, 1e-20)
        assertEquals(1.602176634e-19, PhysConstants.e, 1e-30)
        assertEquals(8.314462618, PhysConstants.R, 1e-9)
    }

    @Test fun `out of domain inputs are rejected not crashed`() {
        val proj = PhysicsFormulas.all.first { it.id == "proj_R" }
        // R 超出 v0²/g 时无实数抛射角 -> NaN 被统一入口过滤
        assertNull(PhysicsFormulas.solve(proj, mapOf("v0" to 1.0, "R" to 1e6), "theta"))
        val ohm = PhysicsFormulas.all.first { it.id == "ohm" }
        // I=0 求电阻 -> 无穷大被统一入口过滤
        assertNull(PhysicsFormulas.solve(ohm, mapOf("V" to 1.0, "I" to 0.0), "R"))
    }
}
