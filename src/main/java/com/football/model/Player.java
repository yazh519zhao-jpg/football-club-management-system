package com.football.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Football player who is a ClubMember and can be allotted to a Team,
 * receive disciplinary CardRecords, and maintain a TransferRecord history.
 */
public class Player extends ClubMember {

    private String playerId;
    private LocalDate dateOfBirth;
    private PlayerPosition position;
    private double height;
    private double weight;
    private double rating;
    private String location;
    private String playerDescription;
    private final List<String> playerHistory = new ArrayList<>();

    private Team team;
    private final List<TransferRecord> transferHistory = new ArrayList<>(); // 0..* transfers
    private final List<CardRecord> cardRecords = new ArrayList<>();         // 0..* cards received

    public Player() {
        super();
    }

    public Player(String userId, String name, String email, String passwordHash,
                  int age, String sex, String medicalCondition,
                  String playerId, LocalDate dateOfBirth, PlayerPosition position,
                  double height, double weight, double rating, String location, String playerDescription) {
        super(userId, name, email, passwordHash, age, sex, medicalCondition);
        this.playerId = playerId;
        this.dateOfBirth = dateOfBirth;
        this.position = position;
        this.height = height;
        this.weight = weight;
        this.rating = rating;
        this.location = location;
        this.playerDescription = playerDescription;
    }

    /**
     * Returns the list of tournaments in which this player's current team participates.
     */
    public List<Tournament> viewTournamentDetails() {
        if (team == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(team.getTournaments());
    }

    /**
     * Returns an unmodifiable view of this player's career transfer history.
     */
    public List<TransferRecord> viewTransferHistory() {
        return Collections.unmodifiableList(transferHistory);
    }

    public void addTransferRecord(TransferRecord record) {
        if (record != null && !transferHistory.contains(record)) {
            transferHistory.add(record);
            if (record.getPlayer() != this) {
                record.setPlayer(this);
            }
        }
    }

    public void addCardRecord(CardRecord card) {
        if (card != null && !cardRecords.contains(card)) {
            cardRecords.add(card);
        }
    }

    public List<CardRecord> getCardRecords() {
        return Collections.unmodifiableList(cardRecords);
    }

    public void addPlayerHistoryEntry(String entry) {
        if (entry != null && !entry.isBlank()) {
            playerHistory.add(entry);
        }
    }

    public List<String> getPlayerHistory() {
        return Collections.unmodifiableList(playerHistory);
    }

    public String getPlayerId() {
        return playerId;
    }

    public void setPlayerId(String playerId) {
        this.playerId = playerId;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public PlayerPosition getPosition() {
        return position;
    }

    public void setPosition(PlayerPosition position) {
        this.position = position;
    }

    public double getHeight() {
        return height;
    }

    public void setHeight(double height) {
        this.height = height;
    }

    public double getWeight() {
        return weight;
    }

    public void setWeight(double weight) {
        this.weight = weight;
    }

    public double getRating() {
        return rating;
    }

    public void setRating(double rating) {
        this.rating = rating;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getPlayerDescription() {
        return playerDescription;
    }

    public void setPlayerDescription(String playerDescription) {
        this.playerDescription = playerDescription;
    }

    public Team getTeam() {
        return team;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    @Override
    public String toString() {
        return "Player{playerId='" + playerId + "', name='" + getName()
                + "', position=" + position + ", rating=" + rating + "}";
    }
}
