package com.cuentasclaras.app.data.remote.model;

import java.util.HashMap;
import java.util.Map;

/**
 * Modelo de presupuesto mensual almacenado en Cloud Firestore:
 * ruta users/{userId}/budgets/{budgetId}.
 */
public class Budget {

    private String id;
    private String month;
    private String category;
    private double limitAmount;
    private String notes;
    private long updatedAt;

    public Budget() {
    }

    public Budget(String id, String month, String category, double limitAmount, String notes, long updatedAt) {
        this.id = id;
        this.month = month;
        this.category = category;
        this.limitAmount = limitAmount;
        this.notes = notes != null ? notes : "";
        this.updatedAt = updatedAt;
    }

    /**
     * Construye el mapa exacto de campos permitidos por firestore.rules (hasOnly).
     */
    public Map<String, Object> toFirestoreMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("month", month);
        map.put("category", category);
        map.put("limitAmount", limitAmount);
        map.put("notes", notes != null ? notes : "");
        map.put("updatedAt", updatedAt);
        return map;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getMonth() {
        return month;
    }

    public void setMonth(String month) {
        this.month = month;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public double getLimitAmount() {
        return limitAmount;
    }

    public void setLimitAmount(double limitAmount) {
        this.limitAmount = limitAmount;
    }

    public String getNotes() {
        return notes != null ? notes : "";
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }
}
