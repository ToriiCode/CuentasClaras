package com.cuentasclaras.app.util;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;

import com.cuentasclaras.app.model.SavingsEntry;
import com.cuentasclaras.app.model.Transaction;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Utilidad financiera centralizada:
 * 1) Formato de moneda CLP y fechas.
 * 2) Cálculo de resumen mensual (para ejecutar en ExecutorService).
 * 3) Cálculo de porcentaje de mejora de ahorros mes contra mes (+X% / -X%).
 * 4) Exportación de movimientos a archivo CSV + FileProvider.
 */
public final class FinanceUtils {

    private static final Locale LOCALE_CL = new Locale("es", "CL");

    private FinanceUtils() {
    }

    // ==================== FORMATO MONEDA Y FECHAS ====================

    public static String formatCurrency(double amount) {
        NumberFormat format = NumberFormat.getNumberInstance(LOCALE_CL);
        format.setMaximumFractionDigits(0);
        return (amount < 0 ? "-$" : "$") + format.format(Math.abs(Math.round(amount)));
    }

    public static String getCurrentMonthKey() {
        return new SimpleDateFormat("yyyy-MM", Locale.US).format(new Date());
    }

    public static String formatDateTime(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", LOCALE_CL).format(new Date(millis));
    }

    public static String formatDate(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy", LOCALE_CL).format(new Date(millis));
    }

    // ==================== RESUMEN MENSUAL (EXECUTORSERVICE) ====================

    public static class CategoryBreakdown {
        private final String category;
        private final int count;
        private final double totalAmount;
        private final double percentage;

        public CategoryBreakdown(String category, int count, double totalAmount, double percentage) {
            this.category = category;
            this.count = count;
            this.totalAmount = totalAmount;
            this.percentage = percentage;
        }

        public String getCategory() { return category; }
        public int getCount() { return count; }
        public double getTotalAmount() { return totalAmount; }
        public double getPercentage() { return percentage; }
    }

    public static class MonthlySummary {
        private final double totalIncome, totalExpense, netBalance, averageExpenseRating;
        private final int transactionCount, recurringCount;
        private final String topExpenseCategory;
        private final Map<String, CategoryBreakdown> expensesByCategory;

        public MonthlySummary(double totalIncome, double totalExpense, double netBalance,
                              int transactionCount, int recurringCount, double averageExpenseRating,
                              String topExpenseCategory, Map<String, CategoryBreakdown> expensesByCategory) {
            this.totalIncome = totalIncome;
            this.totalExpense = totalExpense;
            this.netBalance = netBalance;
            this.transactionCount = transactionCount;
            this.recurringCount = recurringCount;
            this.averageExpenseRating = averageExpenseRating;
            this.topExpenseCategory = topExpenseCategory;
            this.expensesByCategory = Collections.unmodifiableMap(expensesByCategory);
        }

        public double getTotalIncome() { return totalIncome; }
        public double getTotalExpense() { return totalExpense; }
        public double getNetBalance() { return netBalance; }
        public int getTransactionCount() { return transactionCount; }
        public int getRecurringCount() { return recurringCount; }
        public double getAverageExpenseRating() { return averageExpenseRating; }
        public String getTopExpenseCategory() { return topExpenseCategory; }
        public Map<String, CategoryBreakdown> getExpensesByCategory() { return expensesByCategory; }

        @NonNull
        public String toShareableText(String monthKey) {
            StringBuilder sb = new StringBuilder();
            sb.append("Resumen Cuentas Claras (").append(monthKey).append(")\n")
                    .append("------------------------------\n")
                    .append("• Ingresos: ").append(formatCurrency(totalIncome)).append("\n")
                    .append("• Gastos: ").append(formatCurrency(totalExpense)).append("\n")
                    .append("• Saldo neto: ").append(formatCurrency(netBalance)).append("\n")
                    .append("• Movimientos: ").append(transactionCount)
                    .append(" (Recurrentes: ").append(recurringCount).append(")\n")
                    .append(String.format(Locale.getDefault(),
                            "• Valoración promedio gastos: %.1f / 5.0 ★\n", averageExpenseRating))
                    .append("• Mayor gasto en: ").append(topExpenseCategory).append("\n");
            if (!expensesByCategory.isEmpty()) {
                sb.append("\nDesglose por categoría:\n");
                for (CategoryBreakdown cb : expensesByCategory.values()) {
                    sb.append(String.format(Locale.getDefault(), "- %s: %s (%.0f%%)\n",
                            cb.getCategory(), formatCurrency(cb.getTotalAmount()), cb.getPercentage()));
                }
            }
            return sb.toString();
        }
    }

