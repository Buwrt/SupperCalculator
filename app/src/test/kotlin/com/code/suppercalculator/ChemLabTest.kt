package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

class ChemLabTest {

    @Test fun `formula parsing is shared with balancer`() {
        val comp = ChemBalancer.parseFormula("Ca(OH)2")
        assertEquals(1, comp["Ca"])
        assertEquals(2, comp["O"])
        assertEquals(2, comp["H"])
        assertFails { ChemBalancer.parseFormula("CA(OH)2") } // 大小写防呆
    }

    @Test fun `molar mass and composition`() {
        assertEquals(18.015, ChemQuant.molarMass("H2O"), 1e-3)
        assertEquals(74.092, ChemQuant.molarMass("Ca(OH)2"), 1e-2)
        assertEquals(180.156, ChemQuant.molarMass("C6H12O6"), 1e-2)
        val sum = ChemQuant.massPercent("H2O").sumOf { it.massFraction }
        assertEquals(100.0, sum, 1e-6)
        assertEquals(2.0, ChemQuant.massToMoles(36.03, "H2O"), 1e-2)
    }

    @Test fun `quantitative conversions`() {
        val n = 2.0
        assertEquals(36.03, ChemQuant.molesToMass(n, "H2O"), 1e-2)
        assertEquals(2 * ChemConstants.NA, ChemQuant.molesToParticles(n), 1.0e17)
        assertEquals(44.828, ChemQuant.molesToGasVolumeSTP(n), 1e-3)
        assertEquals(0.125, ChemQuant.dilute(0.5, 0.25, 1.0), 1e-9)
    }

    @Test fun `pH and weak acid`() {
        assertEquals(3.0, ChemQuant.pH(1e-3), 1e-9)
        assertEquals(1e-3, ChemQuant.hFromPh(3.0), 1e-15)
        assertEquals(11.0, ChemQuant.pOH(3.0), 1e-9)
        assertEquals(1.341640786e-3, ChemQuant.weakAcidH(1.8e-5, 0.1), 1e-9)
        assertTrue(ChemQuant.weakAcidValid(1.8e-5, 0.1))
    }

    @Test fun `ideal gas solve any variable`() {
        val full = mapOf("P" to 101325.0, "V" to 22.414, "n" to 1.0, "T" to 273.15)
        assertEquals(101325.0, ChemQuant.idealGas(full.filterKeys { it != "P" }, "P")!!, 50.0)
        assertEquals(1.0, ChemQuant.idealGas(full.filterKeys { it != "n" }, "n")!!, 1e-3)
        assertEquals(273.15, ChemQuant.idealGas(full.filterKeys { it != "T" }, "T")!!, 1e-2)
    }

    @Test fun `limiting reagent and yield`() {
        // 2H2 + O2 -> 2H2O，投料 H2=4mol、O2=3mol
        val r = ChemQuant.limiting(listOf(2, 1), listOf(4.0, 3.0), listOf("H2", "O2"), 2, "H2O", 85.0)!!
        assertEquals(0, r.limitingIndex)
        assertEquals("H2", r.limitingFormula)
        assertEquals(2.0, r.extent, 1e-9)
        assertEquals(4.0, r.theoreticalMoles, 1e-9)
        assertEquals(3.4, r.actualMassG / ChemQuant.molarMass("H2O") * 1, 1e-2)
    }

    @Test fun `oxidation states`() {
        assertEquals(7.0, Oxidation.states("KMnO4")!!["Mn"]!!, 1e-9)
        assertEquals(6.0, Oxidation.states("H2SO4")!!["S"]!!, 1e-9)
        assertEquals(4.0, Oxidation.states("CO2")!!["C"]!!, 1e-9)
        assertEquals(3.0, Oxidation.states("Fe2O3")!!["Fe"]!!, 1e-9)
        assertEquals(-1.0, Oxidation.states("NaCl")!!["Cl"]!!, 1e-9)
    }

    @Test fun `periodic table is offline and complete for Z 1-92`() {
        assertEquals(92, AtomicData.all.size)
        assertEquals(1, AtomicData.info("H")!!.number)
        assertEquals(6, AtomicData.info("C")!!.number)
        assertEquals(92, AtomicData.info("U")!!.number)
        assertEquals("钙", AtomicData.info("Ca")!!.nameCn)
        assertNull(AtomicData.info("Xx"))
    }

    @Test fun `balancer still works`() {
        val out = ChemBalancer.balance("H2 + O2 = H2O")
        assertTrue(out.contains("2H2"))
        assertTrue(out.contains("2H2O"))
    }

    private inline fun assertFails(block: () -> Unit) {
        try { block(); fail("应当抛出异常") } catch (e: IllegalArgumentException) { /* expected */ }
    }
}
