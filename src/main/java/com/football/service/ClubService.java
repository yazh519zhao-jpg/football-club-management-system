package com.football.service;

import com.football.model.Administrator;
import com.football.model.ClubManager;
import com.football.model.ClubMember;
import com.football.model.Coach;
import com.football.model.Contract;
import com.football.model.HealthCoach;
import com.football.model.Player;
import com.football.model.PlayerPosition;
import com.football.model.Staff;
import com.football.model.SubCoach;
import com.football.model.Team;
import com.football.model.TeamCoach;
import com.football.model.TransferRecord;
import com.football.model.User;
import com.football.repository.DataStore;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Core business service for Club Administration, Contracts, Transfers,
 * Roster/Coaching Operations, and Medical Privacy Enforcement.
 * Covers FR-06 to FR-10, FR-14, FR-15, NFR-01, NFR-02, and NFR-05.
 */
public class ClubService {

    public static final String RESTRICTED_MEDICAL_MASK = "*** Restricted: HealthCoach Only ***";

    private final DataStore dataStore;

    public ClubService() {
        this(DataStore.getInstance());
    }

    public ClubService(DataStore dataStore) {
        this.dataStore = dataStore;
    }

    // =========================================================================
    // 1. Team CRUD (FR-06 — ClubManager only)
    // =========================================================================

    public List<Team> getAllTeams() {
        return Collections.unmodifiableList(new ArrayList<>(dataStore.getTeams()));
    }