    @NonNull
    public static MonthlySummary calculateMonthlySummary(List<Transaction> transactions) {
        if (transactions == null || transactions.isEmpty()) {
            return new MonthlySummary(0, 0, 0, 0, 0, 0, "Sin gastos", new LinkedHashMap<>());
        }
        double income = 0, expense = 0, ratingSum = 0;
        int recurringCount = 0, expenseCount = 0;
        Map<String, double[]> rawCat = new LinkedHashMap<>();

        for (Transaction tx : transactions) {
            if (tx.isRecurring()) recurringCount++;
            if (tx.isExpense()) {
                expense += tx.getAmount();
                expenseCount++;
                ratingSum += tx.getWorthItRating();
                String cat = tx.getCategory() != null ? tx.getCategory() : "Otros";
                double[] acc = rawCat.computeIfAbsent(cat, k -> new double[]{0, 0});
                acc[0] += 1;
                acc[1] += tx.getAmount();
            } else {
                income += tx.getAmount();
            }
        }

        Map<String, CategoryBreakdown> breakdown = new LinkedHashMap<>();
        String topCat = "Sin gastos";
        double topAmt = -1;
        for (Map.Entry<String, double[]> e : rawCat.entrySet()) {
            double total = e.getValue()[1];
            double pct = expense > 0 ? (total / expense) * 100.0 : 0.0;
            breakdown.put(e.getKey(), new CategoryBreakdown(e.getKey(), (int) e.getValue()[0], total, pct));
            if (total > topAmt) {
                topAmt = total;
                topCat = e.getKey();
            }
        }
        double avgRating = expenseCount > 0 ? (ratingSum / expenseCount) : 0.0;
        return new MonthlySummary(income, expense, income - expense,
                transactions.size(), recurringCount, avgRating, topCat, breakdown);
    }

    // ==================== BÓVEDA DE AHORROS (% MES CONTRA MES) ====================

    public static class SavingsStats {
        private final double totalVaultBalance, currentMonthNet, previousMonthNet, improvementPercent;
        private final boolean positiveOrNeutral;
        private final String badgeText, trendMessage;

        public SavingsStats(double totalVaultBalance, double currentMonthNet, double previousMonthNet,
                            double improvementPercent, boolean positiveOrNeutral,
                            String badgeText, String trendMessage) {
            this.totalVaultBalance = totalVaultBalance;
            this.currentMonthNet = currentMonthNet;
            this.previousMonthNet = previousMonthNet;
            this.improvementPercent = improvementPercent;
            this.positiveOrNeutral = positiveOrNeutral;
            this.badgeText = badgeText;
            this.trendMessage = trendMessage;
        }

        public double getTotalVaultBalance() { return totalVaultBalance; }
        public double getCurrentMonthNet() { return currentMonthNet; }
        public double getPreviousMonthNet() { return previousMonthNet; }
        public double getImprovementPercent() { return improvementPercent; }
        public boolean isPositiveOrNeutral() { return positiveOrNeutral; }
        public String getBadgeText() { return badgeText; }
        public String getTrendMessage() { return trendMessage; }
    }

