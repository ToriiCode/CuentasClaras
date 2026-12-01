package com.cuentasclaras.app.data.repository;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.cuentasclaras.app.data.local.DatabaseHelper;
import com.cuentasclaras.app.data.local.UserProfileLocalDao;
import com.cuentasclaras.app.data.local.model.UserProfile;
import com.cuentasclaras.app.util.AppExecutors;
import com.cuentasclaras.app.util.ImageUtils;
import com.cuentasclaras.app.util.InputValidator;

/**
 * Repositorio de perfil local en SQLite y gestión de foto de perfil en almacenamiento interno.
 */
public class ProfileRepository {

    public interface ProfileCallback {
        void onSuccess(@NonNull UserProfile profile);

        void onError(@NonNull String message);
    }

    private final Context appContext;
    private final UserProfileLocalDao dao;
    private final AppExecutors executors;

    public ProfileRepository(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.dao = new UserProfileLocalDao(DatabaseHelper.getInstance(appContext));
        this.executors = AppExecutors.getInstance();
    }

    /**
     * Obtiene el perfil local desde SQLite o crea uno inicial con los datos de FirebaseAuth.
     */
    public void loadOrCreateProfile(@NonNull String userId,
                                    @Nullable String fallbackName,
                                    @Nullable String email,
                                    @NonNull ProfileCallback callback) {
        executors.diskIO().execute(() -> {
            try {
                UserProfile profile = dao.getByUserId(userId);
                if (profile == null) {
                    String safeName = InputValidator.isNotBlank(fallbackName) ? fallbackName.trim() : "Usuario";
                    String safeEmail = email != null ? email : "";
                    profile = new UserProfile(userId, safeName, safeEmail, null, "CLP", System.currentTimeMillis());
                    dao.upsert(profile);
                }
                final UserProfile finalProfile = profile;
                executors.mainThread().execute(() -> callback.onSuccess(finalProfile));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("Error al cargar el perfil local: " + e.getMessage()));
            }
        });
    }

    /**
     * Guarda cambios del perfil local (nombre y moneda) en SQLite.
     */
    public void saveProfile(@NonNull UserProfile profile, @NonNull ProfileCallback callback) {
        executors.diskIO().execute(() -> {
            try {
                profile.setUpdatedAt(System.currentTimeMillis());
                dao.upsert(profile);
                executors.mainThread().execute(() -> callback.onSuccess(profile));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("No se pudo actualizar el perfil: " + e.getMessage()));
            }
        });
    }

    /**
     * Recorta en círculo la imagen seleccionada, la guarda en almacenamiento interno y
     * persiste su ruta en SQLite.
     */
    public void updateProfilePhoto(@NonNull UserProfile currentProfile,
                                   @NonNull Uri sourceUri,
                                   @NonNull ProfileCallback callback) {
        executors.background().execute(() -> {
            try {
                String savedPath = ImageUtils.saveCircularAvatarFromUri(
                        appContext, sourceUri, currentProfile.getUserId());
                currentProfile.setPhotoPath(savedPath);
                currentProfile.setUpdatedAt(System.currentTimeMillis());
                dao.upsert(currentProfile);
                executors.mainThread().execute(() -> callback.onSuccess(currentProfile));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("No se pudo guardar la foto de perfil: " + e.getMessage()));
            }
        });
    }

    /**
     * Elimina el archivo de foto del almacenamiento interno y limpia la ruta en SQLite.
     */
    public void removeProfilePhoto(@NonNull UserProfile currentProfile, @NonNull ProfileCallback callback) {
        executors.diskIO().execute(() -> {
            try {
                ImageUtils.deleteProfilePhoto(currentProfile.getPhotoPath());
                currentProfile.setPhotoPath(null);
                dao.updatePhotoPath(currentProfile.getUserId(), null);
                executors.mainThread().execute(() -> callback.onSuccess(currentProfile));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("No se pudo eliminar la foto de perfil: " + e.getMessage()));
            }
        });
    }
}