    public List<Team> searchTeams(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return getAllTeams();
        }
        String lower = keyword.trim().toLowerCase();
        List<Team> result = new ArrayList<>();
        for (Team team : dataStore.getTeams()) {
            if ((team.getTeamName() != null && team.getTeamName().toLowerCase().contains(lower))
                    || (team.getTeamCategory() != null && team.getTeamCategory().toLowerCase().contains(lower))
                    || (team.getFormation() != null && team.getFormation().toLowerCase().contains(lower))) {
                result.add(team);
            }
        }
        return result;
    }

    public Team createTeam(User actor, Team team) {
        ClubManager manager = requireClubManager(actor);
        manager.manageTeamCRUD(team);

        if (team.getTeamId() == null || team.getTeamId().isBlank()) {
            team.setTeamId(dataStore.nextId("T"));
        }
        if (!dataStore.getTeams().contains(team)) {
            dataStore.getTeams().add(team);
        }
        dataStore.saveAll();
        return team;
    }

    public void updateTeam(User actor, Team team) {
        ClubManager manager = requireClubManager(actor);
        manager.manageTeamCRUD(team);
        dataStore.saveAll();
    }

    /**
     * Deletes a team while respecting Aggregation:
     * Players and Coaches are detached from the team, NOT deleted from the system.
     */
    public boolean deleteTeam(User actor, String teamId) {
        requireClubManager(actor);
        Team target = findTeamById(teamId);
        if (target == null) {
            return false;
        }
        for (Player player : new ArrayList<>(target.getActivePlayers())) {
            target.removePlayer(player);
        }
        for (Coach coach : new ArrayList<>(target.getCoaches())) {
            target.removeCoach(coach);
        }
        boolean removed = dataStore.getTeams().remove(target);
        if (removed) {
            dataStore.saveAll();
        }
        return removed;
    }

    public Team findTeamById(String teamId) {
        for (Team team : dataStore.getTeams()) {
            if (teamId != null && teamId.equals(team.getTeamId())) {
                return team;
            }
        }
        return null;
    }

    // =========================================================================
    // 2. Player CRUD (FR-07 — ClubManager only)
    // =========================================================================

    public List<Player> getAllPlayers() {
        return Collections.unmodifiableList(new ArrayList<>(dataStore.getPlayers()));
    }

    public List<Player> searchPlayers(String keyword, PlayerPosition positionFilter) {
        String lower = (keyword == null) ? "" : keyword.trim().toLowerCase();
        List<Player> result = new ArrayList<>();
        for (Player player : dataStore.getPlayers()) {
            boolean matchesPosition = (positionFilter == null || player.getPosition() == positionFilter);
            boolean matchesKeyword = lower.isEmpty()
                    || (player.getName() != null && player.getName().toLowerCase().contains(lower))
                    || (player.getPlayerId() != null && player.getPlayerId().toLowerCase().contains(lower))
                    || (player.getLocation() != null && player.getLocation().toLowerCase().contains(lower));
            if (matchesPosition && matchesKeyword) {
                result.add(player);
            }
        }
        return result;
    }

    public Player createPlayer(User actor, Player player) {
        ClubManager manager = requireClubManager(actor);
        manager.managePlayerCRUD(player);

        if (player.getUserId() == null || player.getUserId().isBlank()) {
            player.setUserId(dataStore.nextId("U"));
        }
        if (player.getPlayerId() == null || player.getPlayerId().isBlank()) {
            player.setPlayerId(dataStore.nextId("P"));
        }
        if (!dataStore.getPlayers().contains(player)) {
            dataStore.getPlayers().add(player);
        }
        if (!dataStore.getUsers().contains(player)) {
            dataStore.getUsers().add(player);
        }
        dataStore.saveAll();
        return player;
    }

    public void updatePlayer(User actor, Player player) {
        ClubManager manager = requireClubManager(actor);
        manager.managePlayerCRUD(player);
        dataStore.saveAll();
    }

    public boolean deletePlayer(User actor, String playerId) {
        requireClubManager(actor);
        Player target = findPlayerById(playerId);
        if (target == null) {
            return false;
        }
        if (target.getTeam() != null) {
            target.getTeam().removePlayer(target);
        }
        dataStore.getUsers().remove(target);
        boolean removed = dataStore.getPlayers().remove(target);
        if (removed) {
            dataStore.saveAll();
        }
        return removed;
    }

    public Player findPlayerById(String playerId) {
        for (Player player : dataStore.getPlayers()) {
            if (playerId != null && playerId.equals(player.getPlayerId())) {
                return player;
            }
        }
        return null;
    }

    // =========================================================================
    // 3. Coach & Staff Management (FR-08 — ClubManager / Admin for Staff)
    // =========================================================================

    public List<Coach> getAllCoaches() {
        return Collections.unmodifiableList(new ArrayList<>(dataStore.getCoaches()));
    }

    public List<Staff> getAllStaff() {
        return Collections.unmodifiableList(new ArrayList<>(dataStore.getStaffList()));
    }

    public Coach createCoach(User actor, Coach coach) {
        ClubManager manager = requireClubManager(actor);
        manager.manageCoachCRUD(coach);

        if (coach.getUserId() == null || coach.getUserId().isBlank()) {
            coach.setUserId(dataStore.nextId("U"));
        }
        if (coach.getCoachId() == null || coach.getCoachId().isBlank()) {
            coach.setCoachId(dataStore.nextId("C"));
        }
        if (!dataStore.getCoaches().contains(coach)) {
            dataStore.getCoaches().add(coach);
        }
        if (!dataStore.getUsers().contains(coach)) {
            dataStore.getUsers().add(coach);
        }
        dataStore.saveAll();
        return coach;
    }

    public boolean deleteCoach(User actor, String coachId) {
        requireClubManager(actor);
        Coach target = null;
        for (Coach coach : dataStore.getCoaches()) {
            if (coachId != null && coachId.equals(coach.getCoachId())) {
                target = coach;
                break;
            }
        }
        if (target == null) {
            return false;
        }
        if (target.viewAssignedTeam() != null) {
            target.viewAssignedTeam().removeCoach(target);
        }
        dataStore.getUsers().remove(target);
        boolean removed = dataStore.getCoaches().remove(target);
        if (removed) {
            dataStore.saveAll();
        }
        return removed;
    }

    /**
     * FR-08: Assigns a coach to a team (ClubManager only).
     */
    public void assignCoachToTeam(User actor, Coach coach, Team team) {
        ClubManager manager = requireClubManager(actor);
        manager.manageCoachCRUD(coach);
        manager.manageTeamCRUD(team);

        if (coach.viewAssignedTeam() != null && coach.viewAssignedTeam() != team) {
            coach.viewAssignedTeam().removeCoach(coach);
        }
        team.addCoach(coach);
        dataStore.saveAll();
    }

    public Staff createStaff(User actor, Staff staff) {
        requireStaffManager(actor, staff);

        if (staff.getUserId() == null || staff.getUserId().isBlank()) {
            staff.setUserId(dataStore.nextId("U"));
        }
        if (staff.getStaffId() == null || staff.getStaffId().isBlank()) {
            staff.setStaffId(dataStore.nextId("S"));
        }
        if (!dataStore.getStaffList().contains(staff)) {
            dataStore.getStaffList().add(staff);
        }
        if (!dataStore.getUsers().contains(staff)) {
            dataStore.getUsers().add(staff);
        }
        dataStore.saveAll();
        return staff;
    }

    public void updateStaff(User actor, Staff staff) {
        requireStaffManager(actor, staff);
        dataStore.saveAll();
    }

    public boolean deleteStaff(User actor, String staffId) {
        if (!(actor instanceof ClubManager) && !(actor instanceof Administrator)) {
            throw new SecurityException("Access denied: Only ClubManager or Administrator can delete staff.");
        }
        Staff target = null;
        for (Staff staff : dataStore.getStaffList()) {
            if (staffId != null && staffId.equals(staff.getStaffId())) {
                target = staff;
                break;
            }
        }
        if (target == null) {
            return false;
        }
        dataStore.getUsers().remove(target);
        boolean removed = dataStore.getStaffList().remove(target);
        if (removed) {
            dataStore.saveAll();
        }
        return removed;
    }

    // =========================================================================
    // 4. Contract Management (FR-09 & NFR-05 — ClubManager only)
    // =========================================================================

    /**
     * Assigns or updates a ClubMember's contract while enforcing:
     * 1. At most ONE active contract per member at any time.
     * 2. Previous contracts are archived (never overwritten) in contractHistory and DataStore (NFR-05).
     */
    public Contract assignOrUpdateContract(User actor, ClubMember member, Contract newContract) {
        requireClubManager(actor);
        if (member == null || newContract == null) {
            throw new IllegalArgumentException("ClubMember and Contract must not be null.");
        }
        if (newContract.getContractId() == null || newContract.getContractId().isBlank()) {
            newContract.setContractId(dataStore.nextId("CON"));
        }

        // Deactivate any currently active previous contract before preserving it in history
        Contract existing = member.getContract();
        if (existing != null && existing != newContract) {
            existing.setDurationLeftMonths(0);
            LocalDate yesterday = LocalDate.now().minusDays(1);
            if (existing.getEndDate() == null || existing.getEndDate().isAfter(yesterday)) {
                existing.setEndDate(yesterday);
            }
            if (!dataStore.getContracts().contains(existing)) {
                dataStore.getContracts().add(existing);
            }
        }

        // ClubMember.setContract automatically appends the previous contract to member.getContractHistory()
        member.setContract(newContract);
        if (!dataStore.getContracts().contains(newContract)) {
            dataStore.getContracts().add(newContract);
        }
        dataStore.saveAll();
        return newContract;
    }

    /**
     * Returns all historical (previous) contracts for a member (NFR-05).
     */
    public List<Contract> getContractHistory(ClubMember member) {
        if (member == null) {
            return Collections.emptyList();
        }
        return member.getContractHistory();
    }

    // =========================================================================
    // 5. Player Transfer Management (FR-10 & NFR-05 — ClubManager only)
    // =========================================================================

    /**
     * Initiates a player transfer, appends an immutable TransferRecord to history (NFR-05),
     * and synchronizes the player's team assignment.
     */
    public TransferRecord initiateTransfer(User actor, Player player, Team fromTeam, Team toTeam,
                                           TransferRecord transfer) {
        ClubManager manager = requireClubManager(actor);
        if (player == null || transfer == null) {
            throw new IllegalArgumentException("Player and TransferRecord must not be null.");
        }
        if (transfer.getTransferId() == null || transfer.getTransferId().isBlank()) {
            transfer.setTransferId(dataStore.nextId("TR"));
        }

        transfer.setPlayer(player);
        manager.initiateTransfer(transfer);

        // Append to global transfer history (never overwrite)
        if (!dataStore.getTransferRecords().contains(transfer)) {
            dataStore.getTransferRecords().add(transfer);
        }

        // Synchronize team membership
        Team currentTeam = (fromTeam != null) ? fromTeam : player.getTeam();
        if (currentTeam != null && currentTeam != toTeam) {
            currentTeam.removePlayer(player);
        }
        if (toTeam != null) {
            toTeam.addPlayer(player);
        }

        dataStore.saveAll();
        return transfer;
    }

    public List<TransferRecord> getAllTransferRecords() {
        return Collections.unmodifiableList(new ArrayList<>(dataStore.getTransferRecords()));
    }

    public List<TransferRecord> getPlayerTransferHistory(Player player) {
        if (player == null) {
            return Collections.emptyList();
        }
        return player.viewTransferHistory();
    }

    // =========================================================================
    // 6. TeamCoach Operations (FR-14 — TeamCoach only)
    // =========================================================================

    public void addPlayerToRoster(User actor, Team team, Player player) {
        TeamCoach coach = requireTeamCoach(actor);
        if (team == null || player == null) {
            throw new IllegalArgumentException("Team and Player must not be null.");
        }
        if (player.getTeam() != null && player.getTeam() != team) {
            player.getTeam().removePlayer(player);
        }
        coach.addPlayerToTeam(player, team);
        dataStore.saveAll();
    }

    public void removePlayerFromRoster(User actor, Team team, Player player) {
        TeamCoach coach = requireTeamCoach(actor);
        if (team == null || player == null) {
            throw new IllegalArgumentException("Team and Player must not be null.");
        }
        coach.removePlayerFromTeam(player, team);
        dataStore.saveAll();
    }

    public void setTeamCaptain(User actor, Team team, Player captain) {
        requireTeamCoach(actor);
        if (team == null || captain == null) {
            throw new IllegalArgumentException("Team and Captain must not be null.");
        }
        team.setCaptain(captain);
        dataStore.saveAll();
    }

    public void updateTeamFormation(User actor, Team team, String formation) {
        TeamCoach coach = requireTeamCoach(actor);
        if (team == null || formation == null || formation.isBlank()) {
            throw new IllegalArgumentException("Team and formation must not be blank.");
        }
        coach.editTeamFormation(team, formation.trim());
        dataStore.saveAll();
    }

    // =========================================================================
    // 7. SubCoach Operations (FR-15 — SubCoach only)
    // =========================================================================

    public void updatePlayerDescription(User actor, Player player, String description) {
        SubCoach subCoach = requireSubCoach(actor);
        if (player == null) {
            throw new IllegalArgumentException("Player must not be null.");
        }
        subCoach.editPlayerDescription(player, description);
        dataStore.saveAll();
    }

    public void suggestPlayerRating(User actor, Player player, double rating) {
        SubCoach subCoach = requireSubCoach(actor);
        if (player == null) {
            throw new IllegalArgumentException("Player must not be null.");
        }
        if (rating < 0.0 || rating > 100.0) {
            throw new IllegalArgumentException("Player rating must be between 0 and 100.");
        }
        subCoach.suggestPlayerRating(player, rating);
        dataStore.saveAll();
    }

    public void assistTacticalTraining(User actor, Team team) {
        SubCoach subCoach = requireSubCoach(actor);
        if (team == null) {
            throw new IllegalArgumentException("Team must not be null.");
        }
        subCoach.assistTacticalTraining(team);
        dataStore.saveAll();
    }

    // =========================================================================
    // 8. Medical Privacy & HealthCoach Operations (FR-15 & NFR-02 — HealthCoach ONLY)
    // =========================================================================

    /**
     * NFR-02: Returns the member's medical condition ONLY to a HealthCoach.
     * Any other role receives a masked placeholder string.
     */
    public String viewMedicalCondition(User actor, ClubMember member) {
        if (member == null) {
            return "";
        }
        if (actor instanceof HealthCoach) {
            return member.getMedicalCondition();
        }
        return RESTRICTED_MEDICAL_MASK;
    }

    /**
     * Strict variant for NFR-02: throws SecurityException if a non-HealthCoach attempts to read medical notes.
     */
    public String getMedicalConditionStrict(User actor, ClubMember member) {
        requireHealthCoach(actor);
        if (member == null) {
            throw new IllegalArgumentException("ClubMember must not be null.");
        }
        return member.getMedicalCondition();
    }

    /**
     * NFR-02 & FR-15: Only a HealthCoach may update a player's protected medical notes.
     */
    public void updatePlayerMedicalNotes(User actor, Player player, String notes) {
        HealthCoach healthCoach = requireHealthCoach(actor);
        if (player == null) {
            throw new IllegalArgumentException("Player must not be null.");
        }
        healthCoach.updatePlayerHealthNotes(player, notes);
        dataStore.saveAll();
    }

    /**
     * NFR-02 & FR-15: Only a HealthCoach may update a staff member's protected medical notes.
     */
    public void updateStaffMedicalNotes(User actor, Staff staff, String notes) {
        HealthCoach healthCoach = requireHealthCoach(actor);
        if (staff == null) {
            throw new IllegalArgumentException("Staff must not be null.");
        }
        healthCoach.updateStaffMedicalInfo(staff, notes);
        dataStore.saveAll();
    }

    /**
     * NFR-02 & FR-15: Only a HealthCoach may evaluate a player's medical fitness.
     */
    public boolean evaluatePlayerFitness(User actor, Player player) {
        HealthCoach healthCoach = requireHealthCoach(actor);
        if (player == null) {
            throw new IllegalArgumentException("Player must not be null.");
        }
        return healthCoach.evaluatePlayerFitness(player);
    }

    // =========================================================================
    // Role-Check Helpers (NFR-01)
    // =========================================================================

    private ClubManager requireClubManager(User actor) {
        if (!(actor instanceof ClubManager)) {
            throw new SecurityException("Access denied: Only ClubManager can perform this operation.");
        }
        return (ClubManager) actor;
    }

    private void requireStaffManager(User actor, Staff staff) {
        if (actor instanceof ClubManager manager) {
            manager.manageStaffCRUD(staff);
        } else if (actor instanceof Administrator admin) {
            admin.manageStaffCRUD(staff);
        } else {
            throw new SecurityException("Access denied: Only ClubManager or Administrator can manage staff.");
        }
    }

    private TeamCoach requireTeamCoach(User actor) {
        if (!(actor instanceof TeamCoach)) {
            throw new SecurityException("Access denied: Only TeamCoach can manage rosters, captains, or formations.");
        }
        return (TeamCoach) actor;
    }

    private SubCoach requireSubCoach(User actor) {
        if (!(actor instanceof SubCoach)) {
            throw new SecurityException("Access denied: Only SubCoach can edit player descriptions or ratings.");
        }
        return (SubCoach) actor;
    }

    private HealthCoach requireHealthCoach(User actor) {
        if (!(actor instanceof HealthCoach)) {
            throw new SecurityException("Access denied: Medical records are strictly restricted to HealthCoach.");
        }
        return (HealthCoach) actor;
    }
}
