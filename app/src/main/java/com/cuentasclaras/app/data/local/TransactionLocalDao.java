package com.cuentasclaras.app.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.cuentasclaras.app.data.local.model.Transaction;

import java.util.ArrayList;
import java.util.List;

/**
 * DAO local para operaciones CRUD de movimientos financieros en SQLite.
 * Todas las consultas utilizan parámetros enlazados (?) y ContentValues para prevenir SQL Injection.
 */
public class TransactionLocalDao {

    private final DatabaseHelper dbHelper;

    public TransactionLocalDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /**
     * Inserta un nuevo movimiento y retorna su ID autogenerado.
     */
    public long insert(Transaction tx) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        return db.insertOrThrow(DatabaseHelper.TABLE_TRANSACTIONS, null, toContentValues(tx));
    }

    /**
     * Actualiza un movimiento existente perteneciente al usuario indicado.
     */
    public int update(Transaction tx) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String whereClause = DatabaseHelper.COL_TX_ID + " = ? AND " + DatabaseHelper.COL_TX_USER_ID + " = ?";
        String[] whereArgs = new String[]{String.valueOf(tx.getId()), tx.getUserId()};
        return db.update(DatabaseHelper.TABLE_TRANSACTIONS, toContentValues(tx), whereClause, whereArgs);
    }

    /**
     * Elimina un movimiento por ID validando también el propietario (userId).
     */
    public int delete(long transactionId, String userId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String whereClause = DatabaseHelper.COL_TX_ID + " = ? AND " + DatabaseHelper.COL_TX_USER_ID + " = ?";
        String[] whereArgs = new String[]{String.valueOf(transactionId), userId};
        return db.delete(DatabaseHelper.TABLE_TRANSACTIONS, whereClause, whereArgs);
    }

    /**
     * Obtiene todos los movimientos de un usuario ordenados del más reciente al más antiguo.
     */
    public List<Transaction> getAllByUser(String userId) {
        List<Transaction> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        String selection = DatabaseHelper.COL_TX_USER_ID + " = ?";
        String[] selectionArgs = new String[]{userId};
        String orderBy = DatabaseHelper.COL_TX_DATE_MILLIS + " DESC, " + DatabaseHelper.COL_TX_ID + " DESC";

        try (Cursor cursor = db.query(
                DatabaseHelper.TABLE_TRANSACTIONS,
                null,
                selection,
                selectionArgs,
                null,
                null,
                orderBy)) {
            while (cursor.moveToNext()) {
                result.add(fromCursor(cursor));
            }
        }
        return result;
    }

    /**
     * Obtiene movimientos filtrados por tipo (EXPENSE o INCOME) para un usuario.
     */
    public List<Transaction> getByUserAndType(String userId, String type) {
        List<Transaction> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        String selection = DatabaseHelper.COL_TX_USER_ID + " = ? AND " + DatabaseHelper.COL_TX_TYPE + " = ?";
        String[] selectionArgs = new String[]{userId, type};
        String orderBy = DatabaseHelper.COL_TX_DATE_MILLIS + " DESC";

        try (Cursor cursor = db.query(
                DatabaseHelper.TABLE_TRANSACTIONS,
                null,
                selection,
                selectionArgs,
                null,
                null,
                orderBy)) {
            while (cursor.moveToNext()) {
                result.add(fromCursor(cursor));
            }
        }
        return result;
    }

    /**
     * Obtiene únicamente los movimientos que contienen coordenadas GPS válidas para mostrarlos en el mapa.
     */
    public List<Transaction> getWithLocationByUser(String userId) {
        List<Transaction> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();

        String selection = DatabaseHelper.COL_TX_USER_ID + " = ? AND " + DatabaseHelper.COL_TX_HAS_LOC + " = 1";
        String[] selectionArgs = new String[]{userId};
        String orderBy = DatabaseHelper.COL_TX_DATE_MILLIS + " DESC";

        try (Cursor cursor = db.query(
                DatabaseHelper.TABLE_TRANSACTIONS,
                null,
                selection,
                selectionArgs,
                null,
                null,
                orderBy)) {
            while (cursor.moveToNext()) {
                result.add(fromCursor(cursor));
            }
        }
        return result;
    }

    private ContentValues toContentValues(Transaction tx) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_TX_USER_ID, tx.getUserId());
        values.put(DatabaseHelper.COL_TX_TYPE, tx.getType());
        values.put(DatabaseHelper.COL_TX_AMOUNT, tx.getAmount());
        values.put(DatabaseHelper.COL_TX_CATEGORY, tx.getCategory());
        values.put(DatabaseHelper.COL_TX_DESCRIPTION, tx.getDescription());
        values.put(DatabaseHelper.COL_TX_DATE_MILLIS, tx.getDateMillis());
        values.put(DatabaseHelper.COL_TX_RECURRING, tx.isRecurring() ? 1 : 0);
        values.put(DatabaseHelper.COL_TX_RATING, tx.getWorthItRating());
        values.put(DatabaseHelper.COL_TX_LAT, tx.getLatitude());
        values.put(DatabaseHelper.COL_TX_LNG, tx.getLongitude());
        values.put(DatabaseHelper.COL_TX_HAS_LOC, tx.hasLocation() ? 1 : 0);
        return values;
    }

    private Transaction fromCursor(Cursor cursor) {
        return new Transaction(
                cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_USER_ID)),
                cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_TYPE)),
                cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_AMOUNT)),
                cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_CATEGORY)),
                cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_DESCRIPTION)),
                cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_DATE_MILLIS)),
                cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_RECURRING)) == 1,
                cursor.getFloat(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_RATING)),
                cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_LAT)),
                cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_LNG)),
                cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_TX_HAS_LOC)) == 1
        );
    }
}
