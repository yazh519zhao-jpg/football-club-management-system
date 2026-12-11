package com.football.service;

import com.football.model.Administrator;
import com.football.model.CardRecord;
import com.football.model.CardType;
import com.football.model.Match;
import com.football.model.MatchStatus;
import com.football.model.Player;
import com.football.model.Referee;
import com.football.model.Team;
import com.football.model.Tournament;
import com.football.model.User;
import com.football.repository.DataStore;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Business service for Tournament & Fixture Management (Administrator),
 * Match Result Recording (Referee), and Disciplinary Card Issuance (Referee).
 * Covers FR-11, FR-12, FR-13, NFR-01, and NFR-05.
 */
public class TournamentService {

    private final DataStore dataStore;

    public TournamentService() {
        this(DataStore.getInstance());
    }

    public TournamentService(DataStore dataStore) {
        this.dataStore = dataStore;
    }

    // =========================================================================
    // 1. Tournament & Fixture Management (FR-11 — Administrator only)
    // =========================================================================

    public List<Tournament> getAllTournaments() {
        return Collections.unmodifiableList(new ArrayList<>(dataStore.getTournaments()));
    }

    public List<Match> getAllMatches() {
        return Collections.unmodifiableList(new ArrayList<>(dataStore.getMatches()));
    }

    public List<Match> getFixtures(Tournament tournament) {
        if (tournament == null) {
            return Collections.emptyList();
        }
        return tournament.getFixtures();
    }

    public Tournament createTournament(User actor, Tournament tournament) {
        Administrator admin = requireAdministrator(actor);
        admin.manageTournamentAndFixtures(tournament);

        if (tournament.getTournamentId() == null || tournament.getTournamentId().isBlank()) {
            tournament.setTournamentId(dataStore.nextId("TRN"));
        }
        if (!dataStore.getTournaments().contains(tournament)) {
            dataStore.getTournaments().add(tournament);
        }
        dataStore.saveAll();
        return tournament;
    }

    public void updateTournament(User actor, Tournament tournament) {
        Administrator admin = requireAdministrator(actor);
        admin.manageTournamentAndFixtures(tournament);
        dataStore.saveAll();
    }

    /**
     * Deletes a tournament while respecting Composition:
     * All owned Matches and their CardRecords are deleted together with the Tournament.
     */
    public boolean deleteTournament(User actor, String tournamentId) {
        requireAdministrator(actor);
        Tournament target = findTournamentById(tournamentId);
        if (target == null) {
            return false;
        }
        for (Match match : new ArrayList<>(target.getFixtures())) {
            dataStore.getCardRecords().removeAll(match.getCardRecords());
            target.removeMatch(match);
            dataStore.getMatches().remove(match);
        }
        boolean removed = dataStore.getTournaments().remove(target);
        if (removed) {
            dataStore.saveAll();
        }
        return removed;
    }

    /**
     * FR-11: Creates and schedules a new Match fixture inside a Tournament (Composition).
     */
    public Match scheduleMatch(User actor, Tournament tournament, Team team, Referee referee,
                               LocalDateTime matchDateTime, String matchType,
                               String stadiumArea, String opponentName) {
        Administrator admin = requireAdministrator(actor);
        admin.manageTournamentAndFixtures(tournament);
        if (team == null || matchDateTime == null || opponentName == null || opponentName.isBlank()) {
            throw new IllegalArgumentException("Team, match date/time, and opponent name are required.");
        }

        String matchId = dataStore.nextId("M");
        Match match = tournament.createMatch(matchId, matchDateTime, matchType, stadiumArea, opponentName.trim());
        team.addMatch(match);
        match.setReferee(referee);

        dataStore.getMatches().add(match);
        dataStore.saveAll();
        return match;
    }

    public Tournament findTournamentById(String tournamentId) {
        for (Tournament tournament : dataStore.getTournaments()) {
            if (tournamentId != null && tournamentId.equals(tournament.getTournamentId())) {
                return tournament;
            }
        }
        return null;
    }

    public Match findMatchById(String matchId) {
        for (Match match : dataStore.getMatches()) {
            if (matchId != null && matchId.equals(match.getMatchId())) {
                return match;
            }
        }
        return null;
    }

    // =========================================================================
    // 2. Match Result Recording (FR-12 — Referee only)
    // =========================================================================

    /**
     * FR-12: Allows only a Referee to record final match goals and update MatchStatus (WIN/LOSS/DRAW).
     */
    public void recordMatchResult(User actor, Match match, int goalsFor, int goalsAgainst) {
        Referee referee = requireReferee(actor);
        if (match == null) {
            throw new IllegalArgumentException("Match must not be null.");
        }
        if (goalsFor < 0 || goalsAgainst < 0) {
            throw new IllegalArgumentException("Goals cannot be negative.");
        }

        if (match.getResultStatus() == MatchStatus.PENDING) {
            // First time recording result: updates match score/status AND team cumulative stats
            referee.recordMatchResult(match, goalsFor, goalsAgainst);
        } else {
            // Updating an already-completed match: update match score/status without double-counting team stats
            match.setReferee(referee);
            match.updateScore(goalsFor, goalsAgainst);
        }
        dataStore.saveAll();
    }

    // =========================================================================
    // 3. Disciplinary Card Recording (FR-13 & NFR-05 — Referee only)
    // =========================================================================

    /**
     * FR-13 & NFR-05: Allows only a Referee to issue a YELLOW, RED, or SECOND_YELLOW card
     * during a match, appending it to both the Match's and Player's historical card lists.
     */
    public CardRecord issueCard(User actor, Match match, Player player, CardType cardType,
                                int minute, String reason) {
        Referee referee = requireReferee(actor);
        if (match == null || player == null || cardType == null) {
            throw new IllegalArgumentException("Match, Player, and CardType must not be null.");
        }
        if (minute < 0 || minute > 130) {
            throw new IllegalArgumentException("Minute issued must be between 0 and 130.");
        }

        CardRecord card = referee.issueCard(match, player, cardType, minute);
        if (reason != null && !reason.isBlank()) {
            card.setReason(reason.trim());
        }

        // Append to global card history (never overwrite)
        if (!dataStore.getCardRecords().contains(card)) {
            dataStore.getCardRecords().add(card);
        }
        dataStore.saveAll();
        return card;
    }

    public List<CardRecord> getAllCardRecords() {
        return Collections.unmodifiableList(new ArrayList<>(dataStore.getCardRecords()));
    }

    public List<CardRecord> getMatchCards(Match match) {
        if (match == null) {
            return Collections.emptyList();
        }
        return match.getCardRecords();
    }

    public List<CardRecord> getPlayerCards(Player player) {
        if (player == null) {
            return Collections.emptyList();
        }
        return player.getCardRecords();
    }

    // =========================================================================
    // Role-Check Helpers (NFR-01)
    // =========================================================================

    private Administrator requireAdministrator(User actor) {
        if (!(actor instanceof Administrator)) {
            throw new SecurityException("Access denied: Only Administrator can manage tournaments and fixtures.");
        }
        return (Administrator) actor;
    }

    private Referee requireReferee(User actor) {
        if (!(actor instanceof Referee)) {
            throw new SecurityException("Access denied: Only Referee can record match results or issue cards.");
        }
        return (Referee) actor;
    }
}
