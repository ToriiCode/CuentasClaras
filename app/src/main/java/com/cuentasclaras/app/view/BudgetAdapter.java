package com.cuentasclaras.app.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.cuentasclaras.app.databinding.ItemBudgetBinding;
import com.cuentasclaras.app.model.Budget;
import com.cuentasclaras.app.util.FinanceUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador de RecyclerView para presupuestos mensuales (Firestore).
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
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemBudgetBinding.inflate(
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
        private final ItemBudgetBinding binding;

        ViewHolder(ItemBudgetBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(Budget b) {
            binding.tvBudgetCategory.setText(b.getCategory());
            binding.tvBudgetLimit.setText(FinanceUtils.formatCurrency(b.getLimitAmount()));
            binding.tvBudgetMonth.setText("Mes: " + b.getMonth());
            binding.tvBudgetNotes.setVisibility(b.getNotes().isEmpty() ? View.GONE : View.VISIBLE);
            binding.tvBudgetNotes.setText("Nota: " + b.getNotes());
            binding.btnEditBudget.setOnClickListener(v -> listener.onEdit(b));
            binding.btnDeleteBudget.setOnClickListener(v -> listener.onDelete(b));
        }
    }
}
