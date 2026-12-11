package com.football.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Football tournament that owns its Match fixtures (Composition: 1 to 1..*).
 * Deleting a Tournament deletes its owned Matches and their CardRecords.
 */
public class Tournament {

    private String tournamentId;
    private String tournamentName;
    private String format;
    private String season;
    private final List<Match> matches = new ArrayList<>(); // Composition (1 to 1..*)

    public Tournament() {
    }

    public Tournament(String tournamentId, String tournamentName, String format, String season) {
        this.tournamentId = tournamentId;
        this.tournamentName = tournamentName;
        this.format = format;
        this.season = season;
    }

    /**
     * Returns an unmodifiable view of all match fixtures in this tournament.
     */
    public List<Match> getFixtures() {
        return Collections.unmodifiableList(matches);
    }

    /**
     * Composition method: creates a new Match directly inside this Tournament.
     */
    public Match createMatch(String matchId, LocalDateTime matchDateTime, String matchType,
                             String stadiumArea, String opponentName) {
        Match match = new Match(matchId, matchDateTime, matchType, stadiumArea, opponentName);
        match.setTournament(this);
        matches.add(match);
        return match;
    }

    /**
     * Adds an existing Match instance to this Tournament and sets its parent link.
     */
    public void addMatch(Match match) {
        if (match != null && !matches.contains(match)) {
            match.setTournament(this);
            matches.add(match);
        }
    }

    /**
     * Removes a match from this tournament and clears its composed card records.
     */
    public void removeMatch(Match match) {
        if (match != null && matches.remove(match)) {
            match.clearCardRecords();
            match.setTournament(null);
        }
    }

    public String getTournamentId() {
        return tournamentId;
    }

    public void setTournamentId(String tournamentId) {
        this.tournamentId = tournamentId;
    }

    public String getTournamentName() {
        return tournamentName;
    }

    public void setTournamentName(String tournamentName) {
        this.tournamentName = tournamentName;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public String getSeason() {
        return season;
    }

    public void setSeason(String season) {
        this.season = season;
    }

    @Override
    public String toString() {
        return "Tournament{tournamentId='" + tournamentId + "', name='" + tournamentName
                + "', season='" + season + "', fixtures=" + matches.size() + "}";
    }
}
