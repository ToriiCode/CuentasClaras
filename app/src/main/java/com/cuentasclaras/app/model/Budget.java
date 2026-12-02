package com.cuentasclaras.app.model;

import java.util.HashMap;
import java.util.Map;

/**
 * Modelo de presupuesto mensual almacenado en Cloud Firestore (users/{uid}/budgets).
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

    /** Mapa exacto con las claves permitidas por firestore.rules (hasOnly). */
    public Map<String, Object> toFirestoreMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("month", month);
        map.put("category", category);
        map.put("limitAmount", limitAmount);
        map.put("notes", notes != null ? notes : "");
        map.put("updatedAt", updatedAt);
        return map;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMonth() { return month; }
    public String getCategory() { return category; }
    public double getLimitAmount() { return limitAmount; }
    public String getNotes() { return notes != null ? notes : ""; }
    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
}
