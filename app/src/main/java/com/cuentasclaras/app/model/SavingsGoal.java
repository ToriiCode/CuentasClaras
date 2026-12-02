package com.cuentasclaras.app.model;

import java.util.HashMap;
import java.util.Map;

/**
 * Modelo de meta de ahorro almacenada en Cloud Firestore (users/{uid}/savingsGoals).
 */
public class SavingsGoal {

    private String id;
    private String title;
    private double targetAmount;
    private double currentAmount;
    private String deadline;
    private String notes;
    private long updatedAt;

    public SavingsGoal() {
    }

    public SavingsGoal(String id, String title, double targetAmount, double currentAmount,
                       String deadline, String notes, long updatedAt) {
        this.id = id;
        this.title = title;
        this.targetAmount = targetAmount;
        this.currentAmount = currentAmount;
        this.deadline = deadline != null ? deadline : "";
        this.notes = notes != null ? notes : "";
        this.updatedAt = updatedAt;
    }

    /** Mapa exacto con las claves permitidas por firestore.rules (hasOnly). */
    public Map<String, Object> toFirestoreMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("title", title);
        map.put("targetAmount", targetAmount);
        map.put("currentAmount", currentAmount);
        map.put("deadline", deadline != null ? deadline : "");
        map.put("notes", notes != null ? notes : "");
        map.put("updatedAt", updatedAt);
        return map;
    }

    public int getProgressPercent() {
        if (targetAmount <= 0) return 0;
        int pct = (int) Math.round((currentAmount / targetAmount) * 100.0);
        return Math.max(0, Math.min(100, pct));
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public double getTargetAmount() { return targetAmount; }
    public double getCurrentAmount() { return currentAmount; }
    public String getDeadline() { return deadline != null ? deadline : ""; }
    public String getNotes() { return notes != null ? notes : ""; }
    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
}
