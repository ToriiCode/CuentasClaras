package com.cuentasclaras.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.util.BankNotificationParser;

import org.junit.Test;

/**
 * Pruebas unitarias del parser local de notificaciones bancarias (solo lectura).
 */
public class BankNotificationParserTest {

    @Test
    public void compraBancoEstado_extraeGastoMontoCategoriaYComercio() {
        BankNotificationParser.ParsedMovement result = BankNotificationParser.parse(
                "BancoEstado",
                "Compra aprobada con CuentaRUT por $12.990 en LIDER EXPRESS"
        );
        assertNotNull(result);
        assertEquals(Transaction.TYPE_EXPENSE, result.getType());
        assertEquals(12990.0, result.getAmount(), 0.01);
        assertEquals("Alimentación", result.getCategory());
        assertTrue(result.getDescription().contains("LIDER EXPRESS"));
    }

    @Test
    public void abonoTenpo_detectaIngresoCorrectamente() {
        BankNotificationParser.ParsedMovement result = BankNotificationParser.parse(
                "Tenpo",
                "Recibiste una transferencia de $1.250.000 de Camila Rojas"
        );
        assertNotNull(result);
        assertEquals(Transaction.TYPE_INCOME, result.getType());
        assertEquals(1250000.0, result.getAmount(), 0.01);
        assertEquals("Salario / Ingreso", result.getCategory());
    }

    @Test
    public void notificacionNoFinanciera_retornaNull() {
        assertNull(BankNotificationParser.parse("WhatsApp", "Hola, nos vemos a las 5?"));
        assertNull(BankNotificationParser.parse("BancoEstado", "Actualiza tu app para novedades"));
    }

    @Test
    public void paquetesBancosChilenos_reconocidosEnListaBlanca() {
        assertTrue(BankNotificationParser.isSupportedBankPackage("cl.bancoestado.app"));
        assertTrue(BankNotificationParser.isSupportedBankPackage("cl.santander.app"));
        assertTrue(BankNotificationParser.isSupportedBankPackage("cl.mach.app"));
        assertTrue(BankNotificationParser.isSupportedBankPackage("com.mercadopago.wallet"));
        assertFalse(BankNotificationParser.isSupportedBankPackage("com.whatsapp"));
    }
}
