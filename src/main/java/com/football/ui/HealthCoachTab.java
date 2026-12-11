package com.football.ui;

import com.football.model.HealthCoach;
import com.football.model.Player;
import com.football.model.Staff;
import com.football.service.ClubService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * HealthCoach restricted medical operations tab (FR-15 & NFR-02):
 * - Exclusive view and edit access to protected Player and Staff medical notes
 * - Real-time player medical fitness evaluation
 */
public class HealthCoachTab {

    private final HealthCoach currentHealthCoach;
    private final ClubService clubService;
    private final Runnable onDataChanged;

    private TableView<Player> playerMedTable;
    private TableView<Staff> staffMedTable;

    public HealthCoachTab(HealthCoach currentHealthCoach, ClubService clubService, Runnable onDataChanged) {
        this.currentHealthCoach = currentHealthCoach;
        this.clubService = clubService;
        this.onDataChanged = onDataChanged;
    }

    public Node createContent() {
        VBox root = new VBox(12);
        root.setPadding(new Insets(12));

        // Top: Players Medical Records & Fitness Evaluation
        VBox playerCard = UiHelper.createCard(10);
        Label header = UiHelper.createSectionTitle(
                "Restricted Medical Portal (NFR-02) — Cert: " + currentHealthCoach.getMedicalCertId()
                        + " | " + currentHealthCoach.getSpecialization());
        header.setStyle("-fx-text-fill: #9b2c2c;");

        playerMedTable = new TableView<>();
        playerMedTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        playerMedTable.getColumns().addAll(
                col("Player ID", Player::getPlayerId),
                col("Name", Player::getName),
                col("Team", p -> p.getTeam() != null ? p.getTeam().getTeamName() : "Free Agent"),
                col("Position", p -> p.getPosition().name()),
                col("Private Medical Condition", p -> clubService.viewMedicalCondition(currentHealthCoach, p)),
                col("Fitness Evaluation", p -> clubService.evaluatePlayerFitness(currentHealthCoach, p)
                        ? "FIT TO PLAY" : "UNFIT / INJURED")
        );
        VBox.setVgrow(playerMedTable, Priority.ALWAYS);

        TextArea playerNotesArea = new TextArea();
        playerNotesArea.setPromptText("Select a player to update protected medical condition notes...");
        playerNotesArea.setPrefRowCount(2);
        playerNotesArea.setWrapText(true);

        playerMedTable.getSelectionModel().selectedItemProperty().addListener((obs, oldP, newP) -> {
            if (newP != null) {
                playerNotesArea.setText(clubService.viewMedicalCondition(currentHealthCoach, newP));
            }
        });

        Button savePlayerMedBtn = new Button("Update Player Medical Notes");
        savePlayerMedBtn.getStyleClass().add("danger-button");
        savePlayerMedBtn.setOnAction(e -> {
            Player selected = playerMedTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Please select a player first.");
                return;
            }
            clubService.updatePlayerMedicalNotes(currentHealthCoach, selected, playerNotesArea.getText().trim());
            refresh();
            onDataChanged.run();
            boolean fit = clubService.evaluatePlayerFitness(currentHealthCoach, selected);
            UiHelper.showInfo("Medical Notes Updated",
                    "Updated private medical record for " + selected.getName()
                            + "\nFitness Status: " + (fit ? "FIT TO PLAY" : "UNFIT / INJURED"));
        });

        Button evaluateBtn = new Button("Evaluate Selected Player Fitness");
        evaluateBtn.getStyleClass().add("secondary-button");
        evaluateBtn.setOnAction(e -> {
            Player selected = playerMedTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Please select a player to evaluate.");
                return;
            }
            boolean fit = clubService.evaluatePlayerFitness(currentHealthCoach, selected);
            UiHelper.showInfo("Fitness Evaluation Result",
                    "Player: " + selected.getName()
                            + "\nMedical Condition: " + clubService.viewMedicalCondition(currentHealthCoach, selected)
                            + "\nMatch Clearance: " + (fit ? "CLEARED / FIT TO PLAY" : "NOT CLEARED (INJURED / RECOVERING)"));
        });

        HBox playerActionRow = new HBox(10, savePlayerMedBtn, evaluateBtn);
        playerActionRow.setAlignment(Pos.CENTER_LEFT);

        playerCard.getChildren().addAll(header, playerMedTable, playerNotesArea, playerActionRow);
        VBox.setVgrow(playerCard, Priority.ALWAYS);

        // Bottom: Staff Medical Records
        VBox staffCard = UiHelper.createCard(8);
        staffCard.getChildren().add(UiHelper.createSectionTitle("Staff Medical Records (Restricted)"));

        staffMedTable = new TableView<>();
        staffMedTable.setPrefHeight(130);
        staffMedTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        staffMedTable.getColumns().addAll(
                col("Staff ID", Staff::getStaffId),
                col("Name", Staff::getName),
                col("Role", Staff::getStaffRole),
                col("Private Medical Condition", s -> clubService.viewMedicalCondition(currentHealthCoach, s))
        );

        TextField staffMedField = new TextField();
        staffMedField.setPromptText("Update selected staff medical info...");
        HBox.setHgrow(staffMedField, Priority.ALWAYS);

        staffMedTable.getSelectionModel().selectedItemProperty().addListener((obs, oldS, newS) -> {
            if (newS != null) {
                staffMedField.setText(clubService.viewMedicalCondition(currentHealthCoach, newS));
            }
        });

        Button saveStaffMedBtn = new Button("Update Staff Medical Info");
        saveStaffMedBtn.getStyleClass().add("primary-button");
        saveStaffMedBtn.setOnAction(e -> {
            Staff selected = staffMedTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Select a staff member first.");
                return;
            }
            clubService.updateStaffMedicalNotes(currentHealthCoach, selected, staffMedField.getText().trim());
            refresh();
            onDataChanged.run();
            UiHelper.showInfo("Updated", "Updated medical notes for staff member " + selected.getName());
        });

        staffCard.getChildren().addAll(staffMedTable, new HBox(10, staffMedField, saveStaffMedBtn));
        root.getChildren().addAll(playerCard, staffCard);

        refresh();
        return root;
    }

    public void refresh() {
        if (playerMedTable != null) {
            Player sel = playerMedTable.getSelectionModel().getSelectedItem();
            playerMedTable.setItems(FXCollections.observableArrayList(clubService.getAllPlayers()));
            if (sel != null) {
                playerMedTable.getSelectionModel().select(sel);
            }
        }
        if (staffMedTable != null) {
            Staff sel = staffMedTable.getSelectionModel().getSelectedItem();
            staffMedTable.setItems(FXCollections.observableArrayList(clubService.getAllStaff()));
            if (sel != null) {
                staffMedTable.getSelectionModel().select(sel);
            }
        }
    }

    private <T> TableColumn<T, String> col(String title, java.util.function.Function<T, String> mapper) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new SimpleStringProperty(mapper.apply(data.getValue())));
        return column;
    }
}
