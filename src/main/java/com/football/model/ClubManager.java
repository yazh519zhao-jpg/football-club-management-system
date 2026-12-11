package com.football.model;

/**
 * Club Manager responsible for managing teams, players, coaches, staff,
 * and initiating player transfers during the transfer window.
 */
public class ClubManager extends User {

    public ClubManager() {
        super();
    }

    public ClubManager(String userId, String name, String email, String passwordHash) {
        super(userId, name, email, passwordHash);
    }

    /**
     * Performs CRUD management on a Team entity.
     */
    public void manageTeamCRUD(Team team) {
        if (team == null) {
            throw new IllegalArgumentException("Team must not be null.");
        }
    }

    /**
     * Performs CRUD management on a Player entity.
     */
    public void managePlayerCRUD(Player player) {
        if (player == null) {
            throw new IllegalArgumentException("Player must not be null.");
        }
    }

    /**
     * Performs CRUD management on a Coach entity.
     */
    public void manageCoachCRUD(Coach coach) {
        if (coach == null) {
            throw new IllegalArgumentException("Coach must not be null.");
        }
    }

    /**
     * Performs CRUD management on a Staff entity.
     */
    public void manageStaffCRUD(Staff staff) {
        if (staff == null) {
            throw new IllegalArgumentException("Staff must not be null.");
        }
    }

    /**
     * Initiates and records a player buy or sale transfer transaction.
     */
    public void initiateTransfer(TransferRecord transfer) {
        if (transfer == null) {
            throw new IllegalArgumentException("TransferRecord must not be null.");
        }
        if (transfer.getSaleId() != null && !transfer.getSaleId().isBlank()) {
            transfer.recordSaleTransaction();
        } else if (transfer.getBuyId() != null && !transfer.getBuyId().isBlank()) {
            transfer.recordBuyTransaction();
        } else {
            transfer.setCompleted(true);
        }
    }
}
