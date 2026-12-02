package com.cuentasclaras.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.cuentasclaras.app.model.Transaction;
import com.cuentasclaras.app.util.BankNotificationHelper;

import org.junit.Test;

/**
 * Pruebas unitarias del parser local de notificaciones bancarias (BankNotificationHelper).
 */
public class BankNotificationParserTest {

    @Test
    public void compraBancoEstado_extraeGastoMontoCategoriaYComercio() {
        BankNotificationHelper.ParsedMovement result = BankNotificationHelper.parse(
                "BancoEstado", "Compra aprobada con CuentaRUT por $12.990 en LIDER EXPRESS");
        assertNotNull(result);
        assertEquals(Transaction.TYPE_EXPENSE, result.getType());
        assertEquals(12990.0, result.getAmount(), 0.01);
        assertEquals("Alimentación", result.getCategory());
        assertTrue(result.getDescription().contains("LIDER EXPRESS"));
    }

    @Test
    public void abonoTenpo_detectaIngresoCorrectamente() {
        BankNotificationHelper.ParsedMovement result = BankNotificationHelper.parse(
                "Tenpo", "Recibiste una transferencia de $1.250.000 de Camila Rojas");
        assertNotNull(result);
        assertEquals(Transaction.TYPE_INCOME, result.getType());
        assertEquals(1250000.0, result.getAmount(), 0.01);
        assertEquals("Salario / Ingreso", result.getCategory());
    }

    @Test
    public void notificacionNoFinanciera_retornaNull() {
        assertNull(BankNotificationHelper.parse("WhatsApp", "Hola, nos vemos a las 5?"));
        assertNull(BankNotificationHelper.parse("BancoEstado", "Actualiza tu app para novedades"));
    }

    @Test
    public void paquetesBancosChilenos_reconocidosEnListaBlanca() {
        assertTrue(BankNotificationHelper.isSupportedBankPackage("cl.bancoestado.app"));
        assertTrue(BankNotificationHelper.isSupportedBankPackage("cl.santander.app"));
        assertTrue(BankNotificationHelper.isSupportedBankPackage("cl.mach.app"));
        assertTrue(BankNotificationHelper.isSupportedBankPackage("com.mercadopago.wallet"));
        assertFalse(BankNotificationHelper.isSupportedBankPackage("com.whatsapp"));
    }
}
