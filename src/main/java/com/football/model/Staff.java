package com.football.model;

/**
 * Non-playing club staff member (e.g., logistics, operations, club support).
 */
public class Staff extends ClubMember {

    private String staffId;
    private String staffRole;
    private int leaveDays;
    private String description;

    public Staff() {
        super();
    }

    public Staff(String userId, String name, String email, String passwordHash,
                 int age, String sex, String medicalCondition,
                 String staffId, String staffRole, int leaveDays, String description) {
        super(userId, name, email, passwordHash, age, sex, medicalCondition);
        this.staffId = staffId;
        this.staffRole = staffRole;
        this.leaveDays = leaveDays;
        this.description = description;
    }

    /**
     * Requests a given number of leave days and deducts them if enough balance remains.
     */
    public boolean requestLeave(int days) {
        if (days > 0 && days <= leaveDays) {
            leaveDays -= days;
            return true;
        }
        return false;
    }

    public String getStaffId() {
        return staffId;
    }

    public void setStaffId(String staffId) {
        this.staffId = staffId;
    }

    public String getStaffRole() {
        return staffRole;
    }

    public void setStaffRole(String staffRole) {
        this.staffRole = staffRole;
    }

    public int getLeaveDays() {
        return leaveDays;
    }

    public void setLeaveDays(int leaveDays) {
        this.leaveDays = leaveDays;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    @Override
    public String toString() {
        return "Staff{staffId='" + staffId + "', name='" + getName()
                + "', staffRole='" + staffRole + "', leaveDays=" + leaveDays + "}";
    }
}
