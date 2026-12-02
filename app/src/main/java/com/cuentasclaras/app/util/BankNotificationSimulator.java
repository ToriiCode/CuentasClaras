package com.cuentasclaras.app.util;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.cuentasclaras.app.R;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Random;

/**
 * Generador aleatorio de notificaciones bancarias realistas de bancos y tarjetas en Chile
 * para probar el detector automático y demostrarlo en vivo durante la evaluación.
 */
public final class BankNotificationSimulator {

    public static final String DEMO_CHANNEL_ID = "cuentas_claras_bank_demo";
    public static final String DEMO_NOTIFICATION_TAG = "SIMULATED_BANK_TX";

    private static final Random RANDOM = new Random();
    private static int lastTemplateIndex = -1;

    private static final String[][] TEMPLATES = new String[][]{
            {"BancoEstado", "Compra aprobada con CuentaRUT por $%s en LIDER EXPRESS", "3500", "28900"},
            {"Santander Chile", "Cargo con tarjeta débito por $%s en UBER TRIP", "2500", "12400"},
            {"MACH", "Pagaste $%s en FARMACIAS AHUMADA con tu tarjeta MACH", "4990", "24500"},
            {"Tenpo", "Recibiste una transferencia de $%s de Camila Rojas", "10000", "65000"},
            {"Banco de Chile", "Compra aprobada tarjeta crédito por $%s en CINEMARK", "6800", "22900"},
            {"Banco Falabella", "Compra aprobada CMR por $%s en JUMBO", "9500", "45000"},
            {"Mercado Pago", "Te transfirieron $%s de Diego Morales", "8000", "50000"},
            {"BCI", "Pago con tarjeta por $%s en STARBUCKS COFFEE", "3800", "9500"},
            {"Google Wallet", "Pago sin contacto por $%s en METRO DE SANTIAGO", "800", "5000"},
            {"BancoEstado", "Pago automático por $%s en ENEL DISTRIBUCION", "18000", "49000"},
            {"Santander Chile", "Compra aprobada por $%s en COPEC ESTACION", "12000", "38000"},
            {"Tenpo", "Recibiste un reembolso de $%s de PEDIDOSYA", "4500", "16900"}
    };

    private BankNotificationSimulator() {
    }

    public static class SimulatedNotification {
        private final String title;
        private final String body;

        public SimulatedNotification(String title, String body) {
            this.title = title;
            this.body = body;
        }

        public String getTitle() {
            return title;
        }

        public String getBody() {
            return body;
        }
    }

    /**
     * Genera una notificación bancaria aleatoria (sin repetir inmediatamente la anterior)
     * con monto aleatorio redondeado a múltiplos de $100 para mayor realismo.
     */
    @NonNull
    public static SimulatedNotification generateRandom() {
        int index;
        do {
            index = RANDOM.nextInt(TEMPLATES.length);
        } while (index == lastTemplateIndex && TEMPLATES.length > 1);
        lastTemplateIndex = index;

        String[] tpl = TEMPLATES[index];
        int min = Integer.parseInt(tpl[2]);
        int max = Integer.parseInt(tpl[3]);
        int steps = Math.max(1, (max - min) / 100);
        int randomAmount = min + (RANDOM.nextInt(steps + 1) * 100);

        NumberFormat nf = NumberFormat.getNumberInstance(new Locale("es", "CL"));
        nf.setMaximumFractionDigits(0);
        String formattedAmount = nf.format(randomAmount);

        String title = tpl[0];
        String body = String.format(Locale.getDefault(), tpl[1], formattedAmount);
        return new SimulatedNotification(title, body);
    }

    /**
     * Emite una notificación real del sistema Android para probar el flujo completo de
     * NotificationListenerService de extremo a extremo.
     */
    public static boolean postSystemNotification(@NonNull Context context,
                                                 @NonNull SimulatedNotification demo) {
        try {
            NotificationManager manager =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager == null) {
                return false;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel channel = new NotificationChannel(
                        DEMO_CHANNEL_ID,
                        "Simulación de alertas bancarias",
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription("Notificaciones de prueba para demostrar la detección automática.");
                manager.createNotificationChannel(channel);
            }

            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, DEMO_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_wallet_logo)
                    .setContentTitle(demo.getTitle())
                    .setContentText(demo.getBody())
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(demo.getBody()))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true);

            int notifId = 4000 + RANDOM.nextInt(5000);
            manager.notify(DEMO_NOTIFICATION_TAG, notifId, builder.build());
            return true;
        } catch (SecurityException se) {
            return false;
        } catch (Exception e) {
            return false;
        }
    }
}
