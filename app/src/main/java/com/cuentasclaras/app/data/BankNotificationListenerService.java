package com.cuentasclaras.app.data;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import com.cuentasclaras.app.model.Transaction;
import com.cuentasclaras.app.util.BankNotificationHelper;
import com.cuentasclaras.app.util.FinanceUtils;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Servicio oficial de Android (NotificationListenerService) en modo solo lectura local.
 * Captura notificaciones de bancos/tarjetas autorizadas y guarda el movimiento en SQLite.
 */
public class BankNotificationListenerService extends NotificationListenerService {

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null) return;

        AppPreferences prefs = new AppPreferences(this);
        if (!prefs.isBankDetectorEnabled()) return;

        String pkg = sbn.getPackageName();
        boolean isDemo = getPackageName().equals(pkg)
                && BankNotificationHelper.DEMO_NOTIFICATION_TAG.equals(sbn.getTag());
        if (!isDemo && !BankNotificationHelper.isSupportedBankPackage(pkg)) return;

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        Bundle extras = sbn.getNotification().extras;
        if (extras == null) return;

        CharSequence titleCs = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textCs = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (textCs == null || textCs.length() == 0) {
            textCs = extras.getCharSequence(Notification.EXTRA_TEXT);
        }

        String title = titleCs != null ? titleCs.toString() : "";
        String body = textCs != null ? textCs.toString() : "";

        BankNotificationHelper.ParsedMovement parsed = BankNotificationHelper.parse(title, body);
        if (parsed == null) return;

        if (prefs.isDuplicateRecentNotification(pkg + "|" + title + "|" + body)) return;

        Transaction autoTx = new Transaction(
                0L, user.getUid(), parsed.getType(), parsed.getAmount(), parsed.getCategory(),
                parsed.getDescription(), System.currentTimeMillis(), false, 4.0f, 0.0, 0.0, false);

        AppExecutors.getInstance().diskIO().execute(() -> {
            try {
                DatabaseHelper.getInstance(this).insertTransaction(autoTx);
                String sign = autoTx.isExpense() ? "-" : "+";
                prefs.setLastDetectedBankSummary(
                        sign + FinanceUtils.formatCurrency(autoTx.getAmount()) + " · " + autoTx.getDescription());
            } catch (Exception ignored) {
            }
        });
    }
}
