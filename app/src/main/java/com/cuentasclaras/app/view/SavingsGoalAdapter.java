package com.cuentasclaras.app.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.cuentasclaras.app.databinding.ItemSavingsGoalBinding;
import com.cuentasclaras.app.model.SavingsGoal;
import com.cuentasclaras.app.util.FinanceUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Adaptador de RecyclerView para metas de ahorro (Firestore).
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
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemSavingsGoalBinding.inflate(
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
        private final ItemSavingsGoalBinding binding;

        ViewHolder(ItemSavingsGoalBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SavingsGoal g) {
            int pct = g.getProgressPercent();
            binding.tvGoalTitle.setText(g.getTitle());
            binding.tvGoalPercent.setText(pct + "%");
            binding.tvGoalAmounts.setText("Ahorrado: " + FinanceUtils.formatCurrency(g.getCurrentAmount())
                    + " / Meta: " + FinanceUtils.formatCurrency(g.getTargetAmount()));
            binding.pbGoalProgress.setProgress(pct);

            StringBuilder meta = new StringBuilder();
            if (!g.getDeadline().isEmpty()) meta.append("Fecha objetivo: ").append(g.getDeadline());
            if (!g.getNotes().isEmpty()) {
                if (meta.length() > 0) meta.append(" · ");
                meta.append(g.getNotes());
            }
            binding.tvGoalMeta.setVisibility(meta.length() == 0 ? View.GONE : View.VISIBLE);
            binding.tvGoalMeta.setText(meta.toString());

            binding.btnEditGoal.setOnClickListener(v -> listener.onEdit(g));
            binding.btnDeleteGoal.setOnClickListener(v -> listener.onDelete(g));
        }
    }
}
