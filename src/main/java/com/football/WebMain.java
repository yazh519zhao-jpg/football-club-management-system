package com.football;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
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
import com.football.repository.DataStore;
import com.football.service.AuthService;
import com.football.service.ClubService;
import com.football.service.TournamentService;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.staticfiles.Location;
import io.javalin.json.JavalinJackson;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lightweight Javalin 6.x web server entry point for browser-based multi-user access
 * and Google Cloud Run deployment. Reuses the exact same DataStore, PostgresRepository,
 * AuthService, ClubService, and TournamentService as the JavaFX desktop application.
 */
public class WebMain {

    private static final String SESSION_USER_ID = "userId";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final DataStore dataStore;
    private final AuthService authService;
    private final ClubService clubService;
    private final TournamentService tournamentService;

    public WebMain() {
        this.dataStore = DataStore.getInstance();
        this.authService = new AuthService(dataStore);
        this.clubService = new ClubService(dataStore);
        this.tournamentService = new TournamentService(dataStore);
    }

    public static void main(String[] args) {
        int port = resolvePort();
        WebMain server = new WebMain();
        server.start(port);
    }

    private static int resolvePort() {
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            try {
                return Integer.parseInt(envPort.trim());
            } catch (NumberFormatException ignored) {
                // Fall back to default port
            }
        }
        return 8080;
    }

    public Javalin start(int port) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());

        Javalin app = Javalin.create(config -> {
            config.jsonMapper(new JavalinJackson(mapper, false));
            config.staticFiles.add("/web", Location.CLASSPATH);
        });

        // Clean JSON error handling
        app.exception(SecurityException.class, (e, ctx) ->
                ctx.status(403).json(Map.of("error", e.getMessage())));
        app.exception(IllegalArgumentException.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", e.getMessage())));
        app.exception(IllegalStateException.class, (e, ctx) ->
                ctx.status(400).json(Map.of("error", e.getMessage())));
        app.exception(Exception.class, (e, ctx) ->
                ctx.status(500).json(Map.of("error", e.getMessage() != null ? e.getMessage() : "Internal server error")));

        registerRoutes(app);

        app.start("0.0.0.0", port);
        System.out.println("Football Club Web Portal listening on http://0.0.0.0:" + port
                + " | Storage: " + dataStore.getStorageStatusLabel());
        return app;
    }

    private void registerRoutes(Javalin app) {
        // Health check & status
        app.get("/api/health", ctx -> ctx.json(Map.of(
                "status", "UP",
                "storageStatus", dataStore.getStorageStatusLabel(),
                "cloudConnected", dataStore.isCloudConnected()
        )));

        app.get("/api/status", ctx -> {
            User actor = getSessionUser(ctx);
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("storageStatus", dataStore.getStorageStatusLabel());
            res.put("cloudConnected", dataStore.isCloudConnected());
            res.put("currentUser", actor != null ? toUserDto(actor) : null);
            ctx.json(res);
        });

        // Authentication & Registration (FR-01 to FR-03)
        app.post("/api/auth/login", ctx -> {
            Map<String, Object> body = readBody(ctx);
            String email = str(body, "email");
            String password = str(body, "password");
            synchronized (dataStore) {
                User user = authService.login(email, password);
                ctx.sessionAttribute(SESSION_USER_ID, user.getUserId());
                ctx.json(Map.of(
                        "user", toUserDto(user),
                        "storageStatus", dataStore.getStorageStatusLabel(),
                        "cloudConnected", dataStore.isCloudConnected()
                ));
            }
        });

        app.post("/api/auth/register", ctx -> {
            Map<String, Object> body = readBody(ctx);
            String name = str(body, "name");
            String email = str(body, "email");
            String password = str(body, "password");
            String role = str(body, "role");
            synchronized (dataStore) {
                User newUser = buildUserForRole(role, name, email, password);
                String token = authService.registerUser(newUser);
                ctx.json(Map.of(
                        "email", newUser.getEmail(),
                        "token", token,
                        "message", "Account registered. Submit the verification token to activate."
                ));
            }
        });

        app.post("/api/auth/validate", ctx -> {
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                boolean ok = authService.validateEmail(str(body, "email"), str(body, "token"));
                if (!ok) {
                    throw new IllegalArgumentException("Invalid email or verification token.");
                }
                ctx.json(Map.of("validated", true, "message", "Email validated successfully. You can now sign in."));
            }
        });

        app.post("/api/auth/logout", ctx -> {
            ctx.sessionAttribute(SESSION_USER_ID, null);
            ctx.json(Map.of("ok", true));
        });

        // Dashboard state & live Cloud SQL refresh
        app.get("/api/dashboard", ctx -> {
            User actor = requireSessionUser(ctx);
            synchronized (dataStore) {
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/refresh", ctx -> {
            User actor = requireSessionUser(ctx);
            synchronized (dataStore) {
                dataStore.refreshFromCloud();
                User refreshedActor = authService.findUserById(actor.getUserId());
                if (refreshedActor == null) {
                    refreshedActor = authService.findUserByEmail(actor.getEmail());
                }
                if (refreshedActor == null) {
                    ctx.sessionAttribute(SESSION_USER_ID, null);
                    throw new SecurityException("Session user no longer exists. Please sign in again.");
                }
                ctx.json(buildDashboardPayload(refreshedActor));
            }
        });

        // =====================================================================
        // Administrator Routes (FR-05, FR-11)
        // =====================================================================
        app.post("/api/admin/users/role", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            String targetUserId = str(body, "userId");
            String newRole = str(body, "role");
            if (actor.getUserId().equals(targetUserId)) {
                throw new IllegalArgumentException("You cannot modify your own active Administrator role.");
            }
            synchronized (dataStore) {
                authService.manageUserRole(actor, targetUserId, newRole);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/admin/tournaments", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            String name = str(body, "tournamentName");
            if (name.isBlank()) {
                throw new IllegalArgumentException("Tournament name is required.");
            }
            String format = strOrDefault(body, "format", "League");
            String season = strOrDefault(body, "season", "2026-2027");
            synchronized (dataStore) {
                tournamentService.createTournament(actor, new Tournament(null, name, format, season));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.delete("/api/admin/tournaments/{id}", ctx -> {
            User actor = requireSessionUser(ctx);
            synchronized (dataStore) {
                tournamentService.deleteTournament(actor, ctx.pathParam("id"));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/admin/matches", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Tournament tournament = tournamentService.findTournamentById(str(body, "tournamentId"));
                Team team = clubService.findTeamById(str(body, "teamId"));
                User refUser = authService.findUserById(str(body, "refereeUserId"));
                Referee referee = (refUser instanceof Referee r) ? r : null;
                int daysAhead = intVal(body, "daysAhead", 7);
                LocalDateTime dt = LocalDateTime.now().plusDays(daysAhead).withHour(20).withMinute(0).withSecond(0).withNano(0);
                tournamentService.scheduleMatch(
                        actor, tournament, team, referee, dt,
                        strOrDefault(body, "matchType", "League Match"),
                        strOrDefault(body, "stadiumArea", "Main Stadium"),
                        str(body, "opponentName")
                );
                ctx.json(buildDashboardPayload(actor));
            }
        });

        // =====================================================================
        // ClubManager Routes (FR-06 to FR-10)
        // =====================================================================
        app.post("/api/manager/teams", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            String name = str(body, "teamName");
            if (name.isBlank()) {
                throw new IllegalArgumentException("Team name is required.");
            }
            Team team = new Team(
                    null,
                    name,
                    strOrDefault(body, "teamCategory", "Senior"),
                    strOrDefault(body, "formation", "4-4-2"),
                    TeamStatus.valueOf(strOrDefault(body, "status", "ACTIVE"))
            );
            synchronized (dataStore) {
                clubService.createTeam(actor, team);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.put("/api/manager/teams/{id}", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Team team = clubService.findTeamById(ctx.pathParam("id"));
                if (team == null) {
                    throw new IllegalArgumentException("Team not found.");
                }
                if (!str(body, "teamName").isBlank()) {
                    team.setTeamName(str(body, "teamName"));
                }
                if (!str(body, "teamCategory").isBlank()) {
                    team.setTeamCategory(str(body, "teamCategory"));
                }
                if (!str(body, "formation").isBlank()) {
                    team.setFormation(str(body, "formation"));
                }
                if (!str(body, "status").isBlank()) {
                    team.setStatus(TeamStatus.valueOf(str(body, "status")));
                }
                clubService.updateTeam(actor, team);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.delete("/api/manager/teams/{id}", ctx -> {
            User actor = requireSessionUser(ctx);
            synchronized (dataStore) {
                clubService.deleteTeam(actor, ctx.pathParam("id"));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/manager/players", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            String name = str(body, "name");
            String email = str(body, "email");
            if (name.isBlank() || email.isBlank()) {
                throw new IllegalArgumentException("Player name and email are required.");
            }
            int age = intVal(body, "age", 22);
            PlayerPosition pos = PlayerPosition.valueOf(strOrDefault(body, "position", "FORWARD"));
            Player player = new Player(
                    null, name, email, "123456",
                    age, "Male", "Healthy",
                    null, LocalDate.now().minusYears(age), pos,
                    180.0, 75.0, 78.0, "Paris, France", "New signing"
            );
            player.setEmailValidated(true);
            synchronized (dataStore) {
                clubService.createPlayer(actor, player);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.delete("/api/manager/players/{id}", ctx -> {
            User actor = requireSessionUser(ctx);
            synchronized (dataStore) {
                clubService.deletePlayer(actor, ctx.pathParam("id"));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/manager/contracts", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Player player = clubService.findPlayerById(str(body, "playerId"));
                if (player == null) {
                    throw new IllegalArgumentException("Player not found.");
                }
                String type = strOrDefault(body, "contractType", "Full-Time Renewal");
                double salary = doubleVal(body, "salary", 100000.0);
                double bonus = doubleVal(body, "bonus", 10000.0);
                int months = intVal(body, "durationMonths", 24);
                Contract contract = new Contract(null, type, salary, bonus, months,
                        LocalDate.now(), LocalDate.now().plusMonths(months));
                clubService.assignOrUpdateContract(actor, player, contract);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/manager/coaches/assign", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Coach coach = findCoachById(str(body, "coachId"));
                Team team = clubService.findTeamById(str(body, "teamId"));
                if (coach == null || team == null) {
                    throw new IllegalArgumentException("Coach and Team are required.");
                }
                clubService.assignCoachToTeam(actor, coach, team);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/manager/staff", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            String name = str(body, "name");
            String email = str(body, "email");
            if (name.isBlank() || email.isBlank()) {
                throw new IllegalArgumentException("Staff name and email are required.");
            }
            Staff staff = new Staff(
                    null, name, email, "123456",
                    30, "Unknown", "Healthy",
                    null, strOrDefault(body, "staffRole", "Club Staff"), 15, "Added via Web Portal"
            );
            staff.setEmailValidated(true);
            synchronized (dataStore) {
                clubService.createStaff(actor, staff);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.delete("/api/manager/staff/{id}", ctx -> {
            User actor = requireSessionUser(ctx);
            synchronized (dataStore) {
                clubService.deleteStaff(actor, ctx.pathParam("id"));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/manager/transfers", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Player player = clubService.findPlayerById(str(body, "playerId"));
                if (player == null) {
                    throw new IllegalArgumentException("Player not found.");
                }
                String mode = strOrDefault(body, "mode", "BUY");
                boolean isSale = "SELL".equalsIgnoreCase(mode);
                Team targetTeam = isSale ? null : clubService.findTeamById(str(body, "targetTeamId"));
                if (!isSale && targetTeam == null) {
                    throw new IllegalArgumentException("Destination team is required for internal/buy transfers.");
                }
                String suffix = String.valueOf(System.currentTimeMillis() % 10000);
                TransferRecord record = new TransferRecord(
                        null,
                        isSale ? "SALE-" + suffix : "",
                        isSale ? "" : "BUY-" + suffix,
                        strOrDefault(body, "seasonYear", "2026-2027"),
                        doubleVal(body, "transferFee", 0.0),
                        strOrDefault(body, "contractType", "Full-Time Senior"),
                        false
                );
                clubService.initiateTransfer(actor, player, player.getTeam(), targetTeam, record);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        // =====================================================================
        // Referee Routes (FR-12, FR-13)
        // =====================================================================
        app.post("/api/referee/matches/{id}/score", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Match match = tournamentService.findMatchById(ctx.pathParam("id"));
                tournamentService.recordMatchResult(actor, match, intVal(body, "goalsFor", 0), intVal(body, "goalsAgainst", 0));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/referee/matches/{id}/cards", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Match match = tournamentService.findMatchById(ctx.pathParam("id"));
                Player player = clubService.findPlayerById(str(body, "playerId"));
                CardType type = CardType.valueOf(strOrDefault(body, "cardType", "YELLOW"));
                int minute = intVal(body, "minute", 45);
                String reason = str(body, "reason");
                tournamentService.issueCard(actor, match, player, type, minute, reason);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        // =====================================================================
        // TeamCoach Routes (FR-14)
        // =====================================================================
        app.post("/api/teamcoach/formation", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Team team = clubService.findTeamById(str(body, "teamId"));
                clubService.updateTeamFormation(actor, team, str(body, "formation"));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/teamcoach/captain", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Team team = clubService.findTeamById(str(body, "teamId"));
                Player player = clubService.findPlayerById(str(body, "playerId"));
                clubService.setTeamCaptain(actor, team, player);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/teamcoach/roster/add", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Team team = clubService.findTeamById(str(body, "teamId"));
                Player player = clubService.findPlayerById(str(body, "playerId"));
                clubService.addPlayerToRoster(actor, team, player);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/teamcoach/roster/remove", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Team team = clubService.findTeamById(str(body, "teamId"));
                Player player = clubService.findPlayerById(str(body, "playerId"));
                clubService.removePlayerFromRoster(actor, team, player);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        // =====================================================================
        // SubCoach Routes (FR-15)
        // =====================================================================
        app.post("/api/subcoach/players/{id}/description", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Player player = clubService.findPlayerById(ctx.pathParam("id"));
                clubService.updatePlayerDescription(actor, player, str(body, "description"));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/subcoach/players/{id}/rating", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Player player = clubService.findPlayerById(ctx.pathParam("id"));
                clubService.suggestPlayerRating(actor, player, doubleVal(body, "rating", 75.0));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/subcoach/training", ctx -> {
            User actor = requireSessionUser(ctx);
            synchronized (dataStore) {
                if (!(actor instanceof SubCoach subCoach)) {
                    throw new SecurityException("Access denied: Only SubCoach can log tactical training sessions.");
                }
                Team team = subCoach.viewAssignedTeam();
                if (team == null) {
                    throw new IllegalStateException("No team is currently assigned to this SubCoach.");
                }
                clubService.assistTacticalTraining(actor, team);
                ctx.json(buildDashboardPayload(actor));
            }
        });

        // =====================================================================
        // HealthCoach Routes (FR-15, NFR-02)
        // =====================================================================
        app.post("/api/healthcoach/players/{id}/medical", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Player player = clubService.findPlayerById(ctx.pathParam("id"));
                clubService.updatePlayerMedicalNotes(actor, player, str(body, "notes"));
                ctx.json(buildDashboardPayload(actor));
            }
        });

        app.post("/api/healthcoach/staff/{id}/medical", ctx -> {
            User actor = requireSessionUser(ctx);
            Map<String, Object> body = readBody(ctx);
            synchronized (dataStore) {
                Staff staff = findStaffById(ctx.pathParam("id"));
                clubService.updateStaffMedicalNotes(actor, staff, str(body, "notes"));
                ctx.json(buildDashboardPayload(actor));
            }
        });
    }

    // =========================================================================
    // DTO Builders (Server-Side NFR-02 Medical Masking Enforced Here)
    // =========================================================================

    private Map<String, Object> buildDashboardPayload(User actor) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("currentUser", toUserDto(actor));
        payload.put("storageStatus", dataStore.getStorageStatusLabel());
        payload.put("cloudConnected", dataStore.isCloudConnected());

        // Teams
        List<Map<String, Object>> teamDtos = new ArrayList<>();
        for (Team t : clubService.getAllTeams()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("teamId", t.getTeamId());
            m.put("teamName", t.getTeamName());
            m.put("teamCategory", t.getTeamCategory());
            m.put("formation", t.getFormation());
            m.put("wins", t.getWins());
            m.put("draws", t.getDraws());
            m.put("losses", t.getLosses());
            m.put("goalsScored", t.getGoalsScored());
            m.put("goalsConceded", t.getGoalsConceded());
            m.put("winRatio", Math.round(t.calculateWinRatio() * 100));
            m.put("status", t.getStatus().name());
            m.put("captainId", t.getCaptain() != null ? t.getCaptain().getPlayerId() : null);
            m.put("captainName", t.getCaptain() != null ? t.getCaptain().getName() : "Unassigned");
            m.put("squadSize", t.getActivePlayers().size());
            m.put("coachCount", t.getCoaches().size());
            teamDtos.add(m);
        }
        payload.put("teams", teamDtos);

        // Players (strict server-side NFR-02 masking via ClubService.viewMedicalCondition)
        List<Map<String, Object>> playerDtos = new ArrayList<>();
        boolean isHealthCoach = actor instanceof HealthCoach;
        for (Player p : clubService.getAllPlayers()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("playerId", p.getPlayerId());
            m.put("userId", p.getUserId());
            m.put("name", p.getName());
            m.put("email", p.getEmail());
            m.put("age", p.getAge());
            m.put("teamId", p.getTeam() != null ? p.getTeam().getTeamId() : null);
            m.put("teamName", p.getTeam() != null ? p.getTeam().getTeamName() : "Free Agent");
            m.put("isCaptain", p.getTeam() != null && p.getTeam().getCaptain() == p);
            m.put("position", p.getPosition().name());
            m.put("rating", p.getRating());
            m.put("location", p.getLocation());
            m.put("playerDescription", p.getPlayerDescription() != null ? p.getPlayerDescription() : "");
            m.put("medicalCondition", clubService.viewMedicalCondition(actor, p));
            m.put("fitnessStatus", isHealthCoach
                    ? (clubService.evaluatePlayerFitness(actor, p) ? "FIT TO PLAY" : "UNFIT / INJURED")
                    : ClubService.RESTRICTED_MEDICAL_MASK);
            m.put("activeContract", p.getContract() != null ? toContractDto(p.getContract()) : null);
            List<Map<String, Object>> history = new ArrayList<>();
            for (Contract old : clubService.getContractHistory(p)) {
                history.add(toContractDto(old));
            }
            m.put("contractHistory", history);
            playerDtos.add(m);
        }
        payload.put("players", playerDtos);

        // Coaches
        List<Map<String, Object>> coachDtos = new ArrayList<>();
        for (Coach c : clubService.getAllCoaches()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("coachId", c.getCoachId());
            m.put("name", c.getName());
            m.put("roleType", c.getClass().getSimpleName());
            m.put("designation", c.getDesignation());
            m.put("assignedTeamId", c.viewAssignedTeam() != null ? c.viewAssignedTeam().getTeamId() : null);
            m.put("assignedTeamName", c.viewAssignedTeam() != null ? c.viewAssignedTeam().getTeamName() : "Unassigned");
            coachDtos.add(m);
        }
        payload.put("coaches", coachDtos);

        // Staff (strict server-side NFR-02 masking)
        List<Map<String, Object>> staffDtos = new ArrayList<>();
        for (Staff s : clubService.getAllStaff()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("staffId", s.getStaffId());
            m.put("name", s.getName());
            m.put("email", s.getEmail());
            m.put("staffRole", s.getStaffRole());
            m.put("leaveDays", s.getLeaveDays());
            m.put("medicalCondition", clubService.viewMedicalCondition(actor, s));
            staffDtos.add(m);
        }
        payload.put("staff", staffDtos);

        // Tournaments
        List<Map<String, Object>> tournamentDtos = new ArrayList<>();
        for (Tournament t : tournamentService.getAllTournaments()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("tournamentId", t.getTournamentId());
            m.put("tournamentName", t.getTournamentName());
            m.put("format", t.getFormat());
            m.put("season", t.getSeason());
            m.put("fixtureCount", t.getFixtures().size());
            tournamentDtos.add(m);
        }
        payload.put("tournaments", tournamentDtos);

        // Matches
        List<Map<String, Object>> matchDtos = new ArrayList<>();
        for (Match match : tournamentService.getAllMatches()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("matchId", match.getMatchId());
            m.put("tournamentId", match.getTournament() != null ? match.getTournament().getTournamentId() : null);
            m.put("tournamentName", match.getTournament() != null ? match.getTournament().getTournamentName() : "-");
            m.put("teamId", match.getTeam() != null ? match.getTeam().getTeamId() : null);
            m.put("teamName", match.getTeam() != null ? match.getTeam().getTeamName() : "-");
            m.put("opponentName", match.getOpponentName());
            m.put("refereeName", match.getReferee() != null ? match.getReferee().getName() : "Unassigned");
            m.put("matchDateTime", match.getMatchDateTime() != null ? match.getMatchDateTime().format(DATE_FMT) : "-");
            m.put("matchType", match.getMatchType());
            m.put("stadiumArea", match.getStadiumArea());
            m.put("goalsFor", match.getGoalsFor());
            m.put("goalsAgainst", match.getGoalsAgainst());
            m.put("resultStatus", match.getResultStatus().name());
            List<Map<String, Object>> matchCardDtos = new ArrayList<>();
            for (CardRecord c : match.getCardRecords()) {
                matchCardDtos.add(toCardDto(c));
            }
            m.put("cards", matchCardDtos);
            matchDtos.add(m);
        }
        payload.put("matches", matchDtos);

        // Transfers & Cards history (NFR-05)
        List<Map<String, Object>> transferDtos = new ArrayList<>();
        for (TransferRecord tr : clubService.getAllTransferRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("transferId", tr.getTransferId());
            m.put("playerName", tr.getPlayer() != null ? tr.getPlayer().getName() : "-");
            m.put("currentTeam", tr.getPlayer() != null && tr.getPlayer().getTeam() != null
                    ? tr.getPlayer().getTeam().getTeamName() : "External / Free Agent");
            m.put("seasonYear", tr.getSeasonYear());
            m.put("saleId", tr.getSaleId() != null ? tr.getSaleId() : "");
            m.put("buyId", tr.getBuyId() != null ? tr.getBuyId() : "");
            m.put("transferFee", tr.getTransferFee());
            m.put("contractType", tr.getContractType());
            m.put("completed", tr.isCompleted());
            transferDtos.add(m);
        }
        payload.put("transfers", transferDtos);

        List<Map<String, Object>> cardDtos = new ArrayList<>();
        for (CardRecord c : tournamentService.getAllCardRecords()) {
            cardDtos.add(toCardDto(c));
        }
        payload.put("cards", cardDtos);

        // Referees list (for Admin fixture scheduling)
        List<Map<String, Object>> refereeDtos = new ArrayList<>();
        for (User u : dataStore.getUsers()) {
            if (u instanceof Referee r) {
                refereeDtos.add(Map.of(
                        "userId", r.getUserId(),
                        "name", r.getName(),
                        "certificationLevel", r.getCertificationLevel() != null ? r.getCertificationLevel() : ""
                ));
            }
        }
        payload.put("referees", refereeDtos);

        // Full user directory exposed ONLY to Administrator (FR-05 & NFR-01)
        List<Map<String, Object>> userDtos = new ArrayList<>();
        if (actor instanceof Administrator) {
            for (User u : authService.getAllUsers(actor)) {
                userDtos.add(toUserDto(u));
            }
        }
        payload.put("users", userDtos);

        return payload;
    }

    private Map<String, Object> toUserDto(User user) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", user.getUserId());
        m.put("name", user.getName());
        m.put("email", user.getEmail());
        m.put("role", authService.getRoleName(user));
        m.put("emailValidated", user.isEmailValidated());
        if (user instanceof Coach coach) {
            m.put("assignedTeamId", coach.viewAssignedTeam() != null ? coach.viewAssignedTeam().getTeamId() : null);
            m.put("assignedTeamName", coach.viewAssignedTeam() != null ? coach.viewAssignedTeam().getTeamName() : null);
        }
        if (user instanceof SubCoach sc) {
            m.put("specialtyArea", sc.getSpecialtyArea());
        }
        if (user instanceof HealthCoach hc) {
            m.put("medicalCertId", hc.getMedicalCertId());
            m.put("specialization", hc.getSpecialization());
        }
        return m;
    }

    private Map<String, Object> toContractDto(Contract c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("contractId", c.getContractId());
        m.put("contractType", c.getContractType());
        m.put("salary", c.getSalary());
        m.put("performanceBonus", c.getPerformanceBonus());
        m.put("durationLeftMonths", c.getDurationLeftMonths());
        m.put("startDate", c.getStartDate() != null ? c.getStartDate().toString() : "-");
        m.put("endDate", c.getEndDate() != null ? c.getEndDate().toString() : "-");
        m.put("active", c.isContractActive());
        return m;
    }

    private Map<String, Object> toCardDto(CardRecord c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cardId", c.getCardId());
        m.put("playerName", c.getPlayer() != null ? c.getPlayer().getName() : "-");
        m.put("cardType", c.getCardType().name());
        m.put("minuteIssued", c.getMinuteIssued());
        m.put("reason", c.getReason() != null ? c.getReason() : "");
        m.put("summary", c.getCardSummary());
        return m;
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private User getSessionUser(Context ctx) {
        String userId = ctx.sessionAttribute(SESSION_USER_ID);
        if (userId == null) {
            return null;
        }
        return authService.findUserById(userId);
    }

    private User requireSessionUser(Context ctx) {
        User user = getSessionUser(ctx);
        if (user == null) {
            throw new SecurityException("Authentication required. Please sign in.");
        }
        return user;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readBody(Context ctx) {
        if (ctx.body().isBlank()) {
            return Map.of();
        }
        return ctx.bodyAsClass(Map.class);
    }

    private String str(Map<String, Object> map, String key) {
        Object val = map.get(key);
        return val == null ? "" : String.valueOf(val).trim();
    }

    private String strOrDefault(Map<String, Object> map, String key, String def) {
        String val = str(map, key);
        return val.isBlank() ? def : val;
    }

    private int intVal(Map<String, Object> map, String key, int def) {
        String val = str(map, key);
        if (val.isBlank()) {
            return def;
        }
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Field '" + key + "' must be a valid integer.");
        }
    }

    private double doubleVal(Map<String, Object> map, String key, double def) {
        String val = str(map, key);
        if (val.isBlank()) {
            return def;
        }
        try {
            return Double.parseDouble(val);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Field '" + key + "' must be a valid number.");
        }
    }

    private Coach findCoachById(String coachId) {
        for (Coach c : clubService.getAllCoaches()) {
            if (coachId.equals(c.getCoachId())) {
                return c;
            }
        }
        return null;
    }

    private Staff findStaffById(String staffId) {
        for (Staff s : clubService.getAllStaff()) {
            if (staffId.equals(s.getStaffId())) {
                return s;
            }
        }
        return null;
    }

    private User buildUserForRole(String role, String name, String email, String password) {
        return switch (role) {
            case "Administrator" -> new Administrator(null, name, email, password);
            case "ClubManager" -> new ClubManager(null, name, email, password);
            case "Referee" -> new Referee(null, name, email, password, null, "National Level 1");
            case "TeamCoach" -> new TeamCoach(null, name, email, password, 35, "Unknown", "Healthy",
                    null, "Head Coach", "Balanced");
            case "SubCoach" -> new SubCoach(null, name, email, password, 32, "Unknown", "Healthy",
                    null, "Assistant Coach", "General Tactics");
            case "HealthCoach" -> new HealthCoach(null, name, email, password, 38, "Unknown", "Healthy",
                    null, "Medical Coach", "MED-NEW", "Sports Medicine");
            case "Staff" -> new Staff(null, name, email, password, 30, "Unknown", "Healthy",
                    null, "Operations Staff", 15, "Registered via Web Portal");
            case "Player" -> new Player(null, name, email, password, 22, "Unknown", "Healthy",
                    null, LocalDate.of(2004, 1, 1), PlayerPosition.MIDFIELDER,
                    178.0, 72.0, 75.0, "Paris, France", "Newly registered player");
            default -> throw new IllegalArgumentException("Unsupported role: " + role);
        };
    }
}
