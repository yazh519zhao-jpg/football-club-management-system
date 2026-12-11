package com.football.repository;

import com.football.model.CardRecord;
import com.football.model.Coach;
import com.football.model.Contract;
import com.football.model.Match;
import com.football.model.Player;
import com.football.model.Staff;
import com.football.model.Team;
import com.football.model.Tournament;
import com.football.model.TransferRecord;
import com.football.model.User;

import java.util.List;

/**
 * Clean persistence contract separating business services from the storage backend.
 * Currently implemented in-memory by DataStore; can be backed by Google Cloud SQL (PostgreSQL JDBC) later.
 */
public interface DataRepository {

    List<User> getUsers();

    List<Team> getTeams();

    List<Player> getPlayers();

    List<Coach> getCoaches();

    List<Staff> getStaffList();

    List<Tournament> getTournaments();

    List<Match> getMatches();

    List<TransferRecord> getTransferRecords();

    List<CardRecord> getCardRecords();

    List<Contract> getContracts();

    /**
     * Hook for loading data from external persistence (e.g., PostgreSQL).
     */
    void loadAll();

    /**
     * Hook for saving changes to external persistence (e.g., PostgreSQL).
     */
    void saveAll();
}
