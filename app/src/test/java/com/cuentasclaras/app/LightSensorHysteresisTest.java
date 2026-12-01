package com.cuentasclaras.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.cuentasclaras.app.util.LightSensorThemeManager;

import org.junit.Test;

/**
 * Pruebas unitarias de la histéresis del sensor de luminosidad para evitar parpadeos de tema.
 */
public class LightSensorHysteresisTest {

    @Test
    public void enModoClaro_bajaDe20Lux_cambiaAOscuro() {
        assertEquals(Boolean.TRUE, LightSensorThemeManager.evaluateHysteresisDecision(12.0f, false));
    }

    @Test
    public void enZonaMuertaEntre20y45Lux_noCambiaTema() {
        assertNull(LightSensorThemeManager.evaluateHysteresisDecision(30.0f, false));
        assertNull(LightSensorThemeManager.evaluateHysteresisDecision(30.0f, true));
    }

    @Test
    public void enModoOscuro_supera45Lux_cambiaAClaro() {
        assertEquals(Boolean.FALSE, LightSensorThemeManager.evaluateHysteresisDecision(60.0f, true));
    }

    @Test
    public void lecturasInvalidas_sonIgnoradas() {
        assertNull(LightSensorThemeManager.evaluateHysteresisDecision(-5.0f, false));
        assertNull(LightSensorThemeManager.evaluateHysteresisDecision(Float.NaN, true));
    }
}
