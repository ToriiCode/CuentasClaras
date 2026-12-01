package com.cuentasclaras.app.util;

import androidx.annotation.NonNull;

import com.cuentasclaras.app.data.local.model.Transaction;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Calculador de estadísticas y resumen financiero mensual.
 * Diseñado en Java puro para ejecutarse en segundo plano mediante ExecutorService
 * y verificarse mediante pruebas unitarias JUnit.
 */
public final class MonthlySummaryCalculator {

    private MonthlySummaryCalculator() {
    }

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

        public String getCategory() {
            return category;
        }

        public int getCount() {
            return count;
        }

        public double getTotalAmount() {
            return totalAmount;
        }

        public double getPercentage() {
            return percentage;
        }
    }

    public static class MonthlySummary {
        private final double totalIncome;
        private final double totalExpense;
        private final double netBalance;
        private final int transactionCount;
        private final int recurringCount;
        private final double averageExpenseRating;
        private final String topExpenseCategory;
        private final Map<String, CategoryBreakdown> expensesByCategory;

        public MonthlySummary(double totalIncome,
                              double totalExpense,
                              double netBalance,
                              int transactionCount,
                              int recurringCount,
                              double averageExpenseRating,
                              String topExpenseCategory,
                              Map<String, CategoryBreakdown> expensesByCategory) {
            this.totalIncome = totalIncome;
            this.totalExpense = totalExpense;
            this.netBalance = netBalance;
            this.transactionCount = transactionCount;
            this.recurringCount = recurringCount;
            this.averageExpenseRating = averageExpenseRating;
            this.topExpenseCategory = topExpenseCategory;
            this.expensesByCategory = Collections.unmodifiableMap(expensesByCategory);
        }

        public double getTotalIncome() {
            return totalIncome;
        }

        public double getTotalExpense() {
            return totalExpense;
        }

        public double getNetBalance() {
            return netBalance;
        }

        public int getTransactionCount() {
            return transactionCount;
        }

        public int getRecurringCount() {
            return recurringCount;
        }

        public double getAverageExpenseRating() {
            return averageExpenseRating;
        }

        public String getTopExpenseCategory() {
            return topExpenseCategory;
        }

        public Map<String, CategoryBreakdown> getExpensesByCategory() {
            return expensesByCategory;
        }

        /**
         * Genera un reporte legible para compartir mediante Intent implícito ACTION_SEND.
         */
        @NonNull
        public String toShareableText(String monthKey) {
            StringBuilder sb = new StringBuilder();
            sb.append("Resumen Cuentas Claras (").append(monthKey).append(")\n");
            sb.append("------------------------------\n");
            sb.append("• Ingresos: ").append(CurrencyFormatter.formatCurrency(totalIncome)).append("\n");
            sb.append("• Gastos: ").append(CurrencyFormatter.formatCurrency(totalExpense)).append("\n");
            sb.append("• Saldo neto: ").append(CurrencyFormatter.formatCurrency(netBalance)).append("\n");
            sb.append("• Movimientos: ").append(transactionCount)
                    .append(" (Recurrentes: ").append(recurringCount).append(")\n");
            sb.append(String.format(Locale.getDefault(),
                    "• Valoración promedio gastos: %.1f / 5.0 ★\n", averageExpenseRating));
            sb.append("• Mayor gasto en: ").append(topExpenseCategory).append("\n");

            if (!expensesByCategory.isEmpty()) {
                sb.append("\nDesglose por categoría:\n");
                for (CategoryBreakdown cb : expensesByCategory.values()) {
                    sb.append(String.format(Locale.getDefault(),
                            "- %s: %s (%.0f%%)\n",
                            cb.getCategory(),
                            CurrencyFormatter.formatCurrency(cb.getTotalAmount()),
                            cb.getPercentage()));
                }
            }
            return sb.toString();
        }
    }

    /**
     * Procesa la lista de movimientos y calcula totales, promedios y desglose por categoría.
     */
    @NonNull
    public static MonthlySummary calculate(List<Transaction> transactions) {
        if (transactions == null || transactions.isEmpty()) {
            return new MonthlySummary(0, 0, 0, 0, 0, 0, "Sin gastos", new LinkedHashMap<>());
        }

        double income = 0.0;
        double expense = 0.0;
        int recurringCount = 0;
        int expenseCount = 0;
        double ratingSum = 0.0;

        Map<String, double[]> rawCatMap = new LinkedHashMap<>();

        for (Transaction tx : transactions) {
            if (tx.isRecurring()) {
                recurringCount++;
            }
            if (tx.isExpense()) {
                expense += tx.getAmount();
                expenseCount++;
                ratingSum += tx.getWorthItRating();

                String cat = tx.getCategory() != null ? tx.getCategory() : "Otros";
                double[] acc = rawCatMap.get(cat);
                if (acc == null) {
                    acc = new double[]{0.0, 0.0};
                    rawCatMap.put(cat, acc);
                }
                acc[0] += 1;
                acc[1] += tx.getAmount();
            } else {
                income += tx.getAmount();
            }
        }

        Map<String, CategoryBreakdown> breakdown = new LinkedHashMap<>();
        String topCategory = "Sin gastos";
        double topAmount = -1.0;

        for (Map.Entry<String, double[]> entry : rawCatMap.entrySet()) {
            String cat = entry.getKey();
            int count = (int) entry.getValue()[0];
            double total = entry.getValue()[1];
            double pct = expense > 0.0 ? (total / expense) * 100.0 : 0.0;
            breakdown.put(cat, new CategoryBreakdown(cat, count, total, pct));
            if (total > topAmount) {
                topAmount = total;
                topCategory = cat;
            }
        }

        double avgRating = expenseCount > 0 ? (ratingSum / expenseCount) : 0.0;
        return new MonthlySummary(
                income,
                expense,
                income - expense,
                transactions.size(),
                recurringCount,
                avgRating,
                topCategory,
                breakdown
        );
    }
}
