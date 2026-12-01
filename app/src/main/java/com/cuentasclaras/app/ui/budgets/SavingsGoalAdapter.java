package com.cuentasclaras.app.ui.budgets;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.cuentasclaras.app.data.remote.model.SavingsGoal;
import com.cuentasclaras.app.databinding.ItemSavingsGoalBinding;
import com.cuentasclaras.app.util.CurrencyFormatter;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador de RecyclerView para las metas de ahorro almacenadas en Cloud Firestore.
 */
public class SavingsGoalAdapter extends RecyclerView.Adapter<SavingsGoalAdapter.ViewHolder> {

    public interface OnGoalActionListener {
        void onEdit(SavingsGoal goal);

        void onDelete(SavingsGoal goal);
    }

    private final List<SavingsGoal> items = new ArrayList<>();
    private final OnGoalActionListener listener;

    public SavingsGoalAdapter(@NonNull OnGoalActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<SavingsGoal> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSavingsGoalBinding binding = ItemSavingsGoalBinding.inflate(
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

        private final ItemSavingsGoalBinding binding;

        ViewHolder(ItemSavingsGoalBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SavingsGoal goal) {
            int pct = goal.getProgressPercent();
            binding.tvGoalTitle.setText(goal.getTitle());
            binding.tvGoalPercent.setText(pct + "%");
            binding.tvGoalAmounts.setText("Ahorrado: "
                    + CurrencyFormatter.formatCurrency(goal.getCurrentAmount())
                    + " / Meta: " + CurrencyFormatter.formatCurrency(goal.getTargetAmount()));
            binding.pbGoalProgress.setProgress(pct);

            StringBuilder meta = new StringBuilder();
            if (!goal.getDeadline().isEmpty()) {
                meta.append("Fecha objetivo: ").append(goal.getDeadline());
            }
            if (!goal.getNotes().isEmpty()) {
                if (meta.length() > 0) {
                    meta.append(" · ");
                }
                meta.append(goal.getNotes());
            }
            if (meta.length() == 0) {
                binding.tvGoalMeta.setVisibility(View.GONE);
            } else {
                binding.tvGoalMeta.setVisibility(View.VISIBLE);
                binding.tvGoalMeta.setText(meta.toString());
            }

            binding.btnEditGoal.setOnClickListener(v -> listener.onEdit(goal));
            binding.btnDeleteGoal.setOnClickListener(v -> listener.onDelete(goal));
        }
    }
}
