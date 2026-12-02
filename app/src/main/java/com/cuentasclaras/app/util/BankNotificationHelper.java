package com.cuentasclaras.app.util;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.model.Transaction;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Herramienta unificada para el detector local de tarjetas y bancos:
 * 1) Parser local de notificaciones (extrae monto chileno, gasto/ingreso, comercio y categoría).
 * 2) Simulador aleatorio de notificaciones bancarias de bancos chilenos para pruebas/defensa.
 */
public final class BankNotificationHelper {

    public static final String DEMO_CHANNEL_ID = "cuentas_claras_bank_demo";
    public static final String DEMO_NOTIFICATION_TAG = "SIMULATED_BANK_TX";

    private static final List<String> KNOWN_BANK_PREFIXES = Arrays.asList(
            "cl.bancoestado", "com.bancoestado", "cl.santander", "com.santander",
            "cl.bancochile", "cl.bci", "com.bci", "cl.mach",
            "cl.bancofalabella", "com.falabella", "cl.scotiabank", "cl.itau",
            "cl.bice", "cl.consorcio", "cl.tenpo", "com.tenpo",
            "com.mercadopago", "com.google.android.apps.walletnfcrel",
            "cl.copec", "com.prex", "com.revolut"
    );

    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?:clp\\s*\\$?|\\$)\\s*([0-9]{1,3}(?:\\.[0-9]{3})+|[0-9]+(?:,[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MERCHANT_PATTERN = Pattern.compile(
            "\\b(?:en|de|a)\\s+([A-ZÁÉÍÓÚÑ0-9][A-Za-zÁÉÍÓÚÑáéíóúñ0-9\\s.&'-]{2,32})",
            Pattern.CASE_INSENSITIVE
    );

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

    private BankNotificationHelper() {
    }

    public static class ParsedMovement {
        private final String type, category, description, sourceBank;
        private final double amount;

        public ParsedMovement(String type, double amount, String category,
                              String description, String sourceBank) {
            this.type = type;
            this.amount = amount;
            this.category = category;
            this.description = description;
            this.sourceBank = sourceBank;
        }

        public String getType() { return type; }
        public double getAmount() { return amount; }
        public String getCategory() { return category; }
        public String getDescription() { return description; }
        public String getSourceBank() { return sourceBank; }
    }

    public static class SimulatedNotification {
        private final String title, body;

        public SimulatedNotification(String title, String body) {
            this.title = title;
            this.body = body;
        }

        public String getTitle() { return title; }
        public String getBody() { return body; }
    }

    public static boolean isSupportedBankPackage(@Nullable String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return false;
        String lower = packageName.toLowerCase(Locale.ROOT);
        for (String prefix : KNOWN_BANK_PREFIXES) {
            if (lower.startsWith(prefix)) return true;
        }
        return false;
    }

    @Nullable
    public static ParsedMovement parse(@Nullable String title, @Nullable String body) {
        String safeTitle = title != null ? title.trim() : "";
        String safeBody = body != null ? body.trim() : "";
        String combined = (safeTitle + " " + safeBody).trim();
        if (combined.isEmpty()) return null;

        String lower = combined.toLowerCase(Locale.ROOT);
        boolean isIncome = containsAny(lower, "recibiste", "te transfirieron", "te transfirió",
                "te transfirio", "abono", "abonado", "depósito", "deposito",
                "transferencia recibida", "reembolso", "devolución", "devolucion", "acreditado");
        boolean isExpense = containsAny(lower, "compra", "compraste", "pago", "pagaste", "cargo",
                "giro", "débito", "debito", "crédito", "credito", "tarjeta",
                "retiro", "consumo", "transferiste", "enviaste", "transferencia realizada");
        if (!isIncome && !isExpense) return null;

        double amount = extractAmount(combined);
        if (amount <= 0.0 || amount > InputValidator.MAX_ALLOWED_AMOUNT) return null;

        String type = isIncome ? Transaction.TYPE_INCOME : Transaction.TYPE_EXPENSE;
        String sourceBank = safeTitle.isEmpty() ? "Tarjeta / Banco" : safeTitle;
        String merchant = extractMerchant(safeBody);
        String category = inferCategory(type, lower);
        String desc = (merchant != null && !merchant.isEmpty())
                ? (isIncome ? "Abono " : "Compra ") + merchant + " (" + sourceBank + ")"
                : (isIncome ? "Ingreso automático" : "Movimiento tarjeta") + " (" + sourceBank + ")";
        return new ParsedMovement(type, amount, category, desc, sourceBank);
    }

    @NonNull
    public static SimulatedNotification generateRandomDemo() {
        int index;
        do {
            index = RANDOM.nextInt(TEMPLATES.length);
        } while (index == lastTemplateIndex && TEMPLATES.length > 1);
        lastTemplateIndex = index;

        String[] tpl = TEMPLATES[index];
        int min = Integer.parseInt(tpl[2]), max = Integer.parseInt(tpl[3]);
        int steps = Math.max(1, (max - min) / 100);
        int amount = min + (RANDOM.nextInt(steps + 1) * 100);

        NumberFormat nf = NumberFormat.getNumberInstance(new Locale("es", "CL"));
        nf.setMaximumFractionDigits(0);
        return new SimulatedNotification(tpl[0], String.format(Locale.getDefault(), tpl[1], nf.format(amount)));
    }

    public static boolean postSystemDemoNotification(@NonNull Context context,
                                                     @NonNull SimulatedNotification demo) {
        try {
            NotificationManager mgr = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (mgr == null) return false;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        DEMO_CHANNEL_ID, "Simulación de alertas bancarias", NotificationManager.IMPORTANCE_HIGH);
                mgr.createNotificationChannel(ch);
            }
            NotificationCompat.Builder b = new NotificationCompat.Builder(context, DEMO_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_wallet_logo)
                    .setContentTitle(demo.getTitle())
                    .setContentText(demo.getBody())
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(demo.getBody()))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true);
            mgr.notify(DEMO_NOTIFICATION_TAG, 4000 + RANDOM.nextInt(5000), b.build());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static double extractAmount(String text) {
        Matcher m = AMOUNT_PATTERN.matcher(text);
        if (!m.find() || m.group(1) == null) return -1.0;
        try {
            return Double.parseDouble(m.group(1).replace(".", "").replace(",", "."));
        } catch (NumberFormatException e) {
            return -1.0;
        }
    }

    @Nullable
    private static String extractMerchant(String body) {
        Matcher m = MERCHANT_PATTERN.matcher(body);
        while (m.find()) {
            String cand = m.group(1);
            if (cand == null) continue;
            cand = cand.trim().replaceAll("(?i)\\s+(con|por|el|tarjeta|cuenta|cuentarut|débito|crédito).*$", "").trim();
            if (cand.length() >= 2 && !cand.matches("(?i)(tu|su|la|el|cuenta|tarjeta|cuentarut|banco)")) {
                return cand;
            }
        }
        return null;
    }

    private static String inferCategory(String type, String lower) {
        if (Transaction.TYPE_INCOME.equals(type)) return "Salario / Ingreso";
        if (containsAny(lower, "lider", "jumbo", "unimarc", "santa isabel", "tottus",
                "starbucks", "mcdonald", "burger", "rappi", "pedidosya", "restaurante", "cafe", "café"))
            return "Alimentación";
        if (containsAny(lower, "uber", "cabify", "didi", "metro", "bip", "copec", "shell", "bencina"))
            return "Transporte";
        if (containsAny(lower, "farmacia", "ahumada", "cruz verde", "salcobrand", "clinica", "clínica"))
            return "Salud";
        if (containsAny(lower, "cinemark", "cineplanet", "netflix", "spotify", "steam", "hoyts"))
            return "Ocio";
        if (containsAny(lower, "enel", "aguas andinas", "metrogas", "entel", "movistar", "wom", "vtr"))
            return "Vivienda";
        if (containsAny(lower, "universidad", "instituto", "santo tomas", "libreria", "udemy"))
            return "Educación";
        return "Otros";
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) if (haystack.contains(n)) return true;
        return false;
    }
}
