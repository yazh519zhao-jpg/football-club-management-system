package com.football.ui;

import com.football.model.Player;
import com.football.model.Team;
import com.football.model.TeamCoach;
import com.football.service.ClubService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/**
 * TeamCoach operations tab (FR-14):
 * - Manage team roster (add / remove players)
 * - Designate team captain
 * - Update team tactical formation
 */
public class TeamCoachTab {

    private final TeamCoach currentCoach;
    private final ClubService clubService;
    private final Runnable onDataChanged;

    private ComboBox<Team> teamSelector;
    private ComboBox<String> formationBox;
    private Label captainLabel;
    private TableView<Player> rosterTable;
    private ComboBox<Player> availablePlayersBox;

    public TeamCoachTab(TeamCoach currentCoach, ClubService clubService, Runnable onDataChanged) {
        this.currentCoach = currentCoach;
        this.clubService = clubService;
        this.onDataChanged = onDataChanged;
    }

    public Node createContent() {
        VBox root = new VBox(12);
        root.setPadding(new Insets(12));

        // Top controls: Select team & edit formation
        VBox headerCard = UiHelper.createCard(10);
        headerCard.getChildren().add(UiHelper.createSectionTitle("Team Formation & Captain Control (FR-14)"));

        teamSelector = new ComboBox<>();
        teamSelector.setOnAction(e -> refreshRosterForSelectedTeam());

        formationBox = new ComboBox<>();
        formationBox.setEditable(true);
        formationBox.getItems().addAll("4-3-3", "4-4-2", "3-5-2", "4-2-3-1", "5-3-2");

        Button updateFormationBtn = new Button("Update Formation");
        updateFormationBtn.getStyleClass().add("primary-button");
        updateFormationBtn.setOnAction(e -> {
            Team team = teamSelector.getValue();
            String formation = formationBox.getEditor().getText().trim();
            if (team == null || formation.isBlank()) {
                UiHelper.showError("Invalid Input", "Select a team and enter a valid formation.");
                return;
            }
            clubService.updateTeamFormation(currentCoach, team, formation);
            refresh();
            onDataChanged.run();
            UiHelper.showInfo("Formation Updated", team.getTeamName() + " formation changed to " + formation);
        });

        captainLabel = new Label("Current Captain: -");
        captainLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #1b6b46;");

        HBox topRow = new HBox(10,
                new Label("Team:"), teamSelector,
                new Label("Formation:"), formationBox,
                updateFormationBtn,
                captainLabel
        );
        topRow.setAlignment(Pos.CENTER_LEFT);
        headerCard.getChildren().add(topRow);

        // Roster Table & Actions
        VBox rosterCard = UiHelper.createCard(10);
        rosterCard.getChildren().add(UiHelper.createSectionTitle("Active Team Roster"));

        rosterTable = new TableView<>();
        rosterTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        rosterTable.getColumns().addAll(
                col("Player ID", Player::getPlayerId),
                col("Name", Player::getName),
                col("Position", p -> p.getPosition().name()),
                col("Rating", p -> String.format("%.1f", p.getRating())),
                col("Captain", p -> {
                    Team t = teamSelector.getValue();
                    return (t != null && t.getCaptain() == p) ? "★ CAPTAIN" : "";
                }),
                col("Medical Status (NFR-02)", p -> clubService.viewMedicalCondition(currentCoach, p))
        );
        VBox.setVgrow(rosterTable, Priority.ALWAYS);

        Button setCaptainBtn = new Button("Set Selected as Captain");
        setCaptainBtn.getStyleClass().add("secondary-button");
        setCaptainBtn.setOnAction(e -> {
            Team team = teamSelector.getValue();
            Player player = rosterTable.getSelectionModel().getSelectedItem();
            if (team == null || player == null) {
                UiHelper.showError("No Selection", "Select a player from the roster to appoint as captain.");
                return;
            }
            clubService.setTeamCaptain(currentCoach, team, player);
            refreshRosterForSelectedTeam();
            onDataChanged.run();
            UiHelper.showInfo("Captain Appointed", player.getName() + " is now captain of " + team.getTeamName());
        });

        Button removePlayerBtn = new Button("Remove Selected from Roster");
        removePlayerBtn.getStyleClass().add("danger-button");
        removePlayerBtn.setOnAction(e -> {
            Team team = teamSelector.getValue();
            Player player = rosterTable.getSelectionModel().getSelectedItem();
            if (team == null || player == null) {
                UiHelper.showError("No Selection", "Select a player to remove from the roster.");
                return;
            }
            clubService.removePlayerFromRoster(currentCoach, team, player);
            refresh();
            onDataChanged.run();
            UiHelper.showInfo("Player Removed", player.getName() + " removed from " + team.getTeamName());
        });

        availablePlayersBox = new ComboBox<>();
        availablePlayersBox.setPromptText("Select player to add...");
        Button addPlayerBtn = new Button("Add Player to Roster");
        addPlayerBtn.getStyleClass().add("primary-button");
        addPlayerBtn.setOnAction(e -> {
            Team team = teamSelector.getValue();
            Player player = availablePlayersBox.getValue();
            if (team == null || player == null) {
                UiHelper.showError("Selection Required", "Choose a player to add to this team.");
                return;
            }
            clubService.addPlayerToRoster(currentCoach, team, player);
            refresh();
            onDataChanged.run();
            UiHelper.showInfo("Player Added", player.getName() + " added to " + team.getTeamName());
        });

        HBox actionBar = new HBox(10, setCaptainBtn, removePlayerBtn, new Label("Add Player:"), availablePlayersBox, addPlayerBtn);
        actionBar.setAlignment(Pos.CENTER_LEFT);

        rosterCard.getChildren().addAll(rosterTable, actionBar);
        VBox.setVgrow(rosterCard, Priority.ALWAYS);

        root.getChildren().addAll(headerCard, rosterCard);
        refresh();
        return root;
    }

    public void refresh() {
        List<Team> teams = clubService.getAllTeams();
        Team selected = teamSelector.getValue();
        teamSelector.setItems(FXCollections.observableArrayList(teams));

        if (selected != null && teams.contains(selected)) {
            teamSelector.setValue(selected);
        } else if (currentCoach.viewAssignedTeam() != null) {
            teamSelector.setValue(currentCoach.viewAssignedTeam());
        } else if (!teams.isEmpty()) {
            teamSelector.setValue(teams.get(0));
        }
        refreshRosterForSelectedTeam();
    }

    private void refreshRosterForSelectedTeam() {
        Team team = teamSelector.getValue();
        if (team == null) {
            rosterTable.setItems(FXCollections.observableArrayList());
            captainLabel.setText("Current Captain: -");
            return;
        }
        formationBox.setValue(team.getFormation());
        formationBox.getEditor().setText(team.getFormation());
        captainLabel.setText("Current Captain: " + (team.getCaptain() != null ? team.getCaptain().getName() : "None"));
        rosterTable.setItems(FXCollections.observableArrayList(team.getActivePlayers()));

        List<Player> notInTeam = new ArrayList<>();
        for (Player p : clubService.getAllPlayers()) {
            if (!team.getActivePlayers().contains(p)) {
                notInTeam.add(p);
            }
        }
        availablePlayersBox.setItems(FXCollections.observableArrayList(notInTeam));
    }

    private <T> TableColumn<T, String> col(String title, java.util.function.Function<T, String> mapper) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new SimpleStringProperty(mapper.apply(data.getValue())));
        return column;
    }
}
