package com.football.repository;

import com.football.model.Administrator;
import com.football.model.CardRecord;
import com.football.model.CardType;
import com.football.model.ClubManager;
import com.football.model.ClubMember;
import com.football.model.Coach;
import com.football.model.Contract;
import com.football.model.HealthCoach;
import com.football.model.Match;
import com.football.model.MatchStatus;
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

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure JDBC implementation of DataRepository backed by Google Cloud SQL (PostgreSQL).
 * Automatically creates all 10 relational tables on startup and synchronizes changes transactionally.
 */
public class PostgresRepository implements DataRepository {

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

    private boolean connected = false;
    private String lastError = "";

    public boolean isConnected() {
        return connected;
    }

    public String getLastError() {
        return lastError;
    }

    /**
     * Tests connectivity, creates missing tables, and returns true if the users table is empty.
     */
    public boolean connectAndCheckEmpty() throws SQLException {
        try (Connection conn = DatabaseConfig.getConnection()) {
            initializeSchema(conn);
            connected = true;
            lastError = "";
            return isUsersTableEmpty(conn);
        } catch (SQLException ex) {
            connected = false;
            lastError = ex.getMessage();
            throw ex;
        }
    }

    /**
     * Creates all 10 business tables if they do not already exist.
     */
    public void initializeSchema(Connection conn) throws SQLException {
        String[] ddlStatements = {
                """
                CREATE TABLE IF NOT EXISTS users (
                    user_id VARCHAR(64) PRIMARY KEY,
                    role_type VARCHAR(40) NOT NULL,
                    name VARCHAR(120) NOT NULL,
                    email VARCHAR(160) UNIQUE NOT NULL,
                    password_hash VARCHAR(255) NOT NULL,
                    is_email_validated BOOLEAN NOT NULL DEFAULT FALSE,
                    age INT DEFAULT 0,
                    sex VARCHAR(30),
                    medical_condition TEXT,
                    referee_id VARCHAR(64),
                    certification_level VARCHAR(120)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS teams (
                    team_id VARCHAR(64) PRIMARY KEY,
                    team_name VARCHAR(120) NOT NULL,
                    team_category VARCHAR(80),
                    formation VARCHAR(40),
                    wins INT DEFAULT 0,
                    losses INT DEFAULT 0,
                    draws INT DEFAULT 0,
                    goals_scored INT DEFAULT 0,
                    goals_conceded INT DEFAULT 0,
                    status VARCHAR(30) NOT NULL,
                    captain_player_id VARCHAR(64)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS players (
                    player_id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) UNIQUE NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
                    team_id VARCHAR(64),
                    date_of_birth DATE,
                    position VARCHAR(30) NOT NULL,
                    height DOUBLE PRECISION DEFAULT 0,
                    weight DOUBLE PRECISION DEFAULT 0,
                    rating DOUBLE PRECISION DEFAULT 0,
                    location VARCHAR(120),
                    player_description TEXT,
                    player_history TEXT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS coaches (
                    coach_id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) UNIQUE NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
                    coach_type VARCHAR(40) NOT NULL,
                    designation VARCHAR(120),
                    assigned_team_id VARCHAR(64),
                    tactical_philosophy TEXT,
                    specialty_area TEXT,
                    medical_cert_id VARCHAR(80),
                    specialization TEXT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS staff (
                    staff_id VARCHAR(64) PRIMARY KEY,
                    user_id VARCHAR(64) UNIQUE NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
                    staff_role VARCHAR(120),
                    leave_days INT DEFAULT 0,
                    description TEXT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS contracts (
                    contract_id VARCHAR(64) PRIMARY KEY,
                    member_user_id VARCHAR(64) REFERENCES users(user_id) ON DELETE CASCADE,
                    is_current BOOLEAN NOT NULL DEFAULT TRUE,
                    contract_type VARCHAR(100),
                    salary DOUBLE PRECISION DEFAULT 0,
                    performance_bonus DOUBLE PRECISION DEFAULT 0,
                    duration_left_months INT DEFAULT 0,
                    start_date DATE,
                    end_date DATE
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS tournaments (
                    tournament_id VARCHAR(64) PRIMARY KEY,
                    tournament_name VARCHAR(160) NOT NULL,
                    format VARCHAR(80),
                    season VARCHAR(40)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS matches (
                    match_id VARCHAR(64) PRIMARY KEY,
                    tournament_id VARCHAR(64) NOT NULL REFERENCES tournaments(tournament_id) ON DELETE CASCADE,
                    team_id VARCHAR(64),
                    referee_user_id VARCHAR(64),
                    match_date_time TIMESTAMP,
                    match_type VARCHAR(80),
                    stadium_area VARCHAR(120),
                    opponent_name VARCHAR(120),
                    goals_for INT DEFAULT 0,
                    goals_against INT DEFAULT 0,
                    result_status VARCHAR(30) NOT NULL
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS card_records (
                    card_id VARCHAR(64) PRIMARY KEY,
                    match_id VARCHAR(64) NOT NULL REFERENCES matches(match_id) ON DELETE CASCADE,
                    player_id VARCHAR(64),
                    card_type VARCHAR(30) NOT NULL,
                    minute_issued INT DEFAULT 0,
                    reason TEXT
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS transfer_records (
                    transfer_id VARCHAR(64) PRIMARY KEY,
                    player_id VARCHAR(64),
                    sale_id VARCHAR(64),
                    buy_id VARCHAR(64),
                    season_year VARCHAR(40),
                    transfer_fee DOUBLE PRECISION DEFAULT 0,
                    contract_type VARCHAR(100),
                    is_completed BOOLEAN NOT NULL DEFAULT FALSE
                )
                """
        };

        try (Statement stmt = conn.createStatement()) {
            for (String ddl : ddlStatements) {
                stmt.execute(ddl);
            }
        }
    }

