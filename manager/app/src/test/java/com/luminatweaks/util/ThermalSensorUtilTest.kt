package com.luminatweaks.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun classifyThermalZoneTypeMapsCommonAndroidNames() {
        assertEquals(TempSensorSource.BATTERY, classifyThermalZoneType("battery"))
        assertEquals(TempSensorSource.BATTERY, classifyThermalZoneType("mtktsbattery"))
        assertEquals(TempSensorSource.GPU, classifyThermalZoneType("gpuss-0-usr"))
        assertEquals(TempSensorSource.GPU, classifyThermalZoneType("mtktsgpu"))
        assertEquals(TempSensorSource.SKIN, classifyThermalZoneType("quiet-therm-adc"))
        assertEquals(TempSensorSource.SKIN, classifyThermalZoneType("xo_therm"))
        assertEquals(TempSensorSource.CPU, classifyThermalZoneType("cpu-1-0-usr"))
        assertEquals(TempSensorSource.CPU, classifyThermalZoneType("tsens_tz_sensor0"))
        assertNull(classifyThermalZoneType("usb_therm"))
    }

    @Test
    fun fromKeyFallsBackToBattery() {
        assertEquals(TempSensorSource.OFF, TempSensorSource.fromKey("off"))
        assertEquals(TempSensorSource.CPU, TempSensorSource.fromKey("CPU"))
        assertEquals(TempSensorSource.BATTERY, TempSensorSource.fromKey("unknown"))
        assertEquals(TempSensorSource.BATTERY, TempSensorSource.fromKey(null))
    }
}
