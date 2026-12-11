package com.football.repository;

import com.football.model.Administrator;
import com.football.model.CardRecord;
import com.football.model.CardType;
import com.football.model.ClubManager;
import com.football.model.Coach;
import com.football.model.Contract;
import com.football.model.HealthCoach;
import com.football.model.Match;
import com.football.model.Player;
import com.football.model.PlayerPosition;
import com.football.model.Referee;
import com.football.model.Staff;
import com.football.model.SubCoach;
import com.football.model.Team;
import com.football.model.TeamCoach;
import com.football.model.TeamStatus;
import com.football.model.Tournament;
import com.football.model.TransferRecord;
import com.football.model.User;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Singleton data center coordinating live Google Cloud SQL (PostgreSQL JDBC) persistence
 * with automatic smooth fallback to Offline Demo Mode when Cloud SQL is unreachable.
 */
public class DataStore implements DataRepository {

    private static DataStore instance;

    private final PostgresRepository postgresRepository = new PostgresRepository();
    private boolean cloudConnected = false;

    private final List<User> users = new ArrayList<>();
    private final List<Team> teams = new ArrayList<>();
    private final List<Player> players = new ArrayList<>();
    private final List<Coach> coaches = new ArrayList<>();
    private final List<Staff> staffList = new ArrayList<>();
    private final List<Tournament> tournaments = new ArrayList<>();
    private final List<Match> matches = new ArrayList<>();
    private final List<TransferRecord> transferRecords = new ArrayList<>();
    private final List<CardRecord> cardRecords = new ArrayList<>();
    private final List<Contract> contracts = new ArrayList<>();

    private int idCounter = 100;

    private DataStore() {
        loadAll();
    }

    /**
     * Returns the single shared DataStore instance.
     */
    public static synchronized DataStore getInstance() {
        if (instance == null) {
            instance = new DataStore();
        }
        return instance;
    }

    /**
     * Returns true when live Google Cloud SQL persistence is active.
     */
    public boolean isCloudConnected() {
        return cloudConnected;
    }

    public String getStorageStatusLabel() {
        return cloudConnected ? "Cloud SQL Connected" : "Offline Demo Mode";
    }

    public String getLastStorageError() {
        return postgresRepository.getLastError();
    }

    /**
     * Pulls the latest synchronized state from Cloud SQL (or retries connection if offline).
     */
    public synchronized boolean refreshFromCloud() {
        loadAll();
        return cloudConnected;
    }

    /**
     * Generates a simple sequential ID with the given prefix (e.g., "P-101").
     */
    public synchronized String nextId(String prefix) {
        idCounter++;
        return prefix + "-" + idCounter;
    }

    /**
     * Resets all in-memory lists and reloads the default demo data.
     */
    public synchronized void resetToDemoData() {
        clearLocalLists();
        idCounter = 100;
        initDemoData();
        saveAll();
    }

    @Override
    public synchronized void loadAll() {
        DatabaseConfig.reloadConfig();

        if (DatabaseConfig.isConfigured()) {
            try {
                boolean isEmpty = postgresRepository.connectAndCheckEmpty();
                if (isEmpty) {
                    clearLocalLists();
                    idCounter = 100;
                    initDemoData();
                    postgresRepository.copyFrom(this);
                    postgresRepository.saveAll();
                    cloudConnected = postgresRepository.isConnected();
                    System.out.println("[Cloud SQL] Empty database detected: seeded initial demo dataset.");
                } else {
                    postgresRepository.loadAll();
                    copyFrom(postgresRepository);
                    syncIdCounterFromLoadedData();
                    cloudConnected = postgresRepository.isConnected();
                    System.out.println("[Cloud SQL] Loaded live data (" + users.size() + " users, "
                            + teams.size() + " teams, " + matches.size() + " matches).");
                }
                return;
            } catch (Exception ex) {
                cloudConnected = false;
                System.err.println("[Storage] Cloud SQL unavailable (" + ex.getMessage()
                        + "). Falling back to Offline Demo Mode.");
            }
        } else {
            cloudConnected = false;
        }

        if (users.isEmpty()) {
            clearLocalLists();
            idCounter = 100;
            initDemoData();
        }
    }

    @Override
    public synchronized void saveAll() {
        if (cloudConnected) {
            postgresRepository.copyFrom(this);
            postgresRepository.saveAll();
            cloudConnected = postgresRepository.isConnected();
        }
    }

    private void clearLocalLists() {
        users.clear();
        teams.clear();
        players.clear();
        coaches.clear();
        staffList.clear();
        tournaments.clear();
        matches.clear();
        transferRecords.clear();
        cardRecords.clear();
        contracts.clear();
    }

