package com.football.model;

/**
 * Assistant / Sub-Coach responsible for player scouting notes, rating suggestions,
 * and assisting tactical training sessions.
 */
public class SubCoach extends Coach {

    private String specialtyArea;

    public SubCoach() {
        super();
    }

    public SubCoach(String userId, String name, String email, String passwordHash,
                    int age, String sex, String medicalCondition,
                    String coachId, String designation, String specialtyArea) {
        super(userId, name, email, passwordHash, age, sex, medicalCondition, coachId, designation);
        this.specialtyArea = specialtyArea;
    }

    /**
     * Updates the tactical description/notes of a player.
     */
    public void editPlayerDescription(Player player, String desc) {
        if (player != null) {
            player.setPlayerDescription(desc);
        }
    }

    /**
     * Suggests and applies an updated performance rating for a player.
     */
    public void suggestPlayerRating(Player player, double rating) {
        if (player != null && rating >= 0.0 && rating <= 100.0) {
            player.setRating(rating);
        }
    }

    /**
     * Assists tactical training for a team by logging a training note for its active squad.
     */
    public void assistTacticalTraining(Team team) {
        if (team == null) {
            return;
        }
        String focus = (specialtyArea != null && !specialtyArea.isBlank()) ? specialtyArea : "General Tactics";
        for (Player player : team.getActivePlayers()) {
            player.addPlayerHistoryEntry("Completed tactical training (" + focus + ") with " + getName());
        }
    }

    public String getSpecialtyArea() {
        return specialtyArea;
    }

    public void setSpecialtyArea(String specialtyArea) {
        this.specialtyArea = specialtyArea;
    }
}
