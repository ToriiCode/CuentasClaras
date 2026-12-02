package com.cuentasclaras.app.data.local.model;

/**
 * Registro de movimiento dentro de la Bóveda de Ahorros local (SQLite):
 * puede ser un aporte de ahorro (DEPOSIT) o un retiro por emergencia (EMERGENCY_WITHDRAW).
 */
public class SavingsEntry {

    public static final String TYPE_DEPOSIT = "DEPOSIT";
    public static final String TYPE_EMERGENCY_WITHDRAW = "EMERGENCY_WITHDRAW";

    private long id;
    private String userId;
    private String entryType;
    private double amount;
    private String note;
    private long dateMillis;

    public SavingsEntry(long id, String userId, String entryType, double amount, String note, long dateMillis) {
        this.id = id;
        this.userId = userId;
        this.entryType = entryType;
        this.amount = amount;
        this.note = note != null ? note : "";
        this.dateMillis = dateMillis;
    }

    public boolean isDeposit() {
        return TYPE_DEPOSIT.equals(entryType);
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

    public String getEntryType() {
        return entryType;
    }

    public double getAmount() {
        return amount;
    }

    public String getNote() {
        return note;
    }

    public long getDateMillis() {
        return dateMillis;
    }
}
