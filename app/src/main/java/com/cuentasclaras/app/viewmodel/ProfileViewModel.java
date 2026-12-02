package com.cuentasclaras.app.viewmodel;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.AppExecutors;
import com.cuentasclaras.app.data.DatabaseHelper;
import com.cuentasclaras.app.model.UserProfile;
import com.cuentasclaras.app.util.ImageUtils;
import com.cuentasclaras.app.util.InputValidator;

/**
 * ViewModel para Perfil y foto circular local (ProfileSettingsActivity).
 */
public class ProfileViewModel extends AndroidViewModel {

    private final DatabaseHelper db;
    private final AppExecutors executors;

    private final MutableLiveData<UserProfile> profileLiveData = new MutableLiveData<>();
    private final MutableLiveData<ResourceState<String>> statusLiveData = new MutableLiveData<>(ResourceState.idle());

    public ProfileViewModel(@NonNull Application application) {
        super(application);
        this.db = DatabaseHelper.getInstance(application);
        this.executors = AppExecutors.getInstance();
    }

    public LiveData<UserProfile> getProfile() { return profileLiveData; }
    public LiveData<ResourceState<String>> getStatus() { return statusLiveData; }

    public void loadProfile(@NonNull String userId, @Nullable String fallbackName, @Nullable String email) {
        executors.diskIO().execute(() -> {
            try {
                UserProfile p = db.getUserProfile(userId);
                if (p == null) {
                    String safeName = InputValidator.isNotBlank(fallbackName) ? fallbackName.trim() : "Usuario";
                    p = new UserProfile(userId, safeName, email != null ? email : "", null, "CLP", System.currentTimeMillis());
                    db.upsertUserProfile(p);
                }
                final UserProfile loaded = p;
                executors.mainThread().execute(() -> profileLiveData.setValue(loaded));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        statusLiveData.setValue(ResourceState.error("Error cargando perfil: " + e.getMessage())));
            }
        });
    }

    public void saveDisplayName(String newName) {
        if (!InputValidator.isNotBlank(newName)) {
            statusLiveData.setValue(ResourceState.error("El nombre de perfil es obligatorio."));
            return;
        }
        UserProfile current = profileLiveData.getValue();
        if (current == null) return;
        current.setDisplayName(newName.trim());
        current.setUpdatedAt(System.currentTimeMillis());

        statusLiveData.setValue(ResourceState.loading());
        executors.diskIO().execute(() -> {
            try {
                db.upsertUserProfile(current);
                executors.mainThread().execute(() -> {
                    profileLiveData.setValue(current);
                    statusLiveData.setValue(ResourceState.success("SAVED", "Perfil local actualizado."));
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        statusLiveData.setValue(ResourceState.error("Error guardando perfil: " + e.getMessage())));
            }
        });
    }

    public void updatePhoto(@NonNull Uri imageUri) {
        UserProfile current = profileLiveData.getValue();
        if (current == null) return;
        statusLiveData.setValue(ResourceState.loading());

        executors.background().execute(() -> {
            try {
                String savedPath = ImageUtils.saveCircularAvatarFromUri(
                        getApplication(), imageUri, current.getUserId());
                current.setPhotoPath(savedPath);
                current.setUpdatedAt(System.currentTimeMillis());
                db.upsertUserProfile(current);
                executors.mainThread().execute(() -> {
                    profileLiveData.setValue(current);
                    statusLiveData.setValue(ResourceState.success("PHOTO_UPDATED", "Foto de perfil actualizada."));
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        statusLiveData.setValue(ResourceState.error("No se pudo guardar la foto: " + e.getMessage())));
            }
        });
    }

    public void deletePhoto() {
        UserProfile current = profileLiveData.getValue();
        if (current == null) return;
        statusLiveData.setValue(ResourceState.loading());

        executors.diskIO().execute(() -> {
            try {
                ImageUtils.deleteProfilePhoto(current.getPhotoPath());
                current.setPhotoPath(null);
                db.updateProfilePhotoPath(current.getUserId(), null);
                executors.mainThread().execute(() -> {
                    profileLiveData.setValue(current);
                    statusLiveData.setValue(ResourceState.success("PHOTO_REMOVED", "Foto de perfil eliminada."));
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        statusLiveData.setValue(ResourceState.error("Error eliminando foto: " + e.getMessage())));
            }
        });
    }
}
