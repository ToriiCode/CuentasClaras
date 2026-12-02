package com.cuentasclaras.app.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.annotation.Nullable;

import com.cuentasclaras.app.model.SavingsEntry;
import com.cuentasclaras.app.model.Transaction;
import com.cuentasclaras.app.model.UserProfile;

import java.util.ArrayList;
import java.util.List;

/**
 * Base de datos local SQLite (SQLiteOpenHelper) con CRUD completo y 100% offline para:
 * 1) Movimientos financieros (gastos e ingresos con rating, recurrente y GPS).
 * 2) Perfil local del usuario (incluyendo ruta interna de la foto circular).
 * 3) Bóveda de ahorros (aportes y retiros por emergencia).
 *
 * Todas las consultas usan ContentValues y parámetros enlazados (?) para prevenir SQL Injection.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "cuentas_claras.db";
    public static final int DATABASE_VERSION = 2;

    // Tabla 1: Movimientos
    private static final String TABLE_TRANSACTIONS = "transactions";
    private static final String COL_TX_ID = "id";
    private static final String COL_TX_USER_ID = "user_id";
    private static final String COL_TX_TYPE = "type";
    private static final String COL_TX_AMOUNT = "amount";
    private static final String COL_TX_CATEGORY = "category";
    private static final String COL_TX_DESCRIPTION = "description";
    private static final String COL_TX_DATE_MILLIS = "date_millis";
    private static final String COL_TX_RECURRING = "is_recurring";
    private static final String COL_TX_RATING = "worth_it_rating";
    private static final String COL_TX_LAT = "latitude";
    private static final String COL_TX_LNG = "longitude";
    private static final String COL_TX_HAS_LOC = "has_location";

    // Tabla 2: Perfil local
    private static final String TABLE_USER_PROFILE = "user_profile";
    private static final String COL_PROF_USER_ID = "user_id";
    private static final String COL_PROF_NAME = "display_name";
    private static final String COL_PROF_EMAIL = "email";
    private static final String COL_PROF_PHOTO_PATH = "photo_path";
    private static final String COL_PROF_CURRENCY = "currency_code";
    private static final String COL_PROF_UPDATED_AT = "updated_at";

    // Tabla 3: Bóveda de ahorros
    private static final String TABLE_SAVINGS = "savings_entries";
    private static final String COL_SAV_ID = "id";
    private static final String COL_SAV_USER_ID = "user_id";
    private static final String COL_SAV_TYPE = "entry_type";
    private static final String COL_SAV_AMOUNT = "amount";
    private static final String COL_SAV_NOTE = "note";
    private static final String COL_SAV_DATE_MILLIS = "date_millis";

    private static volatile DatabaseHelper instance;

    private DatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    public static DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            synchronized (DatabaseHelper.class) {
                if (instance == null) {
                    instance = new DatabaseHelper(context);
                }
            }
        }
        return instance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_TRANSACTIONS + " ("
                + COL_TX_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_TX_USER_ID + " TEXT NOT NULL, "
                + COL_TX_TYPE + " TEXT NOT NULL, "
                + COL_TX_AMOUNT + " REAL NOT NULL, "
                + COL_TX_CATEGORY + " TEXT NOT NULL, "
                + COL_TX_DESCRIPTION + " TEXT NOT NULL, "
                + COL_TX_DATE_MILLIS + " INTEGER NOT NULL, "
                + COL_TX_RECURRING + " INTEGER NOT NULL DEFAULT 0, "
                + COL_TX_RATING + " REAL NOT NULL DEFAULT 3.0, "
                + COL_TX_LAT + " REAL NOT NULL DEFAULT 0.0, "
                + COL_TX_LNG + " REAL NOT NULL DEFAULT 0.0, "
                + COL_TX_HAS_LOC + " INTEGER NOT NULL DEFAULT 0)");

        db.execSQL("CREATE INDEX idx_tx_user_date ON " + TABLE_TRANSACTIONS
                + " (" + COL_TX_USER_ID + ", " + COL_TX_DATE_MILLIS + " DESC)");

        db.execSQL("CREATE TABLE " + TABLE_USER_PROFILE + " ("
                + COL_PROF_USER_ID + " TEXT PRIMARY KEY, "
                + COL_PROF_NAME + " TEXT NOT NULL, "
                + COL_PROF_EMAIL + " TEXT NOT NULL, "
                + COL_PROF_PHOTO_PATH + " TEXT, "
                + COL_PROF_CURRENCY + " TEXT NOT NULL DEFAULT 'CLP', "
                + COL_PROF_UPDATED_AT + " INTEGER NOT NULL)");

        createSavingsTable(db);
    }

    private void createSavingsTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SAVINGS + " ("
                + COL_SAV_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SAV_USER_ID + " TEXT NOT NULL, "
                + COL_SAV_TYPE + " TEXT NOT NULL, "
                + COL_SAV_AMOUNT + " REAL NOT NULL, "
                + COL_SAV_NOTE + " TEXT NOT NULL, "
                + COL_SAV_DATE_MILLIS + " INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sav_user_date ON " + TABLE_SAVINGS
                + " (" + COL_SAV_USER_ID + ", " + COL_SAV_DATE_MILLIS + " DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            createSavingsTable(db);
        }
    }

    // ==================== CRUD MOVIMIENTOS ====================

    public long insertTransaction(Transaction tx) {
        return getWritableDatabase().insertOrThrow(TABLE_TRANSACTIONS, null, toTransactionValues(tx));
    }

    public int updateTransaction(Transaction tx) {
        return getWritableDatabase().update(
                TABLE_TRANSACTIONS,
                toTransactionValues(tx),
                COL_TX_ID + " = ? AND " + COL_TX_USER_ID + " = ?",
                new String[]{String.valueOf(tx.getId()), tx.getUserId()});
    }

    public int deleteTransaction(long id, String userId) {
        return getWritableDatabase().delete(
                TABLE_TRANSACTIONS,
                COL_TX_ID + " = ? AND " + COL_TX_USER_ID + " = ?",
                new String[]{String.valueOf(id), userId});
    }

    public List<Transaction> getTransactionsByUser(String userId) {
        return queryTransactions(COL_TX_USER_ID + " = ?", new String[]{userId});
    }

    public List<Transaction> getLocatedTransactionsByUser(String userId) {
        return queryTransactions(
                COL_TX_USER_ID + " = ? AND " + COL_TX_HAS_LOC + " = 1",
                new String[]{userId});
    }

    private List<Transaction> queryTransactions(String selection, String[] args) {
        List<Transaction> list = new ArrayList<>();
        String orderBy = COL_TX_DATE_MILLIS + " DESC, " + COL_TX_ID + " DESC";
        try (Cursor c = getReadableDatabase().query(
                TABLE_TRANSACTIONS, null, selection, args, null, null, orderBy)) {
            while (c.moveToNext()) {
                list.add(new Transaction(
                        c.getLong(c.getColumnIndexOrThrow(COL_TX_ID)),
                        c.getString(c.getColumnIndexOrThrow(COL_TX_USER_ID)),
                        c.getString(c.getColumnIndexOrThrow(COL_TX_TYPE)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_TX_AMOUNT)),
                        c.getString(c.getColumnIndexOrThrow(COL_TX_CATEGORY)),
                        c.getString(c.getColumnIndexOrThrow(COL_TX_DESCRIPTION)),
                        c.getLong(c.getColumnIndexOrThrow(COL_TX_DATE_MILLIS)),
                        c.getInt(c.getColumnIndexOrThrow(COL_TX_RECURRING)) == 1,
                        c.getFloat(c.getColumnIndexOrThrow(COL_TX_RATING)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_TX_LAT)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_TX_LNG)),
                        c.getInt(c.getColumnIndexOrThrow(COL_TX_HAS_LOC)) == 1
                ));
            }
        }
        return list;
    }

    private ContentValues toTransactionValues(Transaction tx) {
        ContentValues v = new ContentValues();
        v.put(COL_TX_USER_ID, tx.getUserId());
        v.put(COL_TX_TYPE, tx.getType());
        v.put(COL_TX_AMOUNT, tx.getAmount());
        v.put(COL_TX_CATEGORY, tx.getCategory());
        v.put(COL_TX_DESCRIPTION, tx.getDescription());
        v.put(COL_TX_DATE_MILLIS, tx.getDateMillis());
        v.put(COL_TX_RECURRING, tx.isRecurring() ? 1 : 0);
        v.put(COL_TX_RATING, tx.getWorthItRating());
        v.put(COL_TX_LAT, tx.getLatitude());
        v.put(COL_TX_LNG, tx.getLongitude());
        v.put(COL_TX_HAS_LOC, tx.hasLocation() ? 1 : 0);
        return v;
    }

    // ==================== CRUD PERFIL LOCAL ====================

    public void upsertUserProfile(UserProfile profile) {
        ContentValues v = new ContentValues();
        v.put(COL_PROF_USER_ID, profile.getUserId());
        v.put(COL_PROF_NAME, profile.getDisplayName());
        v.put(COL_PROF_EMAIL, profile.getEmail());
        v.put(COL_PROF_PHOTO_PATH, profile.getPhotoPath());
        v.put(COL_PROF_CURRENCY, profile.getCurrencyCode());
        v.put(COL_PROF_UPDATED_AT, System.currentTimeMillis());
        getWritableDatabase().insertWithOnConflict(
                TABLE_USER_PROFILE, null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    @Nullable
    public UserProfile getUserProfile(String userId) {
        try (Cursor c = getReadableDatabase().query(
                TABLE_USER_PROFILE, null, COL_PROF_USER_ID + " = ?",
                new String[]{userId}, null, null, null)) {
            if (c.moveToFirst()) {
                return new UserProfile(
                        c.getString(c.getColumnIndexOrThrow(COL_PROF_USER_ID)),
                        c.getString(c.getColumnIndexOrThrow(COL_PROF_NAME)),
                        c.getString(c.getColumnIndexOrThrow(COL_PROF_EMAIL)),
                        c.getString(c.getColumnIndexOrThrow(COL_PROF_PHOTO_PATH)),
                        c.getString(c.getColumnIndexOrThrow(COL_PROF_CURRENCY)),
                        c.getLong(c.getColumnIndexOrThrow(COL_PROF_UPDATED_AT))
                );
            }
        }
        return null;
    }

    public void updateProfilePhotoPath(String userId, @Nullable String photoPath) {
        ContentValues v = new ContentValues();
        v.put(COL_PROF_PHOTO_PATH, photoPath);
        v.put(COL_PROF_UPDATED_AT, System.currentTimeMillis());
        getWritableDatabase().update(
                TABLE_USER_PROFILE, v, COL_PROF_USER_ID + " = ?", new String[]{userId});
    }

    // ==================== CRUD BÓVEDA DE AHORROS ====================

    public long insertSavingsEntry(SavingsEntry entry) {
        ContentValues v = new ContentValues();
        v.put(COL_SAV_USER_ID, entry.getUserId());
        v.put(COL_SAV_TYPE, entry.getEntryType());
        v.put(COL_SAV_AMOUNT, entry.getAmount());
        v.put(COL_SAV_NOTE, entry.getNote());
        v.put(COL_SAV_DATE_MILLIS, entry.getDateMillis());
        return getWritableDatabase().insertOrThrow(TABLE_SAVINGS, null, v);
    }

    public int deleteSavingsEntry(long id, String userId) {
        return getWritableDatabase().delete(
                TABLE_SAVINGS,
                COL_SAV_ID + " = ? AND " + COL_SAV_USER_ID + " = ?",
                new String[]{String.valueOf(id), userId});
    }

    public List<SavingsEntry> getSavingsByUser(String userId) {
        List<SavingsEntry> list = new ArrayList<>();
        String orderBy = COL_SAV_DATE_MILLIS + " DESC, " + COL_SAV_ID + " DESC";
        try (Cursor c = getReadableDatabase().query(
                TABLE_SAVINGS, null, COL_SAV_USER_ID + " = ?",
                new String[]{userId}, null, null, orderBy)) {
            while (c.moveToNext()) {
                list.add(new SavingsEntry(
                        c.getLong(c.getColumnIndexOrThrow(COL_SAV_ID)),
                        c.getString(c.getColumnIndexOrThrow(COL_SAV_USER_ID)),
                        c.getString(c.getColumnIndexOrThrow(COL_SAV_TYPE)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_SAV_AMOUNT)),
                        c.getString(c.getColumnIndexOrThrow(COL_SAV_NOTE)),
                        c.getLong(c.getColumnIndexOrThrow(COL_SAV_DATE_MILLIS))
                ));
            }
        }
        return list;
    }
}
