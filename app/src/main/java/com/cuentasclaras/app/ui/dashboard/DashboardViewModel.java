package com.cuentasclaras.app.ui.dashboard;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.data.local.model.UserProfile;
import com.cuentasclaras.app.data.repository.ProfileRepository;
import com.cuentasclaras.app.data.repository.TransactionRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel del Dashboard principal (MVVM).
 * Consolida el perfil local (nombre y foto) y los movimientos de SQLite para calcular el saldo.
 */
public class DashboardViewModel extends AndroidViewModel {

    private final TransactionRepository transactionRepository;
    private final ProfileRepository profileRepository;

    private final MutableLiveData<UserProfile> userProfile = new MutableLiveData<>();
    private final MutableLiveData<List<Transaction>> transactions = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Double> totalIncome = new MutableLiveData<>(0.0);
    private final MutableLiveData<Double> totalExpense = new MutableLiveData<>(0.0);
    private final MutableLiveData<Double> balance = new MutableLiveData<>(0.0);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        this.transactionRepository = new TransactionRepository(application);
        this.profileRepository = new ProfileRepository(application);
    }

    public LiveData<UserProfile> getUserProfile() {
        return userProfile;
    }

    public LiveData<List<Transaction>> getTransactions() {
        return transactions;
    }

    public LiveData<Double> getTotalIncome() {
        return totalIncome;
    }

    public LiveData<Double> getTotalExpense() {
        return totalExpense;
    }

    public LiveData<Double> getBalance() {
        return balance;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public void loadDashboardData(@NonNull String userId,
                                  @Nullable String fallbackName,
                                  @Nullable String email) {
        profileRepository.loadOrCreateProfile(userId, fallbackName, email,
                new ProfileRepository.ProfileCallback() {
                    @Override
                    public void onSuccess(@NonNull UserProfile profile) {
                        userProfile.setValue(profile);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        errorMessage.setValue(message);
                    }
                });

        transactionRepository.loadAll(userId, new TransactionRepository.DataCallback<List<Transaction>>() {
            @Override
            public void onSuccess(List<Transaction> list) {
                transactions.setValue(list);
                double income = 0.0;
                double expense = 0.0;
                for (Transaction tx : list) {
                    if (tx.isExpense()) {
                        expense += tx.getAmount();
                    } else {
                        income += tx.getAmount();
                    }
                }
                totalIncome.setValue(income);
                totalExpense.setValue(expense);
                balance.setValue(income - expense);
            }

            @Override
            public void onError(String message) {
                errorMessage.setValue(message);
            }
        });
    }
}
