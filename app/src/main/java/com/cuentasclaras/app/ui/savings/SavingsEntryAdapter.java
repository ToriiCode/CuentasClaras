package com.cuentasclaras.app.ui.savings;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.data.local.model.SavingsEntry;
import com.cuentasclaras.app.databinding.ItemSavingsEntryBinding;
import com.cuentasclaras.app.util.CurrencyFormatter;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador de RecyclerView para listar aportes de ahorro y retiros de emergencia.
 */
public class SavingsEntryAdapter extends RecyclerView.Adapter<SavingsEntryAdapter.ViewHolder> {

    public interface OnDeleteClickListener {
        void onDelete(SavingsEntry entry);
    }

    private final List<SavingsEntry> items = new ArrayList<>();
    private final OnDeleteClickListener listener;

    public SavingsEntryAdapter(@NonNull OnDeleteClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<SavingsEntry> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSavingsEntryBinding binding = ItemSavingsEntryBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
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

        private final ItemSavingsEntryBinding binding;

        ViewHolder(ItemSavingsEntryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SavingsEntry entry) {
            binding.tvSavingsItemNote.setText(entry.getNote());
            boolean isDeposit = entry.isDeposit();

            int accentColor = ContextCompat.getColor(
                    binding.getRoot().getContext(),
                    isDeposit ? R.color.income_green : R.color.expense_red);
            binding.viewSavingsBar.setBackgroundColor(accentColor);
            binding.tvSavingsItemAmount.setTextColor(accentColor);

            String prefix = isDeposit ? "+" : "-";
            binding.tvSavingsItemAmount.setText(prefix + CurrencyFormatter.formatCurrency(entry.getAmount()));

            String typeLabel = isDeposit ? "Aporte de ahorro" : "Retiro de emergencia";
            binding.tvSavingsItemMeta.setText(
                    typeLabel + " · " + CurrencyFormatter.formatDateTime(entry.getDateMillis()));

            binding.btnDeleteSavingsEntry.setOnClickListener(v -> listener.onDelete(entry));
        }
    }
}
