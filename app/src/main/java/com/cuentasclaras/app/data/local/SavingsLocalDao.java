package com.cuentasclaras.app.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.cuentasclaras.app.data.local.model.SavingsEntry;

import java.util.ArrayList;
import java.util.List;

/**
 * DAO local parametrizado para los aportes y retiros de emergencia en la Bóveda de Ahorros (SQLite).
 */
public class SavingsLocalDao {

    private final DatabaseHelper dbHelper;

    public SavingsLocalDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    public long insert(SavingsEntry entry) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_SAV_USER_ID, entry.getUserId());
        values.put(DatabaseHelper.COL_SAV_TYPE, entry.getEntryType());
        values.put(DatabaseHelper.COL_SAV_AMOUNT, entry.getAmount());
        values.put(DatabaseHelper.COL_SAV_NOTE, entry.getNote());
        values.put(DatabaseHelper.COL_SAV_DATE_MILLIS, entry.getDateMillis());
        return db.insertOrThrow(DatabaseHelper.TABLE_SAVINGS_ENTRIES, null, values);
    }

    public int delete(long entryId, String userId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String where = DatabaseHelper.COL_SAV_ID + " = ? AND " + DatabaseHelper.COL_SAV_USER_ID + " = ?";
        return db.delete(DatabaseHelper.TABLE_SAVINGS_ENTRIES, where,
                new String[]{String.valueOf(entryId), userId});
    }

    public List<SavingsEntry> getAllByUser(String userId) {
        List<SavingsEntry> result = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String selection = DatabaseHelper.COL_SAV_USER_ID + " = ?";
        String[] selectionArgs = new String[]{userId};
        String orderBy = DatabaseHelper.COL_SAV_DATE_MILLIS + " DESC, " + DatabaseHelper.COL_SAV_ID + " DESC";

        try (Cursor cursor = db.query(
                DatabaseHelper.TABLE_SAVINGS_ENTRIES,
                null,
                selection,
                selectionArgs,
                null,
                null,
                orderBy)) {
            while (cursor.moveToNext()) {
                result.add(new SavingsEntry(
                        cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_SAV_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_SAV_USER_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_SAV_TYPE)),
                        cursor.getDouble(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_SAV_AMOUNT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_SAV_NOTE)),
                        cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_SAV_DATE_MILLIS))
                ));
            }
        }
        return result;
    }
}
