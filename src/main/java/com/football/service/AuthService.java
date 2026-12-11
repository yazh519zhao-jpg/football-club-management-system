package com.football.service;

import com.football.model.Administrator;
import com.football.model.ClubManager;
import com.football.model.Coach;
import com.football.model.HealthCoach;
import com.football.model.Player;
import com.football.model.PlayerPosition;
import com.football.model.Referee;
import com.football.model.Staff;
import com.football.model.SubCoach;
import com.football.model.TeamCoach;
import com.football.model.User;
import com.football.repository.DataStore;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Handles authentication, email verification, role-based session state,
 * and Administrator user/permission management (FR-01 to FR-05, NFR-01).
 */
public class AuthService {

    private final DataStore dataStore;
    private final Map<String, String> pendingEmailTokens = new HashMap<>();
    private User currentUser;

    public AuthService() {
        this(DataStore.getInstance());
    }

    public AuthService(DataStore dataStore) {
        this.dataStore = dataStore;
    }

    /**
     * FR-01: Registers a new user account and generates an email verification token.
     *
     * @return the verification token required for FR-02 email validation
     */
    public String registerUser(User newUser) {
        if (newUser == null || !newUser.register()) {
            throw new IllegalArgumentException("Invalid registration details: name, valid email, and password are required.");
        }
        if (findUserByEmail(newUser.getEmail()) != null) {
            throw new IllegalArgumentException("An account with email '" + newUser.getEmail() + "' already exists.");
        }
        if (newUser.getUserId() == null || newUser.getUserId().isBlank()) {
            newUser.setUserId(dataStore.nextId("U"));
        }

        newUser.setEmailValidated(false);
        dataStore.getUsers().add(newUser);
        syncRoleSpecificListsOnAdd(newUser);

        String token = "VERIFY-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        pendingEmailTokens.put(newUser.getEmail().toLowerCase(), token);
        dataStore.saveAll();
        return token;
    }

    /**
     * FR-02: Validates a registered user's email address using the issued verification token.
     */
    public boolean validateEmail(String email, String token) {
        if (email == null || token == null) {
            return false;
        }
        String key = email.toLowerCase();
        String expectedToken = pendingEmailTokens.get(key);
        User user = findUserByEmail(email);

        if (user == null || expectedToken == null || !expectedToken.equals(token.trim())) {
            return false;
        }

        boolean validated = user.validateEmail(token.trim());
        if (validated) {
            pendingEmailTokens.remove(key);
            dataStore.saveAll();
        }
        return validated;
    }

