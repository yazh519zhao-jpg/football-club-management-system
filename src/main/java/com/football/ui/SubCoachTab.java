package com.football.ui;

import com.football.model.Player;
import com.football.model.SubCoach;
import com.football.model.Team;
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
 * SubCoach operations tab (FR-15):
 * - Edit player technical descriptions and tactical notes
 * - Suggest player performance ratings
 * - Assist tactical training sessions
 */
public class SubCoachTab {

    private final SubCoach currentSubCoach;
    private final ClubService clubService;
    private final Runnable onDataChanged;

    private TableView<Player> playerTable;
    private TextArea descriptionArea;
    private TextField ratingField;

    public SubCoachTab(SubCoach currentSubCoach, ClubService clubService, Runnable onDataChanged) {
        this.currentSubCoach = currentSubCoach;
        this.clubService = clubService;
        this.onDataChanged = onDataChanged;
    }

    public Node createContent() {
        VBox root = new VBox(12);
        root.setPadding(new Insets(12));

        VBox tableCard = UiHelper.createCard(8);
        tableCard.getChildren().add(UiHelper.createSectionTitle(
                "Player Technical Scouting & Rating Suggestions (FR-15) — Specialty: " + currentSubCoach.getSpecialtyArea()));

        playerTable = new TableView<>();
        playerTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        playerTable.getColumns().addAll(
                col("Player ID", Player::getPlayerId),
                col("Name", Player::getName),
                col("Team", p -> p.getTeam() != null ? p.getTeam().getTeamName() : "Free Agent"),
                col("Position", p -> p.getPosition().name()),
                col("Rating", p -> String.format("%.1f", p.getRating())),
                col("Technical Description & Tactical Notes", p -> p.getPlayerDescription() != null ? p.getPlayerDescription() : ""),
                col("Medical Status (NFR-02)", p -> clubService.viewMedicalCondition(currentSubCoach, p))
        );
        VBox.setVgrow(playerTable, Priority.ALWAYS);
        tableCard.getChildren().add(playerTable);
        VBox.setVgrow(tableCard, Priority.ALWAYS);

        // Editor panel
        VBox editCard = UiHelper.createCard(10);
        editCard.getChildren().add(UiHelper.createSectionTitle("Edit Selected Player's Tactical Notes & Suggested Rating"));

        descriptionArea = new TextArea();
        descriptionArea.setPromptText("Select a player above to edit their tactical notes and technical description...");
        descriptionArea.setPrefRowCount(3);
        descriptionArea.setWrapText(true);

        ratingField = new TextField();
        ratingField.setPromptText("Rating (0 - 100)");
        ratingField.setPrefWidth(120);

        playerTable.getSelectionModel().selectedItemProperty().addListener((obs, oldP, newP) -> {
            if (newP != null) {
                descriptionArea.setText(newP.getPlayerDescription() != null ? newP.getPlayerDescription() : "");
                ratingField.setText(String.format("%.1f", newP.getRating()));
            }
        });

        Button saveDescBtn = new Button("Save Description");
        saveDescBtn.getStyleClass().add("primary-button");
        saveDescBtn.setOnAction(e -> {
            Player selected = playerTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Please select a player first.");
                return;
            }
            clubService.updatePlayerDescription(currentSubCoach, selected, descriptionArea.getText().trim());
            refresh();
            onDataChanged.run();
            UiHelper.showInfo("Description Saved", "Updated tactical notes for " + selected.getName());
        });

        Button suggestRatingBtn = new Button("Submit Suggested Rating");
        suggestRatingBtn.getStyleClass().add("secondary-button");
        suggestRatingBtn.setOnAction(e -> {
            Player selected = playerTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Please select a player first.");
                return;
            }
            try {
                double rating = Double.parseDouble(ratingField.getText().trim());
                clubService.suggestPlayerRating(currentSubCoach, selected, rating);
                refresh();
                onDataChanged.run();
                UiHelper.showInfo("Rating Updated", selected.getName() + " rating updated to " + rating);
            } catch (NumberFormatException nfe) {
                UiHelper.showError("Invalid Rating", "Please enter a valid number between 0 and 100.");
            } catch (Exception ex) {
                UiHelper.showError("Error", ex.getMessage());
            }
        });

        Button trainingBtn = new Button("Log Tactical Training Session (Assigned Team)");
        trainingBtn.setOnAction(e -> {
            Team assigned = currentSubCoach.viewAssignedTeam();
            if (assigned == null) {
                UiHelper.showError("No Assigned Team", "You are not currently assigned to a team.");
                return;
            }
            clubService.assistTacticalTraining(currentSubCoach, assigned);
            onDataChanged.run();
            UiHelper.showInfo("Training Logged",
                    "Logged tactical training session for all " + assigned.getActivePlayers().size()
                            + " players in " + assigned.getTeamName() + ".");
        });

        HBox actionRow = new HBox(10, saveDescBtn, new Label("Rating:"), ratingField, suggestRatingBtn, trainingBtn);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        editCard.getChildren().addAll(descriptionArea, actionRow);
        root.getChildren().addAll(tableCard, editCard);

        refresh();
        return root;
    }

    public void refresh() {
        if (playerTable != null) {
            Player sel = playerTable.getSelectionModel().getSelectedItem();
            playerTable.setItems(FXCollections.observableArrayList(clubService.getAllPlayers()));
            if (sel != null) {
                playerTable.getSelectionModel().select(sel);
            }
        }
    }

    private <T> TableColumn<T, String> col(String title, java.util.function.Function<T, String> mapper) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new SimpleStringProperty(mapper.apply(data.getValue())));
        return column;
    }
}
