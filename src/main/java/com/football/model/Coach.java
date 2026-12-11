package com.football.model;

import java.util.Collections;
import java.util.List;

/**
 * Abstract base class for coaching roles (TeamCoach, SubCoach, HealthCoach).
 * Split into specialized subclasses to enforce role-based responsibility boundaries.
 */
public abstract class Coach extends ClubMember {

    private String coachId;
    private String designation;
    private Team assignedTeam;

    public Coach() {
        super();
    }

    public Coach(String userId, String name, String email, String passwordHash,
                 int age, String sex, String medicalCondition,
                 String coachId, String designation) {
        super(userId, name, email, passwordHash, age, sex, medicalCondition);
        this.coachId = coachId;
        this.designation = designation;
    }

    /**
     * Returns the Team currently assigned to this coach.
     */
    public Team viewAssignedTeam() {
        return assignedTeam;
    }

    /**
     * Reviews the career history log of a given Player.
     */
    public List<String> reviewPlayerHistory(Player player) {
        if (player == null) {
            return Collections.emptyList();
        }
        return player.getPlayerHistory();
    }

    /**
     * Reviews the tournaments associated with this coach's assigned team.
     */
    public List<Tournament> reviewTournamentHistory() {
        if (assignedTeam == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(assignedTeam.getTournaments());
    }

    public String getCoachId() {
        return coachId;
    }

    public void setCoachId(String coachId) {
        this.coachId = coachId;
    }

    public String getDesignation() {
        return designation;
    }

    public void setDesignation(String designation) {
        this.designation = designation;
    }

    public Team getAssignedTeam() {
        return assignedTeam;
    }

    public void setAssignedTeam(Team assignedTeam) {
        this.assignedTeam = assignedTeam;
    }
}
