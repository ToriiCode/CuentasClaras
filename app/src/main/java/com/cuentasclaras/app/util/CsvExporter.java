package com.cuentasclaras.app.util;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;

import com.cuentasclaras.app.data.local.model.Transaction;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Exportador de movimientos financieros a archivo CSV en almacenamiento interno de la app.
 * Diseñado para ejecutarse en segundo plano (ExecutorService) sin bloquear la interfaz.
 */
public final class CsvExporter {

    private CsvExporter() {
    }

    /**
     * Genera el archivo CSV en filesDir/exports/ y retorna el archivo resultante.
     */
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
            // Encabezado CSV
            writer.write("ID,Fecha,Tipo,Categoria,Descripcion,Monto,Recurrente,Valoracion,Latitud,Longitud");
            writer.newLine();

            for (Transaction tx : transactions) {
                String line = tx.getId()
                        + "," + escapeCsv(CurrencyFormatter.formatDateTime(tx.getDateMillis()))
                        + "," + escapeCsv(tx.isExpense() ? "Gasto" : "Ingreso")
                        + "," + escapeCsv(tx.getCategory())
                        + "," + escapeCsv(tx.getDescription())
                        + "," + String.format(Locale.US, "%.2f", tx.getAmount())
                        + "," + (tx.isRecurring() ? "Si" : "No")
                        + "," + String.format(Locale.US, "%.1f", tx.getWorthItRating())
                        + "," + (tx.hasLocation() ? String.format(Locale.US, "%.6f", tx.getLatitude()) : "")
                        + "," + (tx.hasLocation() ? String.format(Locale.US, "%.6f", tx.getLongitude()) : "");
                writer.write(line);
                writer.newLine();
            }
            writer.flush();
        }

        return csvFile;
    }

    /**
     * Obtiene una URI segura mediante FileProvider para compartir el archivo CSV con otras apps.
     */
    @NonNull
    public static Uri getShareableUri(@NonNull Context context, @NonNull File csvFile) {
        String authority = context.getPackageName() + ".fileprovider";
        return FileProvider.getUriForFile(context, authority, csvFile);
    }

    private static String escapeCsv(String raw) {
        if (raw == null) {
            return "";
        }
        String escaped = raw.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }
}
