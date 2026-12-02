package com.cuentasclaras.app.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.databinding.ItemTransactionBinding;
import com.cuentasclaras.app.model.Transaction;
import com.cuentasclaras.app.util.FinanceUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adaptador de RecyclerView para movimientos financieros (SQLite).
 */
public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.ViewHolder> {

    public interface OnTransactionActionListener {
        void onEdit(Transaction transaction);
        void onDelete(Transaction transaction);
        void onOpenOnMap(Transaction transaction);
    }

    private final List<Transaction> items = new ArrayList<>();
    private final OnTransactionActionListener listener;

    public TransactionAdapter(@NonNull OnTransactionActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Transaction> newItems) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemTransactionBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemTransactionBinding binding;

        ViewHolder(ItemTransactionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Transaction tx) {
            binding.tvItemDescription.setText(tx.getDescription());
            int color = ContextCompat.getColor(
                    binding.getRoot().getContext(), tx.isExpense() ? R.color.expense_red : R.color.income_green);
            binding.tvItemAmount.setText((tx.isExpense() ? "-" : "+") + FinanceUtils.formatCurrency(tx.getAmount()));
            binding.tvItemAmount.setTextColor(color);
            binding.viewTypeIndicator.setBackgroundColor(color);

            binding.tvItemMeta.setText((tx.isExpense() ? "Gasto" : "Ingreso")
                    + " · " + tx.getCategory() + " · " + FinanceUtils.formatDateTime(tx.getDateMillis()));

            StringBuilder badges = new StringBuilder(
                    String.format(Locale.getDefault(), "Valoración: %.0f/5 ★", tx.getWorthItRating()));
            if (tx.isRecurring()) badges.append(" · Recurrente");
            if (tx.hasLocation()) {
                badges.append(String.format(Locale.US, " · GPS (%.4f, %.4f)", tx.getLatitude(), tx.getLongitude()));
            }
            binding.tvItemBadges.setText(badges.toString());

            binding.btnItemMap.setVisibility(tx.hasLocation() ? View.VISIBLE : View.GONE);
            binding.btnItemMap.setOnClickListener(v -> listener.onOpenOnMap(tx));
            binding.btnItemEdit.setOnClickListener(v -> listener.onEdit(tx));
            binding.btnItemDelete.setOnClickListener(v -> listener.onDelete(tx));
        }
    }
}