    @NonNull
    public static SavingsStats calculateSavingsStats(List<SavingsEntry> entries, long nowMillis) {
        Calendar nowCal = Calendar.getInstance();
        nowCal.setTimeInMillis(nowMillis);
        int currYear = nowCal.get(Calendar.YEAR), currMonth = nowCal.get(Calendar.MONTH);

        Calendar prevCal = (Calendar) nowCal.clone();
        prevCal.add(Calendar.MONTH, -1);
        int prevYear = prevCal.get(Calendar.YEAR), prevMonth = prevCal.get(Calendar.MONTH);

        double total = 0, currNet = 0, prevNet = 0;
        Calendar itemCal = Calendar.getInstance();
        if (entries != null) {
            for (SavingsEntry e : entries) {
                double signed = e.isDeposit() ? e.getAmount() : -e.getAmount();
                total += signed;
                itemCal.setTimeInMillis(e.getDateMillis());
                int y = itemCal.get(Calendar.YEAR), m = itemCal.get(Calendar.MONTH);
                if (y == currYear && m == currMonth) currNet += signed;
                else if (y == prevYear && m == prevMonth) prevNet += signed;
            }
        }

        double pct;
        boolean positive;
        String badge, message;
        if (Math.abs(prevNet) < 0.01) {
            if (currNet > 0) {
                pct = 100.0; positive = true;
                badge = "+100% vs mes ant.";
                message = "Este mes ahorraste +100% más que el mes anterior (¡excelente comienzo!).";
            } else if (currNet < 0) {
                pct = -100.0; positive = false;
                badge = "-100% vs mes ant.";
                message = "Este mes retiraste ahorros por emergencia (-100% vs el mes anterior).";
            } else {
                pct = 0.0; positive = true;
                badge = "0% vs mes ant.";
                message = "Sin variaciones (0%) respecto al mes anterior. ¡Agrega tu primer aporte!";
            }
        } else {
            pct = ((currNet - prevNet) / Math.abs(prevNet)) * 100.0;
            long rounded = Math.round(pct);
            if (rounded > 0) {
                positive = true;
                badge = String.format(Locale.getDefault(), "+%d%% vs mes ant.", rounded);
                message = String.format(Locale.getDefault(),
                        "Este mes ahorraste +%d%% más que el mes anterior.", rounded);
            } else if (rounded < 0) {
                positive = false;
                badge = String.format(Locale.getDefault(), "%d%% vs mes ant.", rounded);
                message = String.format(Locale.getDefault(),
                        "Este mes ahorraste %d%% menos que el mes anterior.", rounded);
            } else {
                positive = true;
                badge = "0% vs mes ant.";
                message = "Este mes mantuviste el mismo nivel de ahorro (0%) que el mes anterior.";
            }
        }
        return new SavingsStats(Math.max(0.0, total), currNet, prevNet, pct, positive, badge, message);
    }

    // ==================== EXPORTACIÓN CSV + FILEPROVIDER ====================

    @NonNull
    public static File exportTransactionsToCsv(@NonNull Context context,
                                               @NonNull List<Transaction> transactions) throws IOException {
        File exportsDir = new File(context.getFilesDir(), "exports");
        if (!exportsDir.exists() && !exportsDir.mkdirs()) {
            throw new IOException("No se pudo crear la carpeta de exportación CSV.");
        }
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File csvFile = new File(exportsDir, "cuentas_claras_" + stamp + ".csv");

        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(csvFile), StandardCharsets.UTF_8))) {
            writer.write("ID,Fecha,Tipo,Categoria,Descripcion,Monto,Recurrente,Valoracion,Latitud,Longitud");
            writer.newLine();
            for (Transaction tx : transactions) {
                writer.write(tx.getId()
                        + "," + escapeCsv(formatDateTime(tx.getDateMillis()))
                        + "," + escapeCsv(tx.isExpense() ? "Gasto" : "Ingreso")
                        + "," + escapeCsv(tx.getCategory())
                        + "," + escapeCsv(tx.getDescription())
                        + "," + String.format(Locale.US, "%.2f", tx.getAmount())
                        + "," + (tx.isRecurring() ? "Si" : "No")
                        + "," + String.format(Locale.US, "%.1f", tx.getWorthItRating())
                        + "," + (tx.hasLocation() ? String.format(Locale.US, "%.6f", tx.getLatitude()) : "")
                        + "," + (tx.hasLocation() ? String.format(Locale.US, "%.6f", tx.getLongitude()) : ""));
                writer.newLine();
            }
            writer.flush();
        }
        return csvFile;
    }

    @NonNull
    public static Uri getShareableCsvUri(@NonNull Context context, @NonNull File csvFile) {
        return FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", csvFile);
    }

    private static String escapeCsv(String raw) {
        if (raw == null) return "";
        String escaped = raw.replace("\"", "\"\"");
        return (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n"))
                ? "\"" + escaped + "\"" : escaped;
    }
}
