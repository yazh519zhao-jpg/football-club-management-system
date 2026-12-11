package com.football.ui;

import com.football.model.Match;
import com.football.model.Referee;
import com.football.model.Team;
import com.football.model.Tournament;
import com.football.model.User;
import com.football.service.AuthService;
import com.football.service.ClubService;
import com.football.service.TournamentService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Administrator operations tab (FR-05 & FR-11):
 * - Manage user access roles
 * - Create/delete Tournaments (with Composition cascade delete warning) and schedule Match fixtures
 */
public class AdminTab {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final User currentUser;
    private final AuthService authService;
    private final ClubService clubService;
    private final TournamentService tournamentService;
    private final Runnable onDataChanged;

    private TableView<User> userTable;
    private TableView<Tournament> tournamentTable;
    private TableView<Match> fixtureTable;

    private ComboBox<Tournament> matchTournamentBox;
    private ComboBox<Team> matchTeamBox;
    private ComboBox<Referee> matchRefereeBox;

    public AdminTab(User currentUser, AuthService authService, ClubService clubService,
                    TournamentService tournamentService, Runnable onDataChanged) {
        this.currentUser = currentUser;
        this.authService = authService;
        this.clubService = clubService;
        this.tournamentService = tournamentService;
        this.onDataChanged = onDataChanged;
    }

    public Node createContent() {
        TabPane subTabs = new TabPane();
        subTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        subTabs.getTabs().addAll(
                new Tab("Users & Role Permissions (FR-05)", buildUsersPane()),
                new Tab("Tournaments & Fixtures (FR-11)", buildTournamentsPane())
        );

        VBox wrapper = new VBox(subTabs);
        wrapper.setPadding(new Insets(12));
        VBox.setVgrow(subTabs, Priority.ALWAYS);

        refresh();
        return wrapper;
    }

    private VBox buildUsersPane() {
        VBox card = UiHelper.createCard(12);
        card.getChildren().add(UiHelper.createSectionTitle("User Access & Role Management"));

        userTable = new TableView<>();
        userTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        userTable.getColumns().addAll(
                col("User ID", User::getUserId),
                col("Name", User::getName),
                col("Email", User::getEmail),
                col("Assigned Role", authService::getRoleName),
                col("Email Verified", u -> u.isEmailValidated() ? "Yes" : "No")
        );
        VBox.setVgrow(userTable, Priority.ALWAYS);

        ComboBox<String> newRoleBox = new ComboBox<>();
        newRoleBox.getItems().addAll(
                "Administrator", "ClubManager", "Referee",
                "TeamCoach", "SubCoach", "HealthCoach", "Staff", "Player"
        );
        newRoleBox.setValue("ClubManager");

        Button updateRoleBtn = new Button("Update Selected User Role");
        updateRoleBtn.getStyleClass().add("primary-button");
        updateRoleBtn.setOnAction(e -> {
            User selected = userTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Please select a user from the table first.");
                return;
            }
            if (selected == currentUser) {
                UiHelper.showError("Not Allowed", "You cannot downgrade your own active Administrator session.");
                return;
            }
            try {
                authService.manageUserRole(currentUser, selected.getUserId(), newRoleBox.getValue());
                refresh();
                onDataChanged.run();
                UiHelper.showInfo("Role Updated",
                        "User " + selected.getName() + " has been assigned role: " + newRoleBox.getValue());
            } catch (Exception ex) {
                UiHelper.showError("Role Update Failed", ex.getMessage());
            }
        });

