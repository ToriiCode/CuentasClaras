package com.cuentasclaras.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.util.MonthlySummaryCalculator;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/**
 * Pruebas unitarias del calculador de resumen mensual ejecutado en ExecutorService.
 */
public class MonthlySummaryCalculatorTest {

    @Test
    public void calculate_resumeIngresosGastosSaldoYCategoriasCorrectamente() {
        List<Transaction> list = Arrays.asList(
                new Transaction(1, "uid1", Transaction.TYPE_INCOME, 500000, "Salario / Ingreso",
                        "Sueldo mensual", 1700000000000L, true, 5f, 0, 0, false),
                new Transaction(2, "uid1", Transaction.TYPE_EXPENSE, 80000, "Alimentación",
                        "Supermercado", 1700000001000L, false, 5f, -33.44, -70.66, true),
                new Transaction(3, "uid1", Transaction.TYPE_EXPENSE, 20000, "Transporte",
                        "Tarjeta Bip!", 1700000002000L, true, 3f, -33.45, -70.65, true)
        );

        MonthlySummaryCalculator.MonthlySummary summary = MonthlySummaryCalculator.calculate(list);

        assertEquals(500000.0, summary.getTotalIncome(), 0.01);
        assertEquals(100000.0, summary.getTotalExpense(), 0.01);
        assertEquals(400000.0, summary.getNetBalance(), 0.01);
        assertEquals(3, summary.getTransactionCount());
        assertEquals(2, summary.getRecurringCount());
        assertEquals(4.0, summary.getAverageExpenseRating(), 0.01);
        assertEquals("Alimentación", summary.getTopExpenseCategory());
        assertEquals(80.0, summary.getExpensesByCategory().get("Alimentación").getPercentage(), 0.01);

        String text = summary.toShareableText("2026-12");
        assertTrue(text.contains("Resumen Cuentas Claras (2026-12)"));
        assertTrue(text.contains("Alimentación"));
    }
}
