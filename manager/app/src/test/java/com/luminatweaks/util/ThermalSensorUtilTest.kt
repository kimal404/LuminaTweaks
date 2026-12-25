package com.luminatweaks.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalSensorUtilTest {

    @Test
    fun normalizeThermalTempHandlesMillidegreesDecidegreesAndDegrees() {
        assertEquals(42.5f, normalizeThermalTempC(42_500)!!, 0.01f)
        assertEquals(38.1f, normalizeThermalTempC(381)!!, 0.01f)
        assertEquals(35.0f, normalizeThermalTempC(35)!!, 0.01f)
    }

    @Test
    fun normalizeThermalTempRejectsInvalidReadings() {
        assertNull(normalizeThermalTempC(0))
        assertNull(normalizeThermalTempC(-50_000))
        assertNull(normalizeThermalTempC(180_000))
        assertNull(normalizeThermalTempC(-5))
    }

    @Test
    fun classifyThermalZoneTypeMapsCommonAndroidNamesAndExcludesNoisyZones() {
        assertEquals(TempSensorSource.BATTERY, classifyThermalZoneType("battery"))
        assertEquals(TempSensorSource.BATTERY, classifyThermalZoneType("mtktsbattery"))
        assertEquals(TempSensorSource.GPU, classifyThermalZoneType("gpuss-0-usr"))
        assertEquals(TempSensorSource.GPU, classifyThermalZoneType("mtktsgpu"))
        assertEquals(TempSensorSource.SKIN, classifyThermalZoneType("quiet-therm-adc"))
        assertEquals(TempSensorSource.SKIN, classifyThermalZoneType("shell_back"))
        assertEquals(TempSensorSource.CPU, classifyThermalZoneType("cpu-1-0-usr"))
        assertEquals(TempSensorSource.CPU, classifyThermalZoneType("mtktscpu"))
        assertEquals(TempSensorSource.CPU, classifyThermalZoneType("mtktsap"))

        assertNull(classifyThermalZoneType("tsens_tz_sensor0"))
        assertNull(classifyThermalZoneType("pa_therm0"))
        assertNull(classifyThermalZoneType("xo_therm"))
        assertNull(classifyThermalZoneType("usb_therm"))
        assertNull(classifyThermalZoneType("modem-skin-usr"))
        assertNull(classifyThermalZoneType("pmic-therm"))
    }

    @Test
    fun thermalZonePriorityRanksSpecificCpuZonesHigher() {
        val exactCpu = thermalZonePriority("cpuss-0-usr")!!.second
        val apTherm = thermalZonePriority("mtktsap")!!.second
        val genericCpu = thermalZonePriority("cpu-misc")!!.second
        assertTrue(exactCpu > apTherm)
        assertTrue(apTherm > genericCpu)
    }

    @Test
    fun fromKeyFallsBackToBattery() {
        assertEquals(TempSensorSource.OFF, TempSensorSource.fromKey("off"))
        assertEquals(TempSensorSource.CPU, TempSensorSource.fromKey("CPU"))
        assertEquals(TempSensorSource.BATTERY, TempSensorSource.fromKey("unknown"))
        assertEquals(TempSensorSource.BATTERY, TempSensorSource.fromKey(null))
    }

    @Test
    fun formatOverlayProfileNameAndShortLabels() {
        assertEquals("Perf", formatOverlayProfileName("performance"))
        assertEquals("Perf", formatOverlayProfileName("perf"))
        assertEquals("Balanced", formatOverlayProfileName("balanced"))
        assertEquals("Balanced", formatOverlayProfileName(""))
        assertEquals("Saver", formatOverlayProfileName("powersave"))
        assertEquals("BAT", TempSensorSource.BATTERY.shortLabel)
        assertEquals("CPU", TempSensorSource.CPU.shortLabel)
        assertEquals("GPU", TempSensorSource.GPU.shortLabel)
        assertEquals("SKIN", TempSensorSource.SKIN.shortLabel)
    }

    @Test
    fun parseDaemonTelemetryParsesFullAndPartialPayloads() {
        val full = parseDaemonTelemetry("ts=1735152000 clk=3300 bat=38.1 cpu=48.2 gpu=45.1 skin=39.4")!!
        assertEquals(1735152000L, full.epochSec)
        assertEquals(3300, full.cpuClockMhz)
        assertEquals(38.1f, full.temps[TempSensorSource.BATTERY]!!, 0.01f)
        assertEquals(48.2f, full.temps[TempSensorSource.CPU]!!, 0.01f)
        assertEquals(45.1f, full.temps[TempSensorSource.GPU]!!, 0.01f)
        assertEquals(39.4f, full.temps[TempSensorSource.SKIN]!!, 0.01f)

        val partial = parseDaemonTelemetry("ts=1735152005 clk=2800 bat=36.0 cpu=999.0")!!
        assertEquals(2800, partial.cpuClockMhz)
        assertEquals(36.0f, partial.temps[TempSensorSource.BATTERY]!!, 0.01f)
        assertNull(partial.temps[TempSensorSource.CPU])
        assertNull(partial.temps[TempSensorSource.GPU])

        assertNull(parseDaemonTelemetry(""))
        assertNull(parseDaemonTelemetry("invalid"))
    }
}
