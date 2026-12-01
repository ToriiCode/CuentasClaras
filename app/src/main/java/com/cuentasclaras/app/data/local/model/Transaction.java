package com.cuentasclaras.app.data.local.model;

/**
 * Modelo de dominio para un movimiento financiero (gasto o ingreso) almacenado localmente en SQLite.
 */
public class Transaction {

    public static final String TYPE_EXPENSE = "EXPENSE";
    public static final String TYPE_INCOME = "INCOME";

    private long id;
    private String userId;
    private String type;
    private double amount;
    private String category;
    private String description;
    private long dateMillis;
    private boolean recurring;
    private float worthItRating;
    private double latitude;
    private double longitude;
    private boolean hasLocation;

    public Transaction() {
    }

    public Transaction(long id, String userId, String type, double amount, String category,
                       String description, long dateMillis, boolean recurring, float worthItRating,
                       double latitude, double longitude, boolean hasLocation) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.amount = amount;
        this.category = category;
        this.description = description;
        this.dateMillis = dateMillis;
        this.recurring = recurring;
        this.worthItRating = worthItRating;
        this.latitude = latitude;
        this.longitude = longitude;
        this.hasLocation = hasLocation;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public boolean isExpense() {
        return TYPE_EXPENSE.equals(type);
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public long getDateMillis() {
        return dateMillis;
    }

    public void setDateMillis(long dateMillis) {
        this.dateMillis = dateMillis;
    }

    public boolean isRecurring() {
        return recurring;
    }

    public void setRecurring(boolean recurring) {
        this.recurring = recurring;
    }

    public float getWorthItRating() {
        return worthItRating;
    }

    public void setWorthItRating(float worthItRating) {
        this.worthItRating = worthItRating;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public boolean hasLocation() {
        return hasLocation;
    }

    public void setHasLocation(boolean hasLocation) {
        this.hasLocation = hasLocation;
    }
}