    private void copyFrom(DataRepository source) {
        clearLocalLists();
        users.addAll(source.getUsers());
        teams.addAll(source.getTeams());
        players.addAll(source.getPlayers());
        coaches.addAll(source.getCoaches());
        staffList.addAll(source.getStaffList());
        tournaments.addAll(source.getTournaments());
        matches.addAll(source.getMatches());
        transferRecords.addAll(source.getTransferRecords());
        cardRecords.addAll(source.getCardRecords());
        contracts.addAll(source.getContracts());
    }

    private void syncIdCounterFromLoadedData() {
        int maxId = 100;
        for (User u : users) {
            maxId = Math.max(maxId, extractTrailingNumber(u.getUserId()));
        }
        for (Team t : teams) {
            maxId = Math.max(maxId, extractTrailingNumber(t.getTeamId()));
        }
        for (Player p : players) {
            maxId = Math.max(maxId, extractTrailingNumber(p.getPlayerId()));
        }
        for (Coach c : coaches) {
            maxId = Math.max(maxId, extractTrailingNumber(c.getCoachId()));
        }
        for (Staff s : staffList) {
            maxId = Math.max(maxId, extractTrailingNumber(s.getStaffId()));
        }
        for (Contract c : contracts) {
            maxId = Math.max(maxId, extractTrailingNumber(c.getContractId()));
        }
        for (Tournament t : tournaments) {
            maxId = Math.max(maxId, extractTrailingNumber(t.getTournamentId()));
        }
        for (Match m : matches) {
            maxId = Math.max(maxId, extractTrailingNumber(m.getMatchId()));
        }
        for (TransferRecord tr : transferRecords) {
            maxId = Math.max(maxId, extractTrailingNumber(tr.getTransferId()));
        }
        idCounter = maxId;
    }

