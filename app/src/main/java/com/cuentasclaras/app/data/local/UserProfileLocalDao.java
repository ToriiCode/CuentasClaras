package com.cuentasclaras.app.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.Nullable;

import com.cuentasclaras.app.data.local.model.UserProfile;

/**
 * DAO local en SQLite para leer y actualizar el perfil del usuario y la ruta de su foto de perfil.
 */
public class UserProfileLocalDao {

    private final DatabaseHelper dbHelper;

    public UserProfileLocalDao(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /**
     * Inserta o reemplaza los datos del perfil local del usuario.
     */
    public void upsert(UserProfile profile) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_PROF_USER_ID, profile.getUserId());
        values.put(DatabaseHelper.COL_PROF_NAME, profile.getDisplayName());
        values.put(DatabaseHelper.COL_PROF_EMAIL, profile.getEmail());
        values.put(DatabaseHelper.COL_PROF_PHOTO_PATH, profile.getPhotoPath());
        values.put(DatabaseHelper.COL_PROF_CURRENCY, profile.getCurrencyCode());
        values.put(DatabaseHelper.COL_PROF_UPDATED_AT, System.currentTimeMillis());

        db.insertWithOnConflict(
                DatabaseHelper.TABLE_USER_PROFILE,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    /**
     * Consulta el perfil local asociado al UID de Firebase.
     */
    @Nullable
    public UserProfile getByUserId(String userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String selection = DatabaseHelper.COL_PROF_USER_ID + " = ?";
        String[] selectionArgs = new String[]{userId};

        try (Cursor cursor = db.query(
                DatabaseHelper.TABLE_USER_PROFILE,
                null,
                selection,
                selectionArgs,
                null,
                null,
                null)) {
            if (cursor.moveToFirst()) {
                return new UserProfile(
                        cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_PROF_USER_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_PROF_NAME)),
                        cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_PROF_EMAIL)),
                        cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_PROF_PHOTO_PATH)),
                        cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_PROF_CURRENCY)),
                        cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COL_PROF_UPDATED_AT))
                );
            }
        }
        return null;
    }

    /**
     * Actualiza únicamente la ruta interna de la foto de perfil en SQLite.
     */
    public void updatePhotoPath(String userId, @Nullable String photoPath) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_PROF_PHOTO_PATH, photoPath);
        values.put(DatabaseHelper.COL_PROF_UPDATED_AT, System.currentTimeMillis());

        db.update(
                DatabaseHelper.TABLE_USER_PROFILE,
                values,
                DatabaseHelper.COL_PROF_USER_ID + " = ?",
                new String[]{userId});
    }
}
