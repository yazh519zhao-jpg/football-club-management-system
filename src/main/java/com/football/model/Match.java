package com.football.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Football match fixture owned by a Tournament (Composition) and containing CardRecords (Composition).
 */
public class Match {

    private String matchId;
    private LocalDateTime matchDateTime;
    private String matchType;
    private String stadiumArea;
    private String opponentName;
    private int goalsFor;
    private int goalsAgainst;
    private MatchStatus resultStatus;

    private Tournament tournament;
    private Team team;
    private Referee referee;
    private final List<CardRecord> cardRecords = new ArrayList<>(); // Composition (1 to 0..*)

    public Match() {
        this.resultStatus = MatchStatus.PENDING;
    }

    public Match(String matchId, LocalDateTime matchDateTime, String matchType,
                 String stadiumArea, String opponentName) {
        this.matchId = matchId;
        this.matchDateTime = matchDateTime;
        this.matchType = matchType;
        this.stadiumArea = stadiumArea;
        this.opponentName = opponentName;
        this.goalsFor = 0;
        this.goalsAgainst = 0;
        this.resultStatus = MatchStatus.PENDING;
    }

    /**
     * Updates the final match score and computes the corresponding MatchStatus.
     */
    public void updateScore(int goalsFor, int goalsAgainst) {
        this.goalsFor = goalsFor;
        this.goalsAgainst = goalsAgainst;
        if (goalsFor > goalsAgainst) {
            this.resultStatus = MatchStatus.WIN;
        } else if (goalsFor < goalsAgainst) {
            this.resultStatus = MatchStatus.LOSS;
        } else {
            this.resultStatus = MatchStatus.DRAW;
        }
    }

    /**
     * Adds a disciplinary card record to this match's composed card list.
     */
    public void addCardRecord(CardRecord card) {
        if (card != null && !cardRecords.contains(card)) {
            cardRecords.add(card);
        }
    }

    /**
     * Composition helper: creates and registers a CardRecord owned by this Match.
     */
    public CardRecord createCardRecord(String cardId, CardType cardType, int minuteIssued,
                                       String reason, Player player) {
        CardRecord card = new CardRecord(cardId, cardType, minuteIssued, reason, player);
        addCardRecord(card);
        if (player != null) {
            player.addCardRecord(card);
        }
        return card;
    }

    /**
     * Returns an unmodifiable view of this match's card records.
     */
    public List<CardRecord> getCardRecords() {
        return Collections.unmodifiableList(cardRecords);
    }

    /**
     * Clears composed card records (called when a match is deleted).
     */
    public void clearCardRecords() {
        cardRecords.clear();
    }

    public String getMatchId() {
        return matchId;
    }

    public void setMatchId(String matchId) {
        this.matchId = matchId;
    }

    public LocalDateTime getMatchDateTime() {
        return matchDateTime;
    }

    public void setMatchDateTime(LocalDateTime matchDateTime) {
        this.matchDateTime = matchDateTime;
    }

    public String getMatchType() {
        return matchType;
    }

    public void setMatchType(String matchType) {
        this.matchType = matchType;
    }

    public String getStadiumArea() {
        return stadiumArea;
    }

    public void setStadiumArea(String stadiumArea) {
        this.stadiumArea = stadiumArea;
    }

    public String getOpponentName() {
        return opponentName;
    }

    public void setOpponentName(String opponentName) {
        this.opponentName = opponentName;
    }

    public int getGoalsFor() {
        return goalsFor;
    }

    public void setGoalsFor(int goalsFor) {
        this.goalsFor = goalsFor;
    }

    public int getGoalsAgainst() {
        return goalsAgainst;
    }

    public void setGoalsAgainst(int goalsAgainst) {
        this.goalsAgainst = goalsAgainst;
    }

    public MatchStatus getResultStatus() {
        return resultStatus;
    }

    public void setResultStatus(MatchStatus resultStatus) {
        this.resultStatus = resultStatus;
    }

    public Tournament getTournament() {
        return tournament;
    }

    public void setTournament(Tournament tournament) {
        this.tournament = tournament;
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public Referee getReferee() {
        return referee;
    }

    public void setReferee(Referee referee) {
        this.referee = referee;
    }

    @Override
    public String toString() {
        return "Match{matchId='" + matchId + "', vs '" + opponentName + "', score="
                + goalsFor + "-" + goalsAgainst + ", status=" + resultStatus + "}";
    }
}