        HBox actionRow = new HBox(10, new Label("Assign New Role:"), newRoleBox, updateRoleBtn);
        card.getChildren().addAll(userTable, actionRow);
        return card;
    }

    private VBox buildTournamentsPane() {
        VBox container = new VBox(12);
        container.setPadding(new Insets(6));

        // Top: Tournaments list + create/delete controls
        VBox tournamentCard = UiHelper.createCard(10);
        tournamentCard.getChildren().add(UiHelper.createSectionTitle("Tournaments (Composition Owner of Matches)"));

        tournamentTable = new TableView<>();
        tournamentTable.setPrefHeight(170);
        tournamentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tournamentTable.getColumns().addAll(
                col("ID", Tournament::getTournamentId),
                col("Tournament Name", Tournament::getTournamentName),
                col("Format", Tournament::getFormat),
                col("Season", Tournament::getSeason),
                col("Fixtures Count", t -> String.valueOf(t.getFixtures().size()))
        );

        TextField tNameField = new TextField();
        tNameField.setPromptText("Tournament Name (e.g. Champions Cup)");
        TextField tFormatField = new TextField();
        tFormatField.setPromptText("Format (e.g. Knockout)");
        TextField tSeasonField = new TextField();
        tSeasonField.setPromptText("Season (e.g. 2026-2027)");

        Button createTournBtn = new Button("Create Tournament");
        createTournBtn.getStyleClass().add("primary-button");
        createTournBtn.setOnAction(e -> {
            if (tNameField.getText().isBlank()) {
                UiHelper.showError("Invalid Input", "Tournament name is required.");
                return;
            }
            try {
                Tournament t = new Tournament(null, tNameField.getText().trim(),
                        tFormatField.getText().isBlank() ? "League" : tFormatField.getText().trim(),
                        tSeasonField.getText().isBlank() ? "2026-2027" : tSeasonField.getText().trim());
                tournamentService.createTournament(currentUser, t);
                tNameField.clear();
                tFormatField.clear();
                tSeasonField.clear();
                refresh();
                onDataChanged.run();
                UiHelper.showInfo("Tournament Created", "Created tournament: " + t.getTournamentName());
            } catch (Exception ex) {
                UiHelper.showError("Error", ex.getMessage());
            }
        });

        Button deleteTournBtn = new Button("Delete Selected Tournament");
        deleteTournBtn.getStyleClass().add("danger-button");
        deleteTournBtn.setOnAction(e -> {
            Tournament selected = tournamentTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Please select a tournament to delete.");
                return;
            }
            int matchCount = selected.getFixtures().size();
            boolean confirmed = UiHelper.showConfirm(
                    "Confirm Cascade Deletion (Composition)",
                    "Delete tournament '" + selected.getTournamentName() + "'?",
                    "Warning: Because Tournament and Match have a Composition (◆) relationship, "
                            + "deleting this tournament will also cascade-delete all " + matchCount
                            + " match fixture(s) and their disciplinary card records!"
            );
            if (confirmed) {
                tournamentService.deleteTournament(currentUser, selected.getTournamentId());
                refresh();
                onDataChanged.run();
                UiHelper.showInfo("Deleted", "Tournament and its composed fixtures have been deleted.");
            }
        });

        HBox tournForm = new HBox(8, tNameField, tFormatField, tSeasonField, createTournBtn, deleteTournBtn);
        tournamentCard.getChildren().addAll(tournamentTable, tournForm);

        // Bottom: Schedule Match fixture + Fixtures Table
        VBox fixtureCard = UiHelper.createCard(10);
        fixtureCard.getChildren().add(UiHelper.createSectionTitle("Schedule Match Fixture"));

        matchTournamentBox = new ComboBox<>();
        matchTournamentBox.setPromptText("Select Tournament");
        matchTeamBox = new ComboBox<>();
        matchTeamBox.setPromptText("Select Club Team");
        matchRefereeBox = new ComboBox<>();
        matchRefereeBox.setPromptText("Select Referee");

        TextField opponentField = new TextField();
        opponentField.setPromptText("Opponent Name (e.g. Nice FC)");
        TextField stadiumField = new TextField();
        stadiumField.setPromptText("Stadium (e.g. Stade de Paris)");
        TextField matchTypeField = new TextField();
        matchTypeField.setPromptText("Stage (e.g. Quarter-Final)");
        TextField daysAheadField = new TextField("7");
        daysAheadField.setPrefWidth(70);

        Button scheduleBtn = new Button("Schedule Match");
        scheduleBtn.getStyleClass().add("secondary-button");
        scheduleBtn.setOnAction(e -> {
            try {
                int days = Integer.parseInt(daysAheadField.getText().trim());
                LocalDateTime matchTime = LocalDateTime.now().plusDays(days).withHour(20).withMinute(0).withSecond(0).withNano(0);
                Match created = tournamentService.scheduleMatch(
                        currentUser,
                        matchTournamentBox.getValue(),
                        matchTeamBox.getValue(),
                        matchRefereeBox.getValue(),
                        matchTime,
                        matchTypeField.getText().isBlank() ? "League Match" : matchTypeField.getText().trim(),
                        stadiumField.getText().isBlank() ? "Main Stadium" : stadiumField.getText().trim(),
                        opponentField.getText().trim()
                );
                opponentField.clear();
                stadiumField.clear();
                matchTypeField.clear();
                refresh();
                onDataChanged.run();
                UiHelper.showInfo("Match Scheduled", "Fixture " + created.getMatchId() + " added to tournament.");
            } catch (NumberFormatException nfe) {
                UiHelper.showError("Invalid Days", "Please enter an integer number of days from today.");
            } catch (Exception ex) {
                UiHelper.showError("Schedule Error", ex.getMessage());
            }
        });

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.add(new Label("Tournament:"), 0, 0);
        grid.add(matchTournamentBox, 1, 0);
        grid.add(new Label("Club Team:"), 2, 0);
        grid.add(matchTeamBox, 3, 0);
        grid.add(new Label("Referee:"), 4, 0);
        grid.add(matchRefereeBox, 5, 0);

        grid.add(new Label("Opponent:"), 0, 1);
        grid.add(opponentField, 1, 1);
        grid.add(new Label("Stadium:"), 2, 1);
        grid.add(stadiumField, 3, 1);
        grid.add(new Label("Stage / Days+:"), 4, 1);
        grid.add(new HBox(6, matchTypeField, daysAheadField, scheduleBtn), 5, 1);

        fixtureTable = new TableView<>();
        fixtureTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        fixtureTable.getColumns().addAll(
                col("Match ID", Match::getMatchId),
                col("Tournament", m -> m.getTournament() != null ? m.getTournament().getTournamentName() : "-"),
                col("Team", m -> m.getTeam() != null ? m.getTeam().getTeamName() : "-"),
                col("Opponent", Match::getOpponentName),
                col("Referee", m -> m.getReferee() != null ? m.getReferee().getName() : "Unassigned"),
                col("Date", m -> m.getMatchDateTime() != null ? m.getMatchDateTime().format(DATE_FMT) : "-"),
                col("Status", m -> m.getResultStatus().name())
        );
        VBox.setVgrow(fixtureTable, Priority.ALWAYS);

        fixtureCard.getChildren().addAll(grid, fixtureTable);
        VBox.setVgrow(fixtureCard, Priority.ALWAYS);

        container.getChildren().addAll(tournamentCard, fixtureCard);
        return container;
    }

    public void refresh() {
        if (userTable != null) {
            userTable.setItems(FXCollections.observableArrayList(authService.getAllUsers(currentUser)));
        }
        if (tournamentTable != null) {
            List<Tournament> tournaments = tournamentService.getAllTournaments();
            tournamentTable.setItems(FXCollections.observableArrayList(tournaments));
            matchTournamentBox.setItems(FXCollections.observableArrayList(tournaments));
            if (!tournaments.isEmpty() && matchTournamentBox.getValue() == null) {
                matchTournamentBox.setValue(tournaments.get(0));
            }
        }
        if (matchTeamBox != null) {
            List<Team> teams = clubService.getAllTeams();
            matchTeamBox.setItems(FXCollections.observableArrayList(teams));
            if (!teams.isEmpty() && matchTeamBox.getValue() == null) {
                matchTeamBox.setValue(teams.get(0));
            }
        }
        if (matchRefereeBox != null) {
            List<Referee> referees = new ArrayList<>();
            for (User u : authService.getAllUsers(currentUser)) {
                if (u instanceof Referee r) {
                    referees.add(r);
                }
            }
            matchRefereeBox.setItems(FXCollections.observableArrayList(referees));
            if (!referees.isEmpty() && matchRefereeBox.getValue() == null) {
                matchRefereeBox.setValue(referees.get(0));
            }
        }
        if (fixtureTable != null) {
            fixtureTable.setItems(FXCollections.observableArrayList(tournamentService.getAllMatches()));
        }
    }

    private <T> TableColumn<T, String> col(String title, java.util.function.Function<T, String> mapper) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new SimpleStringProperty(mapper.apply(data.getValue())));
        return column;
    }
}
