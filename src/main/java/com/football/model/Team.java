package com.football.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Football team aggregating Players (0..*), Coaches (1..*), an optional Captain (0..1),
 * and participating in Matches (0..*).
 * Because Team uses Aggregation for Players and Coaches, deleting a Team does not destroy them.
 */
public class Team {

    private String teamId;
    private String teamName;
    private String teamCategory;
    private String formation;
    private int wins;
    private int losses;
    private int draws;
    private int goalsScored;
    private int goalsConceded;
    private TeamStatus status;

    private final List<Player> players = new ArrayList<>(); // Aggregation: allotted players (0..*)
    private Player captain;                                 // Association: captain (0..1)
    private final List<Coach> coaches = new ArrayList<>();  // Aggregation: allotted coaches (1..*)
    private final List<Match> matches = new ArrayList<>();  // Association: participates in (0..*)

    public Team() {
        this.status = TeamStatus.PENDING;
    }

    public Team(String teamId, String teamName, String teamCategory, String formation, TeamStatus status) {
        this.teamId = teamId;
        this.teamName = teamName;
        this.teamCategory = teamCategory;
        this.formation = formation;
        this.status = (status != null) ? status : TeamStatus.PENDING;
    }

    /**
     * Calculates the win ratio (wins / total played matches), returning 0.0 if no matches played.
     */
    public double calculateWinRatio() {
        int totalMatches = wins + losses + draws;
        if (totalMatches == 0) {
            return 0.0;
        }
        return (double) wins / totalMatches;
    }

    /**
     * Returns an unmodifiable list of the active squad players allotted to this team.
     */
    public List<Player> getActivePlayers() {
        return Collections.unmodifiableList(players);
    }

    /**
     * Aggregation: adds an externally created Player to this team's roster.
     */
    public void addPlayer(Player player) {
        if (player != null && !players.contains(player)) {
            players.add(player);
            if (player.getTeam() != this) {
                player.setTeam(this);
            }
        }
    }

    /**
     * Aggregation: removes a Player from this team without destroying the Player object.
     */
    public void removePlayer(Player player) {
        if (player != null && players.remove(player)) {
            if (captain == player) {
                captain = null;
            }
            if (player.getTeam() == this) {
                player.setTeam(null);
            }
        }
    }

    /**
     * Aggregation: assigns a Coach to this team.
     */
    public void addCoach(Coach coach) {
        if (coach != null && !coaches.contains(coach)) {
            coaches.add(coach);
            if (coach.viewAssignedTeam() != this) {
                coach.setAssignedTeam(this);
            }
        }
    }

    /**
     * Aggregation: removes a Coach from this team without destroying the Coach object.
     */
    public void removeCoach(Coach coach) {
        if (coach != null && coaches.remove(coach)) {
            if (coach.viewAssignedTeam() == this) {
                coach.setAssignedTeam(null);
            }
        }
    }

    public List<Coach> getCoaches() {
        return Collections.unmodifiableList(coaches);
    }

    public void addMatch(Match match) {
        if (match != null && !matches.contains(match)) {
            matches.add(match);
            if (match.getTeam() != this) {
                match.setTeam(this);
            }
        }
    }

    public List<Match> getMatches() {
        return Collections.unmodifiableList(matches);
    }

    /**
     * Collects all distinct Tournaments this team has participated in via its matches.
     */
    public List<Tournament> getTournaments() {
        Set<Tournament> tournaments = new LinkedHashSet<>();
        for (Match match : matches) {
            if (match.getTournament() != null) {
                tournaments.add(match.getTournament());
            }
        }
        return new ArrayList<>(tournaments);
    }

    /**
     * Updates cumulative team statistics from a completed match score.
     */
    public void recordMatchResult(int goalsFor, int goalsAgainst) {
        this.goalsScored += goalsFor;
        this.goalsConceded += goalsAgainst;
        if (goalsFor > goalsAgainst) {
            this.wins++;
        } else if (goalsFor < goalsAgainst) {
            this.losses++;
        } else {
            this.draws++;
        }
    }

    public Player getCaptain() {
        return captain;
    }

    public void setCaptain(Player captain) {
        if (captain != null && !players.contains(captain)) {
            addPlayer(captain);
        }
        this.captain = captain;
    }

    public String getTeamId() {
        return teamId;
    }

    public void setTeamId(String teamId) {
        this.teamId = teamId;
    }

    public String getTeamName() {
        return teamName;
    }

    public void setTeamName(String teamName) {
        this.teamName = teamName;
    }

    public String getTeamCategory() {
        return teamCategory;
    }

    public void setTeamCategory(String teamCategory) {
        this.teamCategory = teamCategory;
    }

    public String getFormation() {
        return formation;
    }

    public void setFormation(String formation) {
        this.formation = formation;
    }

    public int getWins() {
        return wins;
    }

    public void setWins(int wins) {
        this.wins = wins;
    }

    public int getLosses() {
        return losses;
    }

    public void setLosses(int losses) {
        this.losses = losses;
    }

    public int getDraws() {
        return draws;
    }

    public void setDraws(int draws) {
        this.draws = draws;
    }

    public int getGoalsScored() {
        return goalsScored;
    }

    public void setGoalsScored(int goalsScored) {
        this.goalsScored = goalsScored;
    }

    public int getGoalsConceded() {
        return goalsConceded;
    }

    public void setGoalsConceded(int goalsConceded) {
        this.goalsConceded = goalsConceded;
    }

    public TeamStatus getStatus() {
        return status;
    }

    public void setStatus(TeamStatus status) {
        this.status = status;
    }

    @Override
    public String toString() {
        return "Team{teamId='" + teamId + "', name='" + teamName + "', formation='" + formation
                + "', status=" + status + ", players=" + players.size() + "}";
    }
}
