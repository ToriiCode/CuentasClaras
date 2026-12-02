package com.cuentasclaras.app.util;

import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;

/**
 * TextWatcher simplificado para ejecutar validaciones en tiempo real mientras el usuario escribe,
 * mostrando retroalimentación inmediata en los TextInputLayout.
 */
public class LiveValidationWatcher implements TextWatcher {

    public interface OnTextChangedCallback {
        void onTextChanged(@NonNull String currentText);
    }

    private final OnTextChangedCallback callback;

    public LiveValidationWatcher(@NonNull OnTextChangedCallback callback) {
        this.callback = callback;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        // Sin acción requerida antes del cambio
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        // Se valida al finalizar el cambio en afterTextChanged
    }

    @Override
    public void afterTextChanged(Editable s) {
        callback.onTextChanged(s != null ? s.toString() : "");
    }
}
