package com.cuentasclaras.app.ui.map;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.data.repository.TransactionRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel para ExpenseMapActivity: consulta en SQLite los movimientos geolocalizados del usuario.
 */
public class ExpenseMapViewModel extends AndroidViewModel {

    private final TransactionRepository repository;
    private final MutableLiveData<List<Transaction>> locatedTransactions =
            new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    public ExpenseMapViewModel(@NonNull Application application) {
        super(application);
        this.repository = new TransactionRepository(application);
    }

    public LiveData<List<Transaction>> getLocatedTransactions() {
        return locatedTransactions;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public void loadLocatedTransactions(@NonNull String userId) {
        repository.loadWithLocation(userId, new TransactionRepository.DataCallback<List<Transaction>>() {
            @Override
            public void onSuccess(List<Transaction> data) {
                locatedTransactions.setValue(data);
            }

            @Override
            public void onError(String message) {
                errorMessage.setValue(message);
            }
        });
    }
}
