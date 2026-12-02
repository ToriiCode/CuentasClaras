package com.cuentasclaras.app.data.local;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * Manejador de la base de datos local SQLite (SQLiteOpenHelper).
 * Almacena gastos/ingresos diarios, perfil local (con ruta de foto) y la bóveda de ahorros
 * para garantizar funcionamiento 100% offline y respuesta instantánea.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "cuentas_claras.db";
    public static final int DATABASE_VERSION = 2;

    // Tabla de movimientos (gastos e ingresos)
    public static final String TABLE_TRANSACTIONS = "transactions";
    public static final String COL_TX_ID = "id";
    public static final String COL_TX_USER_ID = "user_id";
    public static final String COL_TX_TYPE = "type";
    public static final String COL_TX_AMOUNT = "amount";
    public static final String COL_TX_CATEGORY = "category";
    public static final String COL_TX_DESCRIPTION = "description";
    public static final String COL_TX_DATE_MILLIS = "date_millis";
    public static final String COL_TX_RECURRING = "is_recurring";
    public static final String COL_TX_RATING = "worth_it_rating";
    public static final String COL_TX_LAT = "latitude";
    public static final String COL_TX_LNG = "longitude";
    public static final String COL_TX_HAS_LOC = "has_location";

    // Tabla de perfil local
    public static final String TABLE_USER_PROFILE = "user_profile";
    public static final String COL_PROF_USER_ID = "user_id";
    public static final String COL_PROF_NAME = "display_name";
    public static final String COL_PROF_EMAIL = "email";
    public static final String COL_PROF_PHOTO_PATH = "photo_path";
    public static final String COL_PROF_CURRENCY = "currency_code";
    public static final String COL_PROF_UPDATED_AT = "updated_at";

    // Tabla de bóveda de ahorros (aportes y retiros de emergencia)
    public static final String TABLE_SAVINGS_ENTRIES = "savings_entries";
    public static final String COL_SAV_ID = "id";
    public static final String COL_SAV_USER_ID = "user_id";
    public static final String COL_SAV_TYPE = "entry_type";
    public static final String COL_SAV_AMOUNT = "amount";
    public static final String COL_SAV_NOTE = "note";
    public static final String COL_SAV_DATE_MILLIS = "date_millis";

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
        String createTransactionsSql = "CREATE TABLE " + TABLE_TRANSACTIONS + " ("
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
                + COL_TX_HAS_LOC + " INTEGER NOT NULL DEFAULT 0"
                + ")";
        db.execSQL(createTransactionsSql);

        db.execSQL("CREATE INDEX idx_tx_user_date ON " + TABLE_TRANSACTIONS
                + " (" + COL_TX_USER_ID + ", " + COL_TX_DATE_MILLIS + " DESC)");

        String createProfileSql = "CREATE TABLE " + TABLE_USER_PROFILE + " ("
                + COL_PROF_USER_ID + " TEXT PRIMARY KEY, "
                + COL_PROF_NAME + " TEXT NOT NULL, "
                + COL_PROF_EMAIL + " TEXT NOT NULL, "
                + COL_PROF_PHOTO_PATH + " TEXT, "
                + COL_PROF_CURRENCY + " TEXT NOT NULL DEFAULT 'CLP', "
                + COL_PROF_UPDATED_AT + " INTEGER NOT NULL"
                + ")";
        db.execSQL(createProfileSql);

        createSavingsTable(db);
    }

    private void createSavingsTable(SQLiteDatabase db) {
        String createSavingsSql = "CREATE TABLE IF NOT EXISTS " + TABLE_SAVINGS_ENTRIES + " ("
                + COL_SAV_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_SAV_USER_ID + " TEXT NOT NULL, "
                + COL_SAV_TYPE + " TEXT NOT NULL, "
                + COL_SAV_AMOUNT + " REAL NOT NULL, "
                + COL_SAV_NOTE + " TEXT NOT NULL, "
                + COL_SAV_DATE_MILLIS + " INTEGER NOT NULL"
                + ")";
        db.execSQL(createSavingsSql);

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sav_user_date ON " + TABLE_SAVINGS_ENTRIES
                + " (" + COL_SAV_USER_ID + ", " + COL_SAV_DATE_MILLIS + " DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Migración incremental segura: conserva movimientos y perfil existentes al pasar a v2
        if (oldVersion < 2) {
            createSavingsTable(db);
        }
    }
}
