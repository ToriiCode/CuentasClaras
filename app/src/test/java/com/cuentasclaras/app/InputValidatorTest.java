package com.cuentasclaras.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.cuentasclaras.app.util.InputValidator;

import org.junit.Test;

/**
 * Pruebas unitarias de validación de entradas y seguridad de datos (InputValidator).
 */
public class InputValidatorTest {

    @Test
    public void emailValido_retornaTrue() {
        assertTrue(InputValidator.isValidEmail("estudiante@alumnos.santotomas.cl"));
        assertTrue(InputValidator.isValidEmail(" usuario.test+1@dominio.com "));
    }

    @Test
    public void emailInvalido_retornaFalse() {
        assertFalse(InputValidator.isValidEmail(""));
        assertFalse(InputValidator.isValidEmail("sin-arroba.cl"));
        assertFalse(InputValidator.isValidEmail("correo@dominio"));
        assertFalse(InputValidator.isValidEmail(null));
    }

    @Test
    public void passwordYConfirmacion_validaLongitudYCoincidencia() {
        assertFalse(InputValidator.isValidPassword("12345"));
        assertTrue(InputValidator.isValidPassword("123456"));
        assertTrue(InputValidator.passwordsMatch("ClaveSegura1", "ClaveSegura1"));
        assertFalse(InputValidator.passwordsMatch("ClaveSegura1", "OtraClave"));
    }

    @Test
    public void montoPositivo_rechazaCeroNegativosTextoYDesbordamiento() {
        assertEquals(15990.5, InputValidator.parsePositiveAmount("15990,5"), 0.001);
        assertEquals(2500.0, InputValidator.parsePositiveAmount(" 2500 "), 0.001);
        assertEquals(-1.0, InputValidator.parsePositiveAmount("0"), 0.001);
        assertEquals(-1.0, InputValidator.parsePositiveAmount("-500"), 0.001);
        assertEquals(-1.0, InputValidator.parsePositiveAmount("abc"), 0.001);
        assertEquals(-1.0, InputValidator.parsePositiveAmount("99999999999"), 0.001);
    }

    @Test
    public void formatoMes_validaFormatoAAAAMM() {
        assertTrue(InputValidator.isValidMonthKey("2026-12"));
        assertTrue(InputValidator.isValidMonthKey("2026-01"));
        assertFalse(InputValidator.isValidMonthKey("2026-13"));
        assertFalse(InputValidator.isValidMonthKey("12-2026"));
        assertFalse(InputValidator.isValidMonthKey(""));
    }

    @Test
    public void normalizacionDuplicados_ignoraMayusculasYEspaciosExtra() {
        assertEquals("fondo de emergencia",
                InputValidator.normalizeForComparison("  Fondo   de  Emergencia "));
    }
}
