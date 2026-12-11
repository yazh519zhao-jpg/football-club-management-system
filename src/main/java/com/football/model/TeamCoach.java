package com.football.model;

/**
 * Head / Team Coach responsible for managing team roster and tactical formations.
 */
public class TeamCoach extends Coach {

    private String tacticalPhilosophy;

    public TeamCoach() {
        super();
    }

    public TeamCoach(String userId, String name, String email, String passwordHash,
                     int age, String sex, String medicalCondition,
                     String coachId, String designation, String tacticalPhilosophy) {
        super(userId, name, email, passwordHash, age, sex, medicalCondition, coachId, designation);
        this.tacticalPhilosophy = tacticalPhilosophy;
    }

    /**
     * Adds a player to the specified team's roster.
     */
    public void addPlayerToTeam(Player player, Team team) {
        if (team != null && player != null) {
            team.addPlayer(player);
        }
    }

    /**
     * Removes a player from the specified team's roster.
     */
    public void removePlayerFromTeam(Player player, Team team) {
        if (team != null && player != null) {
            team.removePlayer(player);
        }
    }

    /**
     * Updates the tactical formation of the specified team (e.g., "4-3-3").
     */
    public void editTeamFormation(Team team, String formation) {
        if (team != null && formation != null && !formation.isBlank()) {
            team.setFormation(formation);
        }
    }

    public String getTacticalPhilosophy() {
        return tacticalPhilosophy;
    }

    public void setTacticalPhilosophy(String tacticalPhilosophy) {
        this.tacticalPhilosophy = tacticalPhilosophy;
    }
}
