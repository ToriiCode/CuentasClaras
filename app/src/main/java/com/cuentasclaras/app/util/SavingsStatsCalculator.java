package com.cuentasclaras.app.util;

import androidx.annotation.NonNull;

import com.cuentasclaras.app.data.local.model.SavingsEntry;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Calculador de estadísticas de la Bóveda de Ahorros (Java puro, verificable con JUnit).
 * Compara el ahorro neto del mes actual frente al mes calendario anterior para calcular
 * el porcentaje real de mejora o retroceso (+X% / -X%).
 */
public final class SavingsStatsCalculator {

    private SavingsStatsCalculator() {
    }

    public static class SavingsStats {
        private final double totalVaultBalance;
        private final double currentMonthNet;
        private final double previousMonthNet;
        private final double improvementPercent;
        private final boolean isPositiveOrNeutral;
        private final String badgeText;
        private final String trendMessage;

        public SavingsStats(double totalVaultBalance,
                            double currentMonthNet,
                            double previousMonthNet,
                            double improvementPercent,
                            boolean isPositiveOrNeutral,
                            String badgeText,
                            String trendMessage) {
            this.totalVaultBalance = totalVaultBalance;
            this.currentMonthNet = currentMonthNet;
            this.previousMonthNet = previousMonthNet;
            this.improvementPercent = improvementPercent;
            this.isPositiveOrNeutral = isPositiveOrNeutral;
            this.badgeText = badgeText;
            this.trendMessage = trendMessage;
        }

        public double getTotalVaultBalance() {
            return totalVaultBalance;
        }

        public double getCurrentMonthNet() {
            return currentMonthNet;
        }

        public double getPreviousMonthNet() {
            return previousMonthNet;
        }

        public double getImprovementPercent() {
            return improvementPercent;
        }

        public boolean isPositiveOrNeutral() {
            return isPositiveOrNeutral;
        }

        public String getBadgeText() {
            return badgeText;
        }

        public String getTrendMessage() {
            return trendMessage;
        }
    }

    /**
     * Calcula el saldo total acumulado y la variación porcentual del mes actual respecto al mes anterior.
     */
    @NonNull
    public static SavingsStats calculate(List<SavingsEntry> entries, long referenceNowMillis) {
        Calendar nowCal = Calendar.getInstance();
        nowCal.setTimeInMillis(referenceNowMillis);
        int currYear = nowCal.get(Calendar.YEAR);
        int currMonth = nowCal.get(Calendar.MONTH);

        Calendar prevCal = (Calendar) nowCal.clone();
        prevCal.add(Calendar.MONTH, -1);
        int prevYear = prevCal.get(Calendar.YEAR);
        int prevMonth = prevCal.get(Calendar.MONTH);

        double totalVault = 0.0;
        double currNet = 0.0;
        double prevNet = 0.0;

        Calendar itemCal = Calendar.getInstance();
        if (entries != null) {
            for (SavingsEntry entry : entries) {
                double signedAmount = entry.isDeposit() ? entry.getAmount() : -entry.getAmount();
                totalVault += signedAmount;

                itemCal.setTimeInMillis(entry.getDateMillis());
                int y = itemCal.get(Calendar.YEAR);
                int m = itemCal.get(Calendar.MONTH);

                if (y == currYear && m == currMonth) {
                    currNet += signedAmount;
                } else if (y == prevYear && m == prevMonth) {
                    prevNet += signedAmount;
                }
            }
        }

        double pct;
        String badge;
        String trendMessage;
        boolean positive;

        if (Math.abs(prevNet) < 0.01) {
            if (currNet > 0.0) {
                pct = 100.0;
                positive = true;
                badge = "+100% vs mes ant.";
                trendMessage = "Este mes ahorraste +100% más que el mes anterior (¡excelente comienzo!).";
            } else if (currNet < 0.0) {
                pct = -100.0;
                positive = false;
                badge = "-100% vs mes ant.";
                trendMessage = "Este mes retiraste ahorros por emergencia (-100% vs el mes anterior).";
            } else {
                pct = 0.0;
                positive = true;
                badge = "0% vs mes ant.";
                trendMessage = "Sin variaciones (0%) respecto al mes anterior. ¡Agrega tu primer aporte!";
            }
        } else {
            pct = ((currNet - prevNet) / Math.abs(prevNet)) * 100.0;
            long roundedPct = Math.round(pct);
            if (roundedPct > 0) {
                positive = true;
                badge = String.format(Locale.getDefault(), "+%d%% vs mes ant.", roundedPct);
                trendMessage = String.format(Locale.getDefault(),
                        "Este mes ahorraste +%d%% más que el mes anterior.", roundedPct);
            } else if (roundedPct < 0) {
                positive = false;
                badge = String.format(Locale.getDefault(), "%d%% vs mes ant.", roundedPct);
                trendMessage = String.format(Locale.getDefault(),
                        "Este mes ahorraste %d%% menos que el mes anterior.", roundedPct);
            } else {
                positive = true;
                badge = "0% vs mes ant.";
                trendMessage = "Este mes mantuviste el mismo nivel de ahorro (0%) que el mes anterior.";
            }
        }

        return new SavingsStats(
                Math.max(0.0, totalVault),
                currNet,
                prevNet,
                pct,
                positive,
                badge,
                trendMessage
        );
    }
}
