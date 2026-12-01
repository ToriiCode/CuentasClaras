package com.cuentasclaras.app.ui.profile;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.local.model.UserProfile;
import com.cuentasclaras.app.data.repository.ProfileRepository;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.util.InputValidator;

/**
 * ViewModel para ProfileSettingsActivity.
 * Coordina la lectura/actualización del perfil local en SQLite y la foto de perfil interna.
 */
public class ProfileViewModel extends AndroidViewModel {

    private final ProfileRepository repository;
    private final MutableLiveData<UserProfile> profileLiveData = new MutableLiveData<>();
    private final MutableLiveData<ResourceState<String>> statusLiveData = new MutableLiveData<>(ResourceState.idle());

    public ProfileViewModel(@NonNull Application application) {
        super(application);
        this.repository = new ProfileRepository(application);
    }

    public LiveData<UserProfile> getProfile() {
        return profileLiveData;
    }

    public LiveData<ResourceState<String>> getStatus() {
        return statusLiveData;
    }

    public void loadProfile(@NonNull String userId, @Nullable String fallbackName, @Nullable String email) {
        repository.loadOrCreateProfile(userId, fallbackName, email, new ProfileRepository.ProfileCallback() {
            @Override
            public void onSuccess(@NonNull UserProfile profile) {
                profileLiveData.setValue(profile);
            }

            @Override
            public void onError(@NonNull String message) {
                statusLiveData.setValue(ResourceState.error(message));
            }
        });
    }

    public void saveDisplayName(String newName) {
        if (!InputValidator.isNotBlank(newName)) {
            statusLiveData.setValue(ResourceState.error("El nombre de perfil es obligatorio."));
            return;
        }
        UserProfile current = profileLiveData.getValue();
        if (current == null) {
            return;
        }
        current.setDisplayName(newName.trim());
        statusLiveData.setValue(ResourceState.loading());
        repository.saveProfile(current, new ProfileRepository.ProfileCallback() {
            @Override
            public void onSuccess(@NonNull UserProfile profile) {
                profileLiveData.setValue(profile);
                statusLiveData.setValue(ResourceState.success("SAVED", "Perfil local actualizado."));
            }

            @Override
            public void onError(@NonNull String message) {
                statusLiveData.setValue(ResourceState.error(message));
            }
        });
    }

    public void updatePhoto(@NonNull Uri imageUri) {
        UserProfile current = profileLiveData.getValue();
        if (current == null) {
            return;
        }
        statusLiveData.setValue(ResourceState.loading());
        repository.updateProfilePhoto(current, imageUri, new ProfileRepository.ProfileCallback() {
            @Override
            public void onSuccess(@NonNull UserProfile profile) {
                profileLiveData.setValue(profile);
                statusLiveData.setValue(ResourceState.success("PHOTO_UPDATED", "Foto de perfil actualizada."));
            }

            @Override
            public void onError(@NonNull String message) {
                statusLiveData.setValue(ResourceState.error(message));
            }
        });
    }

    public void deletePhoto() {
        UserProfile current = profileLiveData.getValue();
        if (current == null) {
            return;
        }
        statusLiveData.setValue(ResourceState.loading());
        repository.removeProfilePhoto(current, new ProfileRepository.ProfileCallback() {
            @Override
            public void onSuccess(@NonNull UserProfile profile) {
                profileLiveData.setValue(profile);
                statusLiveData.setValue(ResourceState.success("PHOTO_REMOVED", "Foto de perfil eliminada."));
            }

            @Override
            public void onError(@NonNull String message) {
                statusLiveData.setValue(ResourceState.error(message));
            }
        });
    }
}
