package com.football.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Match official who officiates Matches, records final results,
 * and creates/issues disciplinary CardRecords.
 */
public class Referee extends User {

    private String refereeId;
    private String certificationLevel;
    private final List<Match> officiatedMatches = new ArrayList<>(); // 0..* matches officiated

    public Referee() {
        super();
    }

    public Referee(String userId, String name, String email, String passwordHash,
                   String refereeId, String certificationLevel) {
        super(userId, name, email, passwordHash);
        this.refereeId = refereeId;
        this.certificationLevel = certificationLevel;
    }

    /**
     * Records the final score of a match and updates the participating team's statistics.
     */
    public void recordMatchResult(Match match, int goalsFor, int goalsAgainst) {
        if (match == null) {
            return;
        }
        match.setReferee(this);
        match.updateScore(goalsFor, goalsAgainst);
        if (match.getTeam() != null) {
            match.getTeam().recordMatchResult(goalsFor, goalsAgainst);
        }
        if (!officiatedMatches.contains(match)) {
            officiatedMatches.add(match);
        }
    }

    /**
     * Issues a disciplinary card to a player during a match.
     * Creates a new CardRecord, adds it to the Match (composition) and Player (receives).
     */
    public CardRecord issueCard(Match match, Player player, CardType type, int minute) {
        if (match == null || player == null || type == null) {
            throw new IllegalArgumentException("Match, player, and card type must not be null.");
        }
        String cardId = match.getMatchId() + "-C" + (match.getCardRecords().size() + 1);
        CardRecord card = new CardRecord(cardId, type, minute, "Issued by referee " + getName(), player);
        match.addCardRecord(card);
        player.addCardRecord(card);
        if (!officiatedMatches.contains(match)) {
            officiatedMatches.add(match);
        }
        return card;
    }

    public List<Match> getOfficiatedMatches() {
        return Collections.unmodifiableList(officiatedMatches);
    }

    public String getRefereeId() {
        return refereeId;
    }

    public void setRefereeId(String refereeId) {
        this.refereeId = refereeId;
    }

    public String getCertificationLevel() {
        return certificationLevel;
    }

    public void setCertificationLevel(String certificationLevel) {
        this.certificationLevel = certificationLevel;
    }
}
