package com.cuentasclaras.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.cuentasclaras.app.data.local.model.SavingsEntry;
import com.cuentasclaras.app.util.SavingsStatsCalculator;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * Pruebas unitarias del calculador de ahorros y porcentaje de mejora mes contra mes.
 */
public class SavingsStatsCalculatorTest {

    private long millisFor(int year, int monthZeroBased, int day) {
        Calendar cal = Calendar.getInstance();
        cal.set(year, monthZeroBased, day, 12, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    @Test
    public void mejoraPositiva_calculaPorcentajeCorrecto() {
        long now = millisFor(2026, Calendar.DECEMBER, 10);
        List<SavingsEntry> entries = Arrays.asList(
                new SavingsEntry(1, "u1", SavingsEntry.TYPE_DEPOSIT, 100000, "Noviembre",
                        millisFor(2026, Calendar.NOVEMBER, 15)),
                new SavingsEntry(2, "u1", SavingsEntry.TYPE_DEPOSIT, 120000, "Diciembre",
                        millisFor(2026, Calendar.DECEMBER, 5))
        );

        SavingsStatsCalculator.SavingsStats stats = SavingsStatsCalculator.calculate(entries, now);
        assertEquals(220000.0, stats.getTotalVaultBalance(), 0.01);
        assertEquals(120000.0, stats.getCurrentMonthNet(), 0.01);
        assertEquals(100000.0, stats.getPreviousMonthNet(), 0.01);
        assertEquals(20.0, stats.getImprovementPercent(), 0.01);
        assertTrue(stats.isPositiveOrNeutral());
        assertTrue(stats.getTrendMessage().contains("+20%"));
    }

    @Test
    public void retiroEmergencia_reducePorcentajeYSaldo() {
        long now = millisFor(2026, Calendar.DECEMBER, 10);
        List<SavingsEntry> entries = Arrays.asList(
                new SavingsEntry(1, "u1", SavingsEntry.TYPE_DEPOSIT, 100000, "Noviembre",
                        millisFor(2026, Calendar.NOVEMBER, 15)),
                new SavingsEntry(2, "u1", SavingsEntry.TYPE_DEPOSIT, 80000, "Diciembre",
                        millisFor(2026, Calendar.DECEMBER, 2)),
                new SavingsEntry(3, "u1", SavingsEntry.TYPE_EMERGENCY_WITHDRAW, 30000, "Emergencia auto",
                        millisFor(2026, Calendar.DECEMBER, 8))
        );

        SavingsStatsCalculator.SavingsStats stats = SavingsStatsCalculator.calculate(entries, now);
        assertEquals(150000.0, stats.getTotalVaultBalance(), 0.01);
        assertEquals(50000.0, stats.getCurrentMonthNet(), 0.01);
        assertEquals(-50.0, stats.getImprovementPercent(), 0.01);
        assertFalse(stats.isPositiveOrNeutral());
        assertTrue(stats.getTrendMessage().contains("-50%"));
    }

    @Test
    public void primerMesAhorrando_muestraCienPorCientoPositivo() {
        long now = millisFor(2026, Calendar.DECEMBER, 10);
        List<SavingsEntry> entries = Collections.singletonList(
                new SavingsEntry(1, "u1", SavingsEntry.TYPE_DEPOSIT, 25000, "Primer ahorro",
                        millisFor(2026, Calendar.DECEMBER, 1))
        );

        SavingsStatsCalculator.SavingsStats stats = SavingsStatsCalculator.calculate(entries, now);
        assertEquals(100.0, stats.getImprovementPercent(), 0.01);
        assertTrue(stats.getBadgeText().contains("+100%"));
    }
}
