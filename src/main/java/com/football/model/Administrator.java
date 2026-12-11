package com.football.model;

/**
 * System Administrator responsible for user access permissions, staff CRUD oversight,
 * tournament & fixture management, and deleting outdated records.
 */
public class Administrator extends User {

    public Administrator() {
        super();
    }

    public Administrator(String userId, String name, String email, String passwordHash) {
        super(userId, name, email, passwordHash);
    }

    /**
     * Manages access role assignment for a given user ID.
     */
    public void manageUserAccess(String userId, String role) {
        if (userId == null || userId.isBlank() || role == null || role.isBlank()) {
            throw new IllegalArgumentException("User ID and role must not be blank.");
        }
        // Persistence and role update will be coordinated by the service layer.
    }

    /**
     * Performs administrative CRUD management on a club Staff record.
     */
    public void manageStaffCRUD(Staff staff) {
        if (staff == null) {
            throw new IllegalArgumentException("Staff must not be null.");
        }
        // Persistence and CRUD operations will be coordinated by the service layer.
    }

    /**
     * Manages a Tournament and its Match fixtures.
     */
    public void manageTournamentAndFixtures(Tournament tournament) {
        if (tournament == null) {
            throw new IllegalArgumentException("Tournament must not be null.");
        }
        // Fixture scheduling and updates will be coordinated by the service layer.
    }

    /**
     * Deletes an outdated record identified by its record ID.
     */
    public void deleteOutdatedRecord(String recordId) {
        if (recordId == null || recordId.isBlank()) {
            throw new IllegalArgumentException("Record ID must not be blank.");
        }
        // Record removal will be coordinated by the service layer.
    }
}
