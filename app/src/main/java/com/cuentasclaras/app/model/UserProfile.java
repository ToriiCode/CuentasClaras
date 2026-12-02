package com.cuentasclaras.app.model;

/**
 * Modelo del perfil local almacenado en SQLite (incluye la ruta interna de la foto de perfil).
 */
public class UserProfile {

    private String userId;
    private String displayName;
    private String email;
    private String photoPath;
    private String currencyCode;
    private long updatedAt;

    public UserProfile(String userId, String displayName, String email,
                       String photoPath, String currencyCode, long updatedAt) {
        this.userId = userId;
        this.displayName = displayName;
        this.email = email;
        this.photoPath = photoPath;
        this.currencyCode = currencyCode != null ? currencyCode : "CLP";
        this.updatedAt = updatedAt;
    }

    public String getUserId() { return userId; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getEmail() { return email; }
    public String getPhotoPath() { return photoPath; }
    public void setPhotoPath(String photoPath) { this.photoPath = photoPath; }
    public String getCurrencyCode() { return currencyCode; }
    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
}
