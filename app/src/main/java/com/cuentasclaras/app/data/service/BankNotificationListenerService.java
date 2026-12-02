package com.cuentasclaras.app.data.service;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import com.cuentasclaras.app.data.local.BankDetectorPreferences;
import com.cuentasclaras.app.data.local.DatabaseHelper;
import com.cuentasclaras.app.data.local.TransactionLocalDao;
import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.util.AppExecutors;
import com.cuentasclaras.app.util.BankNotificationParser;
import com.cuentasclaras.app.util.BankNotificationSimulator;
import com.cuentasclaras.app.util.CurrencyFormatter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Servicio oficial de Android (NotificationListenerService) que lee localmente notificaciones
 * entrantes de apps bancarias/tarjetas (solo cuando el usuario otorga permiso explícito en el sistema)
 * y registra automáticamente el gasto o ingreso en SQLite.
 */
public class BankNotificationListenerService extends NotificationListenerService {

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null) {
            return;
        }

        BankDetectorPreferences prefs = new BankDetectorPreferences(this);
        if (!prefs.isDetectorEnabled()) {
            return;
        }

        String pkg = sbn.getPackageName();
        boolean isDemoFromSelf = getPackageName().equals(pkg)
                && BankNotificationSimulator.DEMO_NOTIFICATION_TAG.equals(sbn.getTag());

        if (!isDemoFromSelf && !BankNotificationParser.isSupportedBankPackage(pkg)) {
            return;
        }

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }

        Bundle extras = sbn.getNotification().extras;
        if (extras == null) {
            return;
        }

        CharSequence titleCs = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textCs = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (textCs == null || textCs.length() == 0) {
            textCs = extras.getCharSequence(Notification.EXTRA_TEXT);
        }

        String title = titleCs != null ? titleCs.toString() : "";
        String body = textCs != null ? textCs.toString() : "";

        BankNotificationParser.ParsedMovement parsed = BankNotificationParser.parse(title, body);
        if (parsed == null) {
            return;
        }

        String dedupeHash = pkg + "|" + title + "|" + body;
        if (prefs.isDuplicateRecent(dedupeHash)) {
            return;
        }

        Transaction autoTx = new Transaction(
                0L,
                user.getUid(),
                parsed.getType(),
                parsed.getAmount(),
                parsed.getCategory(),
                parsed.getDescription(),
                System.currentTimeMillis(),
                false,
                4.0f,
                0.0,
                0.0,
                false
        );

        // Guardamos en SQLite en hilo de disco sin bloquear el servicio de notificaciones
        AppExecutors.getInstance().diskIO().execute(() -> {
            try {
                TransactionLocalDao dao = new TransactionLocalDao(DatabaseHelper.getInstance(this));
                dao.insert(autoTx);
                String sign = autoTx.isExpense() ? "-" : "+";
                String summary = sign + CurrencyFormatter.formatCurrency(autoTx.getAmount())
                        + " · " + autoTx.getDescription();
                prefs.setLastDetectedSummary(summary);
            } catch (Exception ignored) {
                // Protección defensiva para no interrumpir el servicio del sistema
            }
        });
    }
}
