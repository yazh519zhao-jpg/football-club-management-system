package com.football.model;

import java.util.Objects;

/**
 * Abstract base class for all authenticated users in the system.
 */
public abstract class User {

    private String userId;
    private String name;
    private String email;
    private String passwordHash;
    private boolean isEmailValidated;

    public User() {
    }

    public User(String userId, String name, String email, String passwordHash) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.isEmailValidated = false;
    }

    /**
     * Checks that required registration fields are provided.
     */
    public boolean register() {
        return name != null && !name.isBlank()
                && email != null && email.contains("@")
                && passwordHash != null && !passwordHash.isBlank();
    }

    /**
     * Validates the user's email address with a verification token.
     */
    public boolean validateEmail(String token) {
        if (token != null && !token.isBlank()) {
            this.isEmailValidated = true;
            return true;
        }
        return false;
    }

    /**
     * Authenticates the user using email and password.
     * Requires the email address to be validated first.
     */
    public boolean login(String email, String password) {
        if (!isEmailValidated || email == null || password == null) {
            return false;
        }
        return Objects.equals(this.email, email) && Objects.equals(this.passwordHash, password);
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public boolean isEmailValidated() {
        return isEmailValidated;
    }

    public void setEmailValidated(boolean emailValidated) {
        this.isEmailValidated = emailValidated;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{userId='" + userId + "', name='" + name + "', email='" + email + "'}";
    }
}
