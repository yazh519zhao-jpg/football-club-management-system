package com.football.model;

/**
 * Disciplinary card record issued during a Match (Composition with Match, 0..* per Player).
 */
public class CardRecord {

    private String cardId;
    private CardType cardType;
    private int minuteIssued;
    private String reason;
    private Player player;

    public CardRecord() {
    }

    public CardRecord(String cardId, CardType cardType, int minuteIssued, String reason) {
        this.cardId = cardId;
        this.cardType = cardType;
        this.minuteIssued = minuteIssued;
        this.reason = reason;
    }

    public CardRecord(String cardId, CardType cardType, int minuteIssued, String reason, Player player) {
        this(cardId, cardType, minuteIssued, reason);
        this.player = player;
    }

    /**
     * Returns a concise human-readable summary of this card record.
     */
    public String getCardSummary() {
        String playerInfo = (player != null && player.getName() != null)
                ? " - " + player.getName()
                : "";
        String reasonInfo = (reason != null && !reason.isBlank())
                ? " (" + reason + ")"
                : "";
        return "[" + minuteIssued + "'] " + cardType + playerInfo + reasonInfo;
    }

    public String getCardId() {
        return cardId;
    }

    public void setCardId(String cardId) {
        this.cardId = cardId;
    }

    public CardType getCardType() {
        return cardType;
    }

    public void setCardType(CardType cardType) {
        this.cardType = cardType;
    }

    public int getMinuteIssued() {
        return minuteIssued;
    }

    public void setMinuteIssued(int minuteIssued) {
        this.minuteIssued = minuteIssued;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public Player getPlayer() {
        return player;
    }

    public void setPlayer(Player player) {
        this.player = player;
    }

    @Override
    public String toString() {
        return getCardSummary();
    }
}