    /**
     * FR-03: Logs in a registered and email-validated user.
     */
    public User login(String email, String password) {
        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Email and password must not be empty.");
        }
        User user = findUserByEmail(email);
        if (user == null) {
            throw new IllegalArgumentException("No account found with email: " + email);
        }
        if (!user.isEmailValidated()) {
            throw new IllegalStateException("Email is not validated yet. Please verify your email before logging in.");
        }
        if (!user.login(email.trim(), password)) {
            throw new IllegalArgumentException("Incorrect password.");
        }
        this.currentUser = user;
        return user;
    }

    /**
     * Logs out the currently authenticated user.
     */
    public void logout() {
        this.currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    /**
     * FR-04: Returns a human-readable role label used by the GUI to load the appropriate dashboard.
     */
    public String getRoleName(User user) {
        if (user == null) {
            return "Guest";
        }
        return user.getClass().getSimpleName();
    }

    /**
     * FR-05 & NFR-01: Allows only an Administrator to view all registered users.
     */
    public List<User> getAllUsers(User actor) {
        requireAdministrator(actor);
        return Collections.unmodifiableList(new ArrayList<>(dataStore.getUsers()));
    }

    /**
     * FR-05 & NFR-01: Allows only an Administrator to reassign a user's system role.
     * Replaces the User instance with the corresponding role subclass while preserving identity & credentials.
     */
    public User manageUserRole(User actor, String userId, String newRole) {
        Administrator admin = requireAdministrator(actor);
        admin.manageUserAccess(userId, newRole);

        User target = findUserById(userId);
        if (target == null) {
            throw new IllegalArgumentException("User not found: " + userId);
        }

        User updatedUser = createUserWithRole(target, newRole);
        updatedUser.setEmailValidated(target.isEmailValidated());

        // Replace in main users list and sync role-specific lists
        int index = dataStore.getUsers().indexOf(target);
        dataStore.getUsers().set(index, updatedUser);
        removeFromRoleSpecificLists(target);
        syncRoleSpecificListsOnAdd(updatedUser);

        if (currentUser == target) {
            currentUser = updatedUser;
        }
        dataStore.saveAll();
        return updatedUser;
    }

    /**
     * Allows only an Administrator to delete an outdated record (match, transfer, or card) by ID.
     */
    public boolean deleteOutdatedRecord(User actor, String recordId) {
        Administrator admin = requireAdministrator(actor);
        admin.deleteOutdatedRecord(recordId);

        boolean removed = dataStore.getTransferRecords().removeIf(t -> recordId.equals(t.getTransferId()))
                || dataStore.getCardRecords().removeIf(c -> recordId.equals(c.getCardId()))
                || dataStore.getMatches().removeIf(m -> recordId.equals(m.getMatchId()));

        if (removed) {
            dataStore.saveAll();
        }
        return removed;
    }

    public User findUserByEmail(String email) {
        if (email == null) {
            return null;
        }
        for (User user : dataStore.getUsers()) {
            if (email.trim().equalsIgnoreCase(user.getEmail())) {
                return user;
            }
        }
        return null;
    }

    public User findUserById(String userId) {
        if (userId == null) {
            return null;
        }
        for (User user : dataStore.getUsers()) {
            if (userId.equals(user.getUserId())) {
                return user;
            }
        }
        return null;
    }

    private Administrator requireAdministrator(User actor) {
        if (!(actor instanceof Administrator)) {
            throw new SecurityException("Access denied: Only Administrator can perform this operation.");
        }
        return (Administrator) actor;
    }

    private User createUserWithRole(User oldUser, String roleName) {
        String normalized = roleName.trim().replace(" ", "").replace("-", "").toLowerCase();
        String id = oldUser.getUserId();
        String name = oldUser.getName();
        String email = oldUser.getEmail();
        String pass = oldUser.getPasswordHash();

        return switch (normalized) {
            case "administrator", "admin" -> new Administrator(id, name, email, pass);
            case "clubmanager", "manager" -> new ClubManager(id, name, email, pass);
            case "referee" -> new Referee(id, name, email, pass, dataStore.nextId("REF"), "National Level 1");
            case "teamcoach" -> new TeamCoach(id, name, email, pass, 35, "Unknown", "Healthy",
                    dataStore.nextId("C"), "Head Coach", "Balanced");
            case "subcoach" -> new SubCoach(id, name, email, pass, 32, "Unknown", "Healthy",
                    dataStore.nextId("C"), "Assistant Coach", "General Training");
            case "healthcoach" -> new HealthCoach(id, name, email, pass, 38, "Unknown", "Healthy",
                    dataStore.nextId("C"), "Medical Coach", dataStore.nextId("MED"), "Sports Medicine");
            case "staff" -> new Staff(id, name, email, pass, 30, "Unknown", "Healthy",
                    dataStore.nextId("S"), "Club Staff", 15, "Assigned by Administrator");
            case "player" -> new Player(id, name, email, pass, 22, "Unknown", "Healthy",
                    dataStore.nextId("P"), LocalDate.of(2004, 1, 1), PlayerPosition.MIDFIELDER,
                    178.0, 72.0, 75.0, "Paris, France", "Registered player");
            default -> throw new IllegalArgumentException("Unsupported role: " + roleName);
        };
    }

    private void syncRoleSpecificListsOnAdd(User user) {
        if (user instanceof Player player && !dataStore.getPlayers().contains(player)) {
            dataStore.getPlayers().add(player);
        } else if (user instanceof Coach coach && !dataStore.getCoaches().contains(coach)) {
            dataStore.getCoaches().add(coach);
        } else if (user instanceof Staff staff && !dataStore.getStaffList().contains(staff)) {
            dataStore.getStaffList().add(staff);
        }
    }

    private void removeFromRoleSpecificLists(User user) {
        if (user instanceof Player player) {
            dataStore.getPlayers().remove(player);
        } else if (user instanceof Coach coach) {
            dataStore.getCoaches().remove(coach);
        } else if (user instanceof Staff staff) {
            dataStore.getStaffList().remove(staff);
        }
    }
}
