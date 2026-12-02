package com.cuentasclaras.app.util;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.cuentasclaras.app.data.local.model.Transaction;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parser 100% local (Java puro) para extraer movimientos financieros desde notificaciones
 * de bancos y billeteras digitales chilenas/internacionales (solo lectura).
 */
public final class BankNotificationParser {

    // Prefijos de paquetes autorizados de bancos y billeteras (lista blanca)
    private static final List<String> KNOWN_BANK_PREFIXES = Arrays.asList(
            "cl.bancoestado",
            "com.bancoestado",
            "cl.santander",
            "com.santander",
            "cl.bancochile",
            "cl.bci",
            "com.bci",
            "cl.mach",
            "cl.bancofalabella",
            "com.falabella",
            "cl.scotiabank",
            "cl.itau",
            "cl.bice",
            "cl.consorcio",
            "cl.tenpo",
            "com.tenpo",
            "com.mercadopago",
            "com.google.android.apps.walletnfcrel",
            "cl.copec",
            "com.prex",
            "com.revolut"
    );

    // Captura montos en formato chileno ($12.990, CLP 1.250.000, $ 4.500, por $8990)
    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?:clp\\s*\\$?|\\$)\\s*([0-9]{1,3}(?:\\.[0-9]{3})+|[0-9]+(?:,[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
    );

    // Captura comercio o remitente tras "en <COMERCIO>" o "de <REMITENTE>"
    private static final Pattern MERCHANT_PATTERN = Pattern.compile(
            "\\b(?:en|de|a)\\s+([A-ZÁÉÍÓÚÑ0-9][A-Za-zÁÉÍÓÚÑáéíóúñ0-9\\s.&'-]{2,32})",
            Pattern.CASE_INSENSITIVE
    );

    private BankNotificationParser() {
    }

    public static class ParsedMovement {
        private final String type;
        private final double amount;
        private final String category;
        private final String description;
        private final String sourceBank;

        public ParsedMovement(String type, double amount, String category,
                              String description, String sourceBank) {
            this.type = type;
            this.amount = amount;
            this.category = category;
            this.description = description;
            this.sourceBank = sourceBank;
        }

        public String getType() {
            return type;
        }

        public double getAmount() {
            return amount;
        }

        public String getCategory() {
            return category;
        }

        public String getDescription() {
            return description;
        }

        public String getSourceBank() {
            return sourceBank;
        }
    }

    /**
     * Verifica si el paquete emisor corresponde a un banco o billetera autorizada.
     */
    public static boolean isSupportedBankPackage(@Nullable String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) {
            return false;
        }
        String lower = packageName.toLowerCase(Locale.ROOT);
        for (String prefix : KNOWN_BANK_PREFIXES) {
            if (lower.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Analiza el título y texto de una notificación bancaria y retorna un movimiento estructurado,
     * o null si la notificación no corresponde a una transacción monetaria.
     */
    @Nullable
    public static ParsedMovement parse(@Nullable String title, @Nullable String body) {
        String safeTitle = title != null ? title.trim() : "";
        String safeBody = body != null ? body.trim() : "";
        String combined = (safeTitle + " " + safeBody).trim();
        if (combined.isEmpty()) {
            return null;
        }

        String lower = combined.toLowerCase(Locale.ROOT);

        // 1. Determinar si es ingreso o gasto según palabras clave financieras
        boolean isIncome = containsAny(lower,
                "recibiste", "te transfirieron", "te transfirió", "te transfirio",
                "abono", "abonado", "depósito", "deposito",
                "transferencia recibida", "reembolso", "devolución", "devolucion", "acreditado");

        boolean isExpense = containsAny(lower,
                "compra", "compraste", "pago", "pagaste", "cargo", "giro",
                "débito", "debito", "crédito", "credito", "tarjeta",
                "retiro", "consumo", "transferiste", "enviaste", "transferencia realizada");

        if (!isIncome && !isExpense) {
            return null;
        }

        // 2. Extraer monto numérico positivo
        double amount = extractAmount(combined);
        if (amount <= 0.0 || amount > InputValidator.MAX_ALLOWED_AMOUNT) {
            return null;
        }

        // Si aparecen ambas (ej. "Recibiste devolución en tarjeta"), priorizamos ingreso
        String type = isIncome ? Transaction.TYPE_INCOME : Transaction.TYPE_EXPENSE;

        // 3. Extraer comercio / origen e inferir categoría
        String sourceBank = safeTitle.isEmpty() ? "Tarjeta / Banco" : safeTitle;
        String merchant = extractMerchant(safeBody);
        String category = inferCategory(type, lower);

        String description;
        if (merchant != null && !merchant.isEmpty()) {
            description = (isIncome ? "Abono " : "Compra ") + merchant + " (" + sourceBank + ")";
        } else {
            description = (isIncome ? "Ingreso automático" : "Movimiento tarjeta") + " (" + sourceBank + ")";
        }

        return new ParsedMovement(type, amount, category, description, sourceBank);
    }

    private static double extractAmount(String text) {
        Matcher matcher = AMOUNT_PATTERN.matcher(text);
        if (!matcher.find()) {
            return -1.0;
        }
        String raw = matcher.group(1);
        if (raw == null) {
            return -1.0;
        }
        try {
            // En Chile el punto separa miles (ej. 12.990 o 1.250.000) y la coma separa decimales
            String normalized = raw.replace(".", "").replace(",", ".");
            return Double.parseDouble(normalized);
        } catch (NumberFormatException e) {
            return -1.0;
        }
    }

    @Nullable
    private static String extractMerchant(String body) {
        if (body == null || body.isEmpty()) {
            return null;
        }
        Matcher matcher = MERCHANT_PATTERN.matcher(body);
        while (matcher.find()) {
            String candidate = matcher.group(1);
            if (candidate == null) {
                continue;
            }
            candidate = candidate.trim();
            // Recortar frases finales típicas ("con tu tarjeta", "por $...", "el 01/12")
            candidate = candidate.replaceAll("(?i)\\s+(con|por|el|tarjeta|cuenta|cuentarut|débito|crédito).*$", "").trim();
            if (candidate.length() >= 2
                    && !candidate.matches("(?i)(tu|su|la|el|cuenta|tarjeta|cuentarut|banco)")) {
                return candidate;
            }
        }
        return null;
    }

    private static String inferCategory(String type, String lowerText) {
        if (Transaction.TYPE_INCOME.equals(type)) {
            return "Salario / Ingreso";
        }
        if (containsAny(lowerText, "lider", "jumbo", "unimarc", "santa isabel", "tottus",
                "starbucks", "mcdonald", "burger", "rappi", "pedidosya", "uber eats", "restaurante", "cafe", "café")) {
            return "Alimentación";
        }
        if (containsAny(lowerText, "uber", "cabify", "didi", "metro", "bip", "copec", "shell", "petrobras", "bencina", "peaje")) {
            return "Transporte";
        }
        if (containsAny(lowerText, "farmacia", "ahumada", "cruz verde", "salcobrand", "clinica", "clínica", "integramedica")) {
            return "Salud";
        }
        if (containsAny(lowerText, "cinemark", "cineplanet", "netflix", "spotify", "steam", "playstation", "xbox", "hoyts")) {
            return "Ocio";
        }
        if (containsAny(lowerText, "enel", "aguas andinas", "metrogas", "entel", "movistar", "wom", "vtr", "arriendo")) {
            return "Vivienda";
        }
        if (containsAny(lowerText, "universidad", "instituto", "santo tomas", "libreria", "librería", "udemy", "coursera")) {
            return "Educación";
        }
        return "Otros";
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
