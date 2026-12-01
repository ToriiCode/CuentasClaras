package com.cuentasclaras.app.util;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Formateador centralizado de moneda y fechas para mantener consistencia visual en toda la app.
 */
public final class CurrencyFormatter {

    private static final Locale LOCALE_CL = new Locale("es", "CL");

    private CurrencyFormatter() {
    }

    /**
     * Formatea un valor numérico como moneda local (CLP por defecto, sin decimales innecesarios).
     */
    public static String formatCurrency(double amount) {
        NumberFormat format = NumberFormat.getNumberInstance(LOCALE_CL);
        format.setMaximumFractionDigits(0);
        String prefix = amount < 0 ? "-$" : "$";
        return prefix + format.format(Math.abs(Math.round(amount)));
    }

    /**
     * Retorna el mes actual en formato YYYY-MM para indexar presupuestos en Firestore.
     */
    public static String getCurrentMonthKey() {
        return new SimpleDateFormat("yyyy-MM", Locale.US).format(new Date());
    }

    /**
     * Formatea una marca de tiempo (epoch millis) a fecha legible dd/MM/yyyy HH:mm.
     */
    public static String formatDateTime(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", LOCALE_CL).format(new Date(millis));
    }

    /**
     * Formatea una marca de tiempo a fecha corta dd/MM/yyyy.
     */
    public static String formatDate(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy", LOCALE_CL).format(new Date(millis));
    }
}