    private int extractTrailingNumber(String id) {
        if (id == null) {
            return 0;
        }
        int dash = id.lastIndexOf('-');
        if (dash < 0 || dash == id.length() - 1) {
            return 0;
        }
        try {
            return Integer.parseInt(id.substring(dash + 1));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    /**
     * Populates realistic demo data:
     * - 6 default login accounts (Admin, ClubManager, Referee, TeamCoach, SubCoach, HealthCoach)
     * - 2 Teams (Paris FC, Lyon United) with captains and coaches
     * - 7 Players (with active contracts and initial medical conditions)
     * - 2 Staff members
     * - 1 Tournament with 2 Matches (1 WIN + 1 PENDING), 1 CardRecord, and 1 TransferRecord
     */
    private void initDemoData() {
        // 1. Create the 6 primary default accounts (all email-validated for immediate login)
        Administrator admin = new Administrator("U-001", "Alice Martin", "admin@club.com", "123456");
        admin.setEmailValidated(true);

        ClubManager manager = new ClubManager("U-002", "Marc Dubois", "manager@club.com", "123456");
        manager.setEmailValidated(true);

        Referee referee = new Referee("U-003", "Pierre Laurent", "referee@club.com", "123456",
                "REF-001", "FIFA National Level 1");
        referee.setEmailValidated(true);

        TeamCoach parisHeadCoach = new TeamCoach(
                "U-004", "Didier Moreau", "coach@club.com", "123456",
                48, "Male", "Healthy",
                "C-001", "Head Coach", "High Pressing & Possession");
        parisHeadCoach.setEmailValidated(true);

        SubCoach parisSubCoach = new SubCoach(
                "U-005", "Lucas Bernard", "subcoach@club.com", "123456",
                36, "Male", "Healthy",
                "C-002", "Assistant Coach", "Set Pieces & Attacking Drills");
        parisSubCoach.setEmailValidated(true);

        HealthCoach parisHealthCoach = new HealthCoach(
                "U-006", "Dr. Claire Rossi", "doctor@club.com", "123456",
                41, "Female", "Healthy",
                "C-003", "Head Medical Coach", "MED-FR-2026", "Sports Medicine & Injury Rehab");
        parisHealthCoach.setEmailValidated(true);

        // Additional coach for the second team (Lyon United)
        TeamCoach lyonHeadCoach = new TeamCoach(
                "U-007", "Olivier Blanc", "lyoncoach@club.com", "123456",
                45, "Male", "Healthy",
                "C-004", "Head Coach", "Compact Counter-Attack");
        lyonHeadCoach.setEmailValidated(true);

        users.add(admin);
        users.add(manager);
        users.add(referee);
        users.add(parisHeadCoach);
        users.add(parisSubCoach);
        users.add(parisHealthCoach);
        users.add(lyonHeadCoach);

        coaches.add(parisHeadCoach);
        coaches.add(parisSubCoach);
        coaches.add(parisHealthCoach);
        coaches.add(lyonHeadCoach);

        // 2. Create 2 Teams
        Team parisFC = new Team("T-001", "Paris FC", "Senior Men", "4-3-3", TeamStatus.ACTIVE);
        Team lyonUnited = new Team("T-002", "Lyon United", "Senior Men", "4-4-2", TeamStatus.ACTIVE);

        parisFC.addCoach(parisHeadCoach);
        parisFC.addCoach(parisSubCoach);
        parisFC.addCoach(parisHealthCoach);
        lyonUnited.addCoach(lyonHeadCoach);

        teams.add(parisFC);
        teams.add(lyonUnited);

        // 3. Create 7 Players (4 in Paris FC covering all 4 positions, 3 in Lyon United)
        Player p1 = new Player(
                "U-101", "Hugo Lefevre", "hugo.lefevre@parisfc.com", "123456",
                27, "Male", "Healthy - Cleared for full match",
                "P-001", LocalDate.of(1999, 3, 14), PlayerPosition.MIDFIELDER,
                181.0, 75.5, 86.0, "Paris, France", "Composed box-to-box captain with strong passing range.");
        p1.setEmailValidated(true);
        p1.addPlayerHistoryEntry("Named Captain of Paris FC (2025-2026)");

        Player p2 = new Player(
                "U-102", "Karim Fontaine", "karim.fontaine@parisfc.com", "123456",
                24, "Male", "Healthy - Peak match fitness",
                "P-002", LocalDate.of(2002, 7, 22), PlayerPosition.FORWARD,
                179.0, 73.0, 89.5, "Paris, France", "Explosive striker with clinical finishing in the box.");
        p2.setEmailValidated(true);
        p2.addPlayerHistoryEntry("Top Scorer of Paris FC (18 goals in 2025-2026)");

        Player p3 = new Player(
                "U-103", "Matteo Silva", "matteo.silva@parisfc.com", "123456",
                26, "Male", "Mild hamstring strain - Recovering (light training only)",
                "P-003", LocalDate.of(2000, 11, 5), PlayerPosition.DEFENCE,
                186.0, 81.0, 82.0, "Paris, France", "Strong aerial center-back with solid tackling.");
        p3.setEmailValidated(true);

        Player p4 = new Player(
                "U-104", "Thibaut Garnier", "thibaut.garnier@parisfc.com", "123456",
                29, "Male", "Healthy - Cleared for full match",
                "P-004", LocalDate.of(1997, 1, 19), PlayerPosition.GOALKEEPER,
                192.0, 86.0, 84.5, "Paris, France", "Reliable shot-stopper commanding the penalty area.");
        p4.setEmailValidated(true);

        Player p5 = new Player(
                "U-105", "Antoine Chevalier", "antoine.chevalier@lyonunited.com", "123456",
                28, "Male", "Healthy - Cleared for full match",
                "P-005", LocalDate.of(1998, 5, 10), PlayerPosition.FORWARD,
                182.0, 77.0, 85.0, "Lyon, France", "Clinical forward and Lyon United team captain.");
        p5.setEmailValidated(true);

        Player p6 = new Player(
                "U-106", "Romain Mercier", "romain.mercier@lyonunited.com", "123456",
                23, "Male", "Healthy - Cleared for full match",
                "P-006", LocalDate.of(2003, 9, 2), PlayerPosition.MIDFIELDER,
                177.0, 71.0, 81.5, "Lyon, France", "Energetic playmaker with high pressing work rate.");
        p6.setEmailValidated(true);

        Player p7 = new Player(
                "U-107", "Enzo Laurent", "enzo.laurent@lyonunited.com", "123456",
                25, "Male", "Knee injury - Unfit for match selection",
                "P-007", LocalDate.of(2001, 4, 28), PlayerPosition.DEFENCE,
                184.0, 79.0, 79.0, "Lyon, France", "Versatile full-back recovering from knee sprain.");
        p7.setEmailValidated(true);

        // Assign contracts to all 7 players
        assignInitialContract(p1, "CON-001", "Full-Time Senior", 120000.0, 15000.0, 24);
        assignInitialContract(p2, "CON-002", "Full-Time Senior", 150000.0, 25000.0, 36);
        assignInitialContract(p3, "CON-003", "Full-Time Senior", 95000.0, 10000.0, 18);
        assignInitialContract(p4, "CON-004", "Full-Time Senior", 105000.0, 12000.0, 24);
        assignInitialContract(p5, "CON-005", "Full-Time Senior", 130000.0, 18000.0, 24);
        assignInitialContract(p6, "CON-006", "Full-Time Youth Pro", 80000.0, 8000.0, 30);
        assignInitialContract(p7, "CON-007", "Full-Time Senior", 85000.0, 9000.0, 12);

        // Assign players to teams and set captains
        parisFC.addPlayer(p1);
        parisFC.addPlayer(p2);
        parisFC.addPlayer(p3);
        parisFC.addPlayer(p4);
        parisFC.setCaptain(p1);

        lyonUnited.addPlayer(p5);
        lyonUnited.addPlayer(p6);
        lyonUnited.addPlayer(p7);
        lyonUnited.setCaptain(p5);

        List<Player> initialPlayers = List.of(p1, p2, p3, p4, p5, p6, p7);
        players.addAll(initialPlayers);
        users.addAll(initialPlayers);

        // 4. Create 2 Staff members
        Staff s1 = new Staff(
                "U-201", "Jean Petit", "jean.petit@club.com", "123456",
                39, "Male", "Healthy",
                "S-001", "Equipment Manager", 15, "Manages match kits and training gear.");
        s1.setEmailValidated(true);
        assignInitialContract(s1, "CON-008", "Full-Time Staff", 45000.0, 3000.0, 24);

        Staff s2 = new Staff(
                "U-202", "Sophie Leroy", "sophie.leroy@club.com", "123456",
                33, "Female", "Healthy",
                "S-002", "Matchday Coordinator", 12, "Coordinates stadium logistics and matchday operations.");
        s2.setEmailValidated(true);
        assignInitialContract(s2, "CON-009", "Full-Time Staff", 48000.0, 3500.0, 18);

        staffList.add(s1);
        staffList.add(s2);
        users.add(s1);
        users.add(s2);

        // 5. Create 1 sample historical TransferRecord
        TransferRecord initialTransfer = new TransferRecord(
                "TR-001", "", "BUY-2025-09", "2025-2026",
                12500000.0, "Full-Time Senior", false);
        initialTransfer.setPlayer(p2);
        initialTransfer.recordBuyTransaction();
        transferRecords.add(initialTransfer);

        // 6. Create 1 Tournament and 2 Matches (1 completed WIN, 1 upcoming PENDING)
        Tournament cup = new Tournament("TRN-001", "Ligue National Cup 2026", "League & Knockout", "2026-2027");
        tournaments.add(cup);

        Match completedMatch = cup.createMatch(
                "M-001",
                LocalDateTime.now().minusDays(7).withHour(20).withMinute(0).withSecond(0).withNano(0),
                "Group Stage",
                "Stade de Paris",
                "Marseille Athletic");
        parisFC.addMatch(completedMatch);
        referee.recordMatchResult(completedMatch, 2, 1);

        CardRecord sampleCard = referee.issueCard(completedMatch, p3, CardType.YELLOW, 63);
        sampleCard.setReason("Tactical foul stopping counter-attack");
        cardRecords.add(sampleCard);

        Match upcomingMatch = cup.createMatch(
                "M-002",
                LocalDateTime.now().plusDays(5).withHour(19).withMinute(30).withSecond(0).withNano(0),
                "Semi-Final",
                "Stade de Paris",
                "Lyon United");
        parisFC.addMatch(upcomingMatch);
        upcomingMatch.setReferee(referee);

        matches.add(completedMatch);
        matches.add(upcomingMatch);
    }

    private void assignInitialContract(com.football.model.ClubMember member, String contractId, String type,
                                       double salary, double bonus, int months) {
        LocalDate start = LocalDate.now().minusMonths(6);
        LocalDate end = LocalDate.now().plusMonths(months);
        Contract contract = new Contract(contractId, type, salary, bonus, months, start, end);
        member.setContract(contract);
        contracts.add(contract);
    }

    @Override
    public List<User> getUsers() {
        return users;
    }

    @Override
    public List<Team> getTeams() {
        return teams;
    }

    @Override
    public List<Player> getPlayers() {
        return players;
    }

    @Override
    public List<Coach> getCoaches() {
        return coaches;
    }

    @Override
    public List<Staff> getStaffList() {
        return staffList;
    }

    @Override
    public List<Tournament> getTournaments() {
        return tournaments;
    }

    @Override
    public List<Match> getMatches() {
        return matches;
    }

    @Override
    public List<TransferRecord> getTransferRecords() {
        return transferRecords;
    }

    @Override
    public List<CardRecord> getCardRecords() {
        return cardRecords;
    }

    @Override
    public List<Contract> getContracts() {
        return contracts;
    }
}
