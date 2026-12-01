package com.cuentasclaras.app.ui.budgets;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.cuentasclaras.app.data.remote.model.Budget;
import com.cuentasclaras.app.databinding.ItemBudgetBinding;
import com.cuentasclaras.app.util.CurrencyFormatter;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador de RecyclerView para los presupuestos mensuales almacenados en Cloud Firestore.
 */
public class BudgetAdapter extends RecyclerView.Adapter<BudgetAdapter.ViewHolder> {

    public interface OnBudgetActionListener {
        void onEdit(Budget budget);

        void onDelete(Budget budget);
    }

    private final List<Budget> items = new ArrayList<>();
    private final OnBudgetActionListener listener;

    public BudgetAdapter(@NonNull OnBudgetActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Budget> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemBudgetBinding binding = ItemBudgetBinding.inflate(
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

        private final ItemBudgetBinding binding;

        ViewHolder(ItemBudgetBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Budget budget) {
            binding.tvBudgetCategory.setText(budget.getCategory());
            binding.tvBudgetLimit.setText(CurrencyFormatter.formatCurrency(budget.getLimitAmount()));
            binding.tvBudgetMonth.setText("Mes: " + budget.getMonth());
            if (budget.getNotes().isEmpty()) {
                binding.tvBudgetNotes.setVisibility(View.GONE);
            } else {
                binding.tvBudgetNotes.setVisibility(View.VISIBLE);
                binding.tvBudgetNotes.setText("Nota: " + budget.getNotes());
            }
            binding.btnEditBudget.setOnClickListener(v -> listener.onEdit(budget));
            binding.btnDeleteBudget.setOnClickListener(v -> listener.onDelete(budget));
        }
    }
}