    private boolean isUsersTableEmpty(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) == 0;
        }
    }

    /**
     * Loads all 10 tables from PostgreSQL and reconstructs the in-memory object graph.
     */
    @Override
    public void loadAll() {
        try (Connection conn = DatabaseConfig.getConnection()) {
            initializeSchema(conn);
            clearLists();

            Map<String, User> userById = new HashMap<>();
            Map<String, Team> teamById = new HashMap<>();
            Map<String, Player> playerById = new HashMap<>();
            Map<String, Tournament> tournamentById = new HashMap<>();
            Map<String, Match> matchById = new HashMap<>();
            Map<String, String> teamCaptainIds = new HashMap<>();
            Map<String, String> playerTeamIds = new HashMap<>();
            Map<String, String> coachTeamIds = new HashMap<>();

            // 1. Load Teams first
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM teams ORDER BY team_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Team team = new Team(
                            rs.getString("team_id"),
                            rs.getString("team_name"),
                            rs.getString("team_category"),
                            rs.getString("formation"),
                            TeamStatus.valueOf(rs.getString("status"))
                    );
                    team.setWins(rs.getInt("wins"));
                    team.setLosses(rs.getInt("losses"));
                    team.setDraws(rs.getInt("draws"));
                    team.setGoalsScored(rs.getInt("goals_scored"));
                    team.setGoalsConceded(rs.getInt("goals_conceded"));
                    String capId = rs.getString("captain_player_id");
                    if (capId != null && !capId.isBlank()) {
                        teamCaptainIds.put(team.getTeamId(), capId);
                    }
                    teams.add(team);
                    teamById.put(team.getTeamId(), team);
                }
            }

            // 2. Load base Users + specialized tables (Players, Coaches, Staff)
            Map<String, UserRow> userRows = new HashMap<>();
            List<String> orderedUserIds = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM users ORDER BY user_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UserRow row = new UserRow(
                            rs.getString("user_id"),
                            rs.getString("role_type"),
                            rs.getString("name"),
                            rs.getString("email"),
                            rs.getString("password_hash"),
                            rs.getBoolean("is_email_validated"),
                            rs.getInt("age"),
                            rs.getString("sex"),
                            rs.getString("medical_condition"),
                            rs.getString("referee_id"),
                            rs.getString("certification_level")
                    );
                    userRows.put(row.userId, row);
                    orderedUserIds.add(row.userId);
                }
            }

            // 2a. Players
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM players ORDER BY player_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UserRow u = userRows.get(rs.getString("user_id"));
                    if (u == null) {
                        continue;
                    }
                    Date dobSql = rs.getDate("date_of_birth");
                    LocalDate dob = (dobSql != null) ? dobSql.toLocalDate() : LocalDate.of(2000, 1, 1);
                    Player player = new Player(
                            u.userId, u.name, u.email, u.passwordHash,
                            u.age, u.sex, u.medicalCondition,
                            rs.getString("player_id"),
                            dob,
                            PlayerPosition.valueOf(rs.getString("position")),
                            rs.getDouble("height"),
                            rs.getDouble("weight"),
                            rs.getDouble("rating"),
                            rs.getString("location"),
                            rs.getString("player_description")
                    );
                    player.setEmailValidated(u.isEmailValidated);
                    String historyRaw = rs.getString("player_history");
                    if (historyRaw != null && !historyRaw.isBlank()) {
                        for (String line : historyRaw.split("\n")) {
                            player.addPlayerHistoryEntry(line);
                        }
                    }
                    String tId = rs.getString("team_id");
                    if (tId != null && !tId.isBlank()) {
                        playerTeamIds.put(player.getPlayerId(), tId);
                    }
                    players.add(player);
                    playerById.put(player.getPlayerId(), player);
                    userById.put(u.userId, player);
                }
            }

            // 2b. Coaches
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM coaches ORDER BY coach_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UserRow u = userRows.get(rs.getString("user_id"));
                    if (u == null) {
                        continue;
                    }
                    String coachType = rs.getString("coach_type");
                    Coach coach = switch (coachType) {
                        case "TeamCoach" -> new TeamCoach(
                                u.userId, u.name, u.email, u.passwordHash,
                                u.age, u.sex, u.medicalCondition,
                                rs.getString("coach_id"), rs.getString("designation"),
                                rs.getString("tactical_philosophy"));
                        case "SubCoach" -> new SubCoach(
                                u.userId, u.name, u.email, u.passwordHash,
                                u.age, u.sex, u.medicalCondition,
                                rs.getString("coach_id"), rs.getString("designation"),
                                rs.getString("specialty_area"));
                        default -> new HealthCoach(
                                u.userId, u.name, u.email, u.passwordHash,
                                u.age, u.sex, u.medicalCondition,
                                rs.getString("coach_id"), rs.getString("designation"),
                                rs.getString("medical_cert_id"), rs.getString("specialization"));
                    };
                    coach.setEmailValidated(u.isEmailValidated);
                    String tId = rs.getString("assigned_team_id");
                    if (tId != null && !tId.isBlank()) {
                        coachTeamIds.put(coach.getCoachId(), tId);
                    }
                    coaches.add(coach);
                    userById.put(u.userId, coach);
                }
            }

            // 2c. Staff
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM staff ORDER BY staff_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UserRow u = userRows.get(rs.getString("user_id"));
                    if (u == null) {
                        continue;
                    }
                    Staff staff = new Staff(
                            u.userId, u.name, u.email, u.passwordHash,
                            u.age, u.sex, u.medicalCondition,
                            rs.getString("staff_id"),
                            rs.getString("staff_role"),
                            rs.getInt("leave_days"),
                            rs.getString("description")
                    );
                    staff.setEmailValidated(u.isEmailValidated);
                    staffList.add(staff);
                    userById.put(u.userId, staff);
                }
            }

            // 2d. Admin, ClubManager, Referee + assemble ordered users list
            for (String uid : orderedUserIds) {
                User user = userById.get(uid);
                if (user == null) {
                    UserRow u = userRows.get(uid);
                    user = switch (u.roleType) {
                        case "Administrator" -> new Administrator(u.userId, u.name, u.email, u.passwordHash);
                        case "ClubManager" -> new ClubManager(u.userId, u.name, u.email, u.passwordHash);
                        case "Referee" -> new Referee(u.userId, u.name, u.email, u.passwordHash,
                                u.refereeId, u.certificationLevel);
                        default -> new ClubManager(u.userId, u.name, u.email, u.passwordHash);
                    };
                    user.setEmailValidated(u.isEmailValidated);
                    userById.put(uid, user);
                }
                users.add(user);
            }

            // Link Teams <-> Players, Captains, and Coaches
            for (Player player : players) {
                String tId = playerTeamIds.get(player.getPlayerId());
                if (tId != null && teamById.containsKey(tId)) {
                    teamById.get(tId).addPlayer(player);
                }
            }
            for (Map.Entry<String, String> entry : teamCaptainIds.entrySet()) {
                Team team = teamById.get(entry.getKey());
                Player captain = playerById.get(entry.getValue());
                if (team != null && captain != null) {
                    team.setCaptain(captain);
                }
            }
            for (Coach coach : coaches) {
                String tId = coachTeamIds.get(coach.getCoachId());
                if (tId != null && teamById.containsKey(tId)) {
                    teamById.get(tId).addCoach(coach);
                }
            }

            // 3. Load Contracts (load archived contracts first, then active contract so history stays intact)
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT * FROM contracts ORDER BY is_current ASC, contract_id ASC");
                 ResultSet rs = ps.executeQuery()) {
                Map<ClubMember, Contract> activeContracts = new HashMap<>();
                while (rs.next()) {
                    Date startSql = rs.getDate("start_date");
                    Date endSql = rs.getDate("end_date");
                    Contract contract = new Contract(
                            rs.getString("contract_id"),
                            rs.getString("contract_type"),
                            rs.getDouble("salary"),
                            rs.getDouble("performance_bonus"),
                            rs.getInt("duration_left_months"),
                            startSql != null ? startSql.toLocalDate() : null,
                            endSql != null ? endSql.toLocalDate() : null
                    );
                    contracts.add(contract);

                    User owner = userById.get(rs.getString("member_user_id"));
                    if (owner instanceof ClubMember member) {
                        boolean isCurrent = rs.getBoolean("is_current");
                        if (isCurrent) {
                            activeContracts.put(member, contract);
                        } else {
                            // Push archived contract into member's contractHistory
                            member.setContract(contract);
                            member.setContract(null);
                        }
                    }
                }
                for (Map.Entry<ClubMember, Contract> entry : activeContracts.entrySet()) {
                    entry.getKey().setContract(entry.getValue());
                }
            }

            // 4. Load Tournaments
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM tournaments ORDER BY tournament_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Tournament tournament = new Tournament(
                            rs.getString("tournament_id"),
                            rs.getString("tournament_name"),
                            rs.getString("format"),
                            rs.getString("season")
                    );
                    tournaments.add(tournament);
                    tournamentById.put(tournament.getTournamentId(), tournament);
                }
            }

            // 5. Load Matches
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM matches ORDER BY match_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("match_date_time");
                    LocalDateTime dt = (ts != null) ? ts.toLocalDateTime() : LocalDateTime.now();
                    Match match = new Match(
                            rs.getString("match_id"),
                            dt,
                            rs.getString("match_type"),
                            rs.getString("stadium_area"),
                            rs.getString("opponent_name")
                    );
                    match.setGoalsFor(rs.getInt("goals_for"));
                    match.setGoalsAgainst(rs.getInt("goals_against"));
                    match.setResultStatus(MatchStatus.valueOf(rs.getString("result_status")));

                    Tournament tournament = tournamentById.get(rs.getString("tournament_id"));
                    if (tournament != null) {
                        tournament.addMatch(match);
                    }
                    Team team = teamById.get(rs.getString("team_id"));
                    if (team != null) {
                        team.addMatch(match);
                    }
                    User refUser = userById.get(rs.getString("referee_user_id"));
                    if (refUser instanceof Referee referee) {
                        match.setReferee(referee);
                    }
                    matches.add(match);
                    matchById.put(match.getMatchId(), match);
                }
            }

            // 6. Load CardRecords
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM card_records ORDER BY card_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Player player = playerById.get(rs.getString("player_id"));
                    CardRecord card = new CardRecord(
                            rs.getString("card_id"),
                            CardType.valueOf(rs.getString("card_type")),
                            rs.getInt("minute_issued"),
                            rs.getString("reason"),
                            player
                    );
                    Match match = matchById.get(rs.getString("match_id"));
                    if (match != null) {
                        match.addCardRecord(card);
                    }
                    if (player != null) {
                        player.addCardRecord(card);
                    }
                    cardRecords.add(card);
                }
            }

            // 7. Load TransferRecords
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM transfer_records ORDER BY transfer_id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TransferRecord tr = new TransferRecord(
                            rs.getString("transfer_id"),
                            rs.getString("sale_id"),
                            rs.getString("buy_id"),
                            rs.getString("season_year"),
                            rs.getDouble("transfer_fee"),
                            rs.getString("contract_type"),
                            rs.getBoolean("is_completed")
                    );
                    Player player = playerById.get(rs.getString("player_id"));
                    if (player != null) {
                        player.addTransferRecord(tr);
                    }
                    transferRecords.add(tr);
                }
            }

            connected = true;
            lastError = "";
        } catch (SQLException ex) {
            connected = false;
            lastError = ex.getMessage();
            throw new RuntimeException("Failed to load data from Cloud SQL: " + ex.getMessage(), ex);
        }
    }

    /**
     * Persists all 10 domain collections into Cloud SQL inside a single ACID transaction.
     */
    @Override
    public void saveAll() {
        try (Connection conn = DatabaseConfig.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Clear in child-to-parent order
                try (Statement stmt = conn.createStatement()) {
                    stmt.execute("DELETE FROM transfer_records");
                    stmt.execute("DELETE FROM card_records");
                    stmt.execute("DELETE FROM matches");
                    stmt.execute("DELETE FROM tournaments");
                    stmt.execute("DELETE FROM contracts");
                    stmt.execute("DELETE FROM staff");
                    stmt.execute("DELETE FROM coaches");
                    stmt.execute("DELETE FROM players");
                    stmt.execute("DELETE FROM teams");
                    stmt.execute("DELETE FROM users");
                }

                // 1. Insert users
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO users (user_id, role_type, name, email, password_hash, is_email_validated, "
                                + "age, sex, medical_condition, referee_id, certification_level) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (User u : users) {
                        ps.setString(1, u.getUserId());
                        ps.setString(2, u.getClass().getSimpleName());
                        ps.setString(3, u.getName());
                        ps.setString(4, u.getEmail());
                        ps.setString(5, u.getPasswordHash());
                        ps.setBoolean(6, u.isEmailValidated());
                        if (u instanceof ClubMember cm) {
                            ps.setInt(7, cm.getAge());
                            ps.setString(8, cm.getSex());
                            ps.setString(9, cm.getMedicalCondition());
                        } else {
                            ps.setInt(7, 0);
                            ps.setNull(8, Types.VARCHAR);
                            ps.setNull(9, Types.VARCHAR);
                        }
                        if (u instanceof Referee ref) {
                            ps.setString(10, ref.getRefereeId());
                            ps.setString(11, ref.getCertificationLevel());
                        } else {
                            ps.setNull(10, Types.VARCHAR);
                            ps.setNull(11, Types.VARCHAR);
                        }
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // 2. Insert teams
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO teams (team_id, team_name, team_category, formation, wins, losses, draws, "
                                + "goals_scored, goals_conceded, status, captain_player_id) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (Team t : teams) {
                        ps.setString(1, t.getTeamId());
                        ps.setString(2, t.getTeamName());
                        ps.setString(3, t.getTeamCategory());
                        ps.setString(4, t.getFormation());
                        ps.setInt(5, t.getWins());
                        ps.setInt(6, t.getLosses());
                        ps.setInt(7, t.getDraws());
                        ps.setInt(8, t.getGoalsScored());
                        ps.setInt(9, t.getGoalsConceded());
                        ps.setString(10, t.getStatus().name());
                        if (t.getCaptain() != null) {
                            ps.setString(11, t.getCaptain().getPlayerId());
                        } else {
                            ps.setNull(11, Types.VARCHAR);
                        }
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // 3. Insert players
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO players (player_id, user_id, team_id, date_of_birth, position, height, weight, "
                                + "rating, location, player_description, player_history) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (Player p : players) {
                        ps.setString(1, p.getPlayerId());
                        ps.setString(2, p.getUserId());
                        if (p.getTeam() != null) {
                            ps.setString(3, p.getTeam().getTeamId());
                        } else {
                            ps.setNull(3, Types.VARCHAR);
                        }
                        if (p.getDateOfBirth() != null) {
                            ps.setDate(4, Date.valueOf(p.getDateOfBirth()));
                        } else {
                            ps.setNull(4, Types.DATE);
                        }
                        ps.setString(5, p.getPosition().name());
                        ps.setDouble(6, p.getHeight());
                        ps.setDouble(7, p.getWeight());
                        ps.setDouble(8, p.getRating());
                        ps.setString(9, p.getLocation());
                        ps.setString(10, p.getPlayerDescription());
                        ps.setString(11, String.join("\n", p.getPlayerHistory()));
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // 4. Insert coaches
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO coaches (coach_id, user_id, coach_type, designation, assigned_team_id, "
                                + "tactical_philosophy, specialty_area, medical_cert_id, specialization) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (Coach c : coaches) {
                        ps.setString(1, c.getCoachId());
                        ps.setString(2, c.getUserId());
                        ps.setString(3, c.getClass().getSimpleName());
                        ps.setString(4, c.getDesignation());
                        if (c.viewAssignedTeam() != null) {
                            ps.setString(5, c.viewAssignedTeam().getTeamId());
                        } else {
                            ps.setNull(5, Types.VARCHAR);
                        }
                        ps.setString(6, c instanceof TeamCoach tc ? tc.getTacticalPhilosophy() : null);
                        ps.setString(7, c instanceof SubCoach sc ? sc.getSpecialtyArea() : null);
                        ps.setString(8, c instanceof HealthCoach hc ? hc.getMedicalCertId() : null);
                        ps.setString(9, c instanceof HealthCoach hc ? hc.getSpecialization() : null);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // 5. Insert staff
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO staff (staff_id, user_id, staff_role, leave_days, description) "
                                + "VALUES (?, ?, ?, ?, ?)")) {
                    for (Staff s : staffList) {
                        ps.setString(1, s.getStaffId());
                        ps.setString(2, s.getUserId());
                        ps.setString(3, s.getStaffRole());
                        ps.setInt(4, s.getLeaveDays());
                        ps.setString(5, s.getDescription());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // 6. Insert contracts (both archived history and current active contract)
                java.util.Set<String> insertedContracts = new java.util.HashSet<>();
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO contracts (contract_id, member_user_id, is_current, contract_type, salary, "
                                + "performance_bonus, duration_left_months, start_date, end_date) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (User u : users) {
                        if (u instanceof ClubMember member) {
                            for (Contract oldContract : member.getContractHistory()) {
                                if (insertedContracts.add(oldContract.getContractId())) {
                                    addContractBatch(ps, oldContract, member.getUserId(), false);
                                }
                            }
                            if (member.getContract() != null && insertedContracts.add(member.getContract().getContractId())) {
                                addContractBatch(ps, member.getContract(), member.getUserId(), true);
                            }
                        }
                    }
                    ps.executeBatch();
                }

                // 7. Insert tournaments
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO tournaments (tournament_id, tournament_name, format, season) VALUES (?, ?, ?, ?)")) {
                    for (Tournament t : tournaments) {
                        ps.setString(1, t.getTournamentId());
                        ps.setString(2, t.getTournamentName());
                        ps.setString(3, t.getFormat());
                        ps.setString(4, t.getSeason());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // 8. Insert matches
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO matches (match_id, tournament_id, team_id, referee_user_id, match_date_time, "
                                + "match_type, stadium_area, opponent_name, goals_for, goals_against, result_status) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (Match m : matches) {
                        if (m.getTournament() == null) {
                            continue;
                        }
                        ps.setString(1, m.getMatchId());
                        ps.setString(2, m.getTournament().getTournamentId());
                        ps.setString(3, m.getTeam() != null ? m.getTeam().getTeamId() : null);
                        ps.setString(4, m.getReferee() != null ? m.getReferee().getUserId() : null);
                        if (m.getMatchDateTime() != null) {
                            ps.setTimestamp(5, Timestamp.valueOf(m.getMatchDateTime()));
                        } else {
                            ps.setNull(5, Types.TIMESTAMP);
                        }
                        ps.setString(6, m.getMatchType());
                        ps.setString(7, m.getStadiumArea());
                        ps.setString(8, m.getOpponentName());
                        ps.setInt(9, m.getGoalsFor());
                        ps.setInt(10, m.getGoalsAgainst());
                        ps.setString(11, m.getResultStatus().name());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // 9. Insert card_records
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO card_records (card_id, match_id, player_id, card_type, minute_issued, reason) "
                                + "VALUES (?, ?, ?, ?, ?, ?)")) {
                    for (Match m : matches) {
                        for (CardRecord c : m.getCardRecords()) {
                            ps.setString(1, c.getCardId());
                            ps.setString(2, m.getMatchId());
                            ps.setString(3, c.getPlayer() != null ? c.getPlayer().getPlayerId() : null);
                            ps.setString(4, c.getCardType().name());
                            ps.setInt(5, c.getMinuteIssued());
                            ps.setString(6, c.getReason());
                            ps.addBatch();
                        }
                    }
                    ps.executeBatch();
                }

                // 10. Insert transfer_records
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO transfer_records (transfer_id, player_id, sale_id, buy_id, season_year, "
                                + "transfer_fee, contract_type, is_completed) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (TransferRecord tr : transferRecords) {
                        ps.setString(1, tr.getTransferId());
                        ps.setString(2, tr.getPlayer() != null ? tr.getPlayer().getPlayerId() : null);
                        ps.setString(3, tr.getSaleId());
                        ps.setString(4, tr.getBuyId());
                        ps.setString(5, tr.getSeasonYear());
                        ps.setDouble(6, tr.getTransferFee());
                        ps.setString(7, tr.getContractType());
                        ps.setBoolean(8, tr.isCompleted());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                conn.commit();
                connected = true;
                lastError = "";
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            connected = false;
            lastError = ex.getMessage();
            System.err.println("[Cloud SQL] Failed to persist changes: " + ex.getMessage());
        }
    }

    private void addContractBatch(PreparedStatement ps, Contract contract, String memberUserId, boolean isCurrent)
            throws SQLException {
        ps.setString(1, contract.getContractId());
        ps.setString(2, memberUserId);
        ps.setBoolean(3, isCurrent);
        ps.setString(4, contract.getContractType());
        ps.setDouble(5, contract.getSalary());
        ps.setDouble(6, contract.getPerformanceBonus());
        ps.setInt(7, contract.getDurationLeftMonths());
        if (contract.getStartDate() != null) {
            ps.setDate(8, Date.valueOf(contract.getStartDate()));
        } else {
            ps.setNull(8, Types.DATE);
        }
        if (contract.getEndDate() != null) {
            ps.setDate(9, Date.valueOf(contract.getEndDate()));
        } else {
            ps.setNull(9, Types.DATE);
        }
        ps.addBatch();
    }

    /**
     * Copies in-memory lists from another repository (e.g., DataStore seed data) into this repository.
     */
    public void copyFrom(DataRepository source) {
        clearLists();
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

    private void clearLists() {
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

    private record UserRow(
            String userId,
            String roleType,
            String name,
            String email,
            String passwordHash,
            boolean isEmailValidated,
            int age,
            String sex,
            String medicalCondition,
            String refereeId,
            String certificationLevel
    ) {
    }
}
