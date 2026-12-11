package com.football.model;

/**
 * Medical / Health Coach with exclusive authority to update protected medical notes
 * on Players and Staff via ClubMember#setMedicalCondition(String).
 */
public class HealthCoach extends Coach {

    private String medicalCertId;
    private String specialization;

    public HealthCoach() {
        super();
    }

    public HealthCoach(String userId, String name, String email, String passwordHash,
                       int age, String sex, String medicalCondition,
                       String coachId, String designation,
                       String medicalCertId, String specialization) {
        super(userId, name, email, passwordHash, age, sex, medicalCondition, coachId, designation);
        this.medicalCertId = medicalCertId;
        this.specialization = specialization;
    }

    /**
     * Updates a player's protected medical condition notes.
     */
    public void updatePlayerHealthNotes(Player player, String notes) {
        if (player != null) {
            player.setMedicalCondition(notes);
        }
    }

    /**
     * Updates a staff member's protected medical condition notes.
     */
    public void updateStaffMedicalInfo(Staff staff, String notes) {
        if (staff != null) {
            staff.setMedicalCondition(notes);
        }
    }

    /**
     * Evaluates whether a player is medically fit to play based on their medical notes.
     */
    public boolean evaluatePlayerFitness(Player player) {
        if (player == null) {
            return false;
        }
        String condition = player.getMedicalCondition();
        if (condition == null || condition.isBlank()) {
            return true;
        }
        String lower = condition.toLowerCase();
        return !(lower.contains("injur")
                || lower.contains("unfit")
                || lower.contains("surgery")
                || lower.contains("fracture")
                || lower.contains("strain")
                || lower.contains("recover"));
    }

    public String getMedicalCertId() {
        return medicalCertId;
    }

    public void setMedicalCertId(String medicalCertId) {
        this.medicalCertId = medicalCertId;
    }

    public String getSpecialization() {
        return specialization;
    }

    public void setSpecialization(String specialization) {
        this.specialization = specialization;
    }
}
