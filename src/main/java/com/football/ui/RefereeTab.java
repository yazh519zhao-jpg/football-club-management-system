package com.football.ui;

import com.football.model.CardRecord;
import com.football.model.CardType;
import com.football.model.Match;
import com.football.model.Player;
import com.football.model.User;
import com.football.service.ClubService;
import com.football.service.TournamentService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;

/**
 * Referee operations tab (FR-12 & FR-13):
 * - Record final match goals and automatically compute MatchStatus (WIN/LOSS/DRAW)
 * - Issue YELLOW / RED / SECOND_YELLOW cards to players and inspect match card records
 */
public class RefereeTab {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final User currentUser;
    private final ClubService clubService;
    private final TournamentService tournamentService;
    private final Runnable onDataChanged;

    private TableView<Match> matchTable;
    private TableView<CardRecord> matchCardsTable;
    private ComboBox<Player> playerCombo;

    public RefereeTab(User currentUser, ClubService clubService,
                      TournamentService tournamentService, Runnable onDataChanged) {
        this.currentUser = currentUser;
        this.clubService = clubService;
        this.tournamentService = tournamentService;
        this.onDataChanged = onDataChanged;
    }

    public Node createContent() {
        VBox root = new VBox(12);
        root.setPadding(new Insets(12));

        // Top: Match selection table
        VBox matchCard = UiHelper.createCard(8);
        matchCard.getChildren().add(UiHelper.createSectionTitle("Select a Match to Officiate"));

        matchTable = new TableView<>();
        matchTable.setPrefHeight(200);
        matchTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        matchTable.getColumns().addAll(
                col("Match ID", Match::getMatchId),
                col("Tournament", m -> m.getTournament() != null ? m.getTournament().getTournamentName() : "-"),
                col("Club Team", m -> m.getTeam() != null ? m.getTeam().getTeamName() : "-"),
                col("Opponent", Match::getOpponentName),
                col("Date", m -> m.getMatchDateTime() != null ? m.getMatchDateTime().format(DATE_FMT) : "-"),
                col("Score", m -> m.getGoalsFor() + " - " + m.getGoalsAgainst()),
                col("Status", m -> m.getResultStatus().name()),
                col("Cards", m -> String.valueOf(m.getCardRecords().size()))
        );
        matchTable.getSelectionModel().selectedItemProperty().addListener((obs, oldM, newM) -> refreshMatchCards(newM));
        matchCard.getChildren().add(matchTable);

        // Bottom Left: Record Match Score (FR-12)
        VBox scoreCard = UiHelper.createCard(10);
        scoreCard.setPrefWidth(360);
        scoreCard.getChildren().add(UiHelper.createSectionTitle("Record Match Result (FR-12)"));

        TextField goalsForField = new TextField();
        goalsForField.setPromptText("e.g. 2");
        TextField goalsAgainstField = new TextField();
        goalsAgainstField.setPromptText("e.g. 1");

        GridPane scoreGrid = new GridPane();
        scoreGrid.setHgap(10);
        scoreGrid.setVgap(8);
        scoreGrid.add(new Label("Club Goals (Goals For):"), 0, 0);
        scoreGrid.add(goalsForField, 1, 0);
        scoreGrid.add(new Label("Opponent Goals (Goals Against):"), 0, 1);
        scoreGrid.add(goalsAgainstField, 1, 1);

        Button saveScoreBtn = new Button("Save Match Score");
        saveScoreBtn.getStyleClass().add("primary-button");
        saveScoreBtn.setOnAction(e -> {
            Match selected = matchTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Match Selected", "Please select a match from the table above.");
                return;
            }
            try {
                int gf = Integer.parseInt(goalsForField.getText().trim());
                int ga = Integer.parseInt(goalsAgainstField.getText().trim());
                tournamentService.recordMatchResult(currentUser, selected, gf, ga);
                refresh();
                onDataChanged.run();
                UiHelper.showInfo("Result Recorded",
                        "Match " + selected.getMatchId() + " updated to " + gf + " - " + ga
                                + " (" + selected.getResultStatus() + ").");
            } catch (NumberFormatException nfe) {
                UiHelper.showError("Invalid Score", "Please enter valid integer goal numbers.");
            } catch (Exception ex) {
                UiHelper.showError("Error", ex.getMessage());
            }
        });
        scoreCard.getChildren().addAll(scoreGrid, saveScoreBtn);

        // Bottom Right: Issue Card (FR-13) + Match Cards Table
        VBox cardIssueBox = UiHelper.createCard(10);
        cardIssueBox.getChildren().add(UiHelper.createSectionTitle("Issue Disciplinary Card (FR-13)"));

        playerCombo = new ComboBox<>();
        playerCombo.setPromptText("Select Player");
        ComboBox<CardType> cardTypeCombo = new ComboBox<>();
        cardTypeCombo.getItems().addAll(CardType.values());
        cardTypeCombo.setValue(CardType.YELLOW);

        TextField minuteField = new TextField();
        minuteField.setPromptText("Minute (0-130)");
        minuteField.setPrefWidth(100);
        TextField reasonField = new TextField();
        reasonField.setPromptText("Reason (e.g. Reckless tackle)");

        Button issueCardBtn = new Button("Issue Card");
        issueCardBtn.getStyleClass().add("danger-button");
        issueCardBtn.setOnAction(e -> {
            Match selected = matchTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Match Selected", "Please select a match first.");
                return;
            }
            if (playerCombo.getValue() == null) {
                UiHelper.showError("No Player Selected", "Please select the player receiving the card.");
                return;
            }
            try {
                int minute = Integer.parseInt(minuteField.getText().trim());
                CardRecord card = tournamentService.issueCard(
                        currentUser, selected, playerCombo.getValue(),
                        cardTypeCombo.getValue(), minute, reasonField.getText().trim()
                );
                minuteField.clear();
                reasonField.clear();
                refresh();
                refreshMatchCards(selected);
                onDataChanged.run();
                UiHelper.showInfo("Card Issued", "Recorded: " + card.getCardSummary());
            } catch (NumberFormatException nfe) {
                UiHelper.showError("Invalid Minute", "Please enter an integer minute (0 - 130).");
            } catch (Exception ex) {
                UiHelper.showError("Error", ex.getMessage());
            }
        });

        HBox cardFormRow = new HBox(8, playerCombo, cardTypeCombo, minuteField, reasonField, issueCardBtn);

        matchCardsTable = new TableView<>();
        matchCardsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        matchCardsTable.getColumns().addAll(
                col("Card ID", CardRecord::getCardId),
                col("Player", c -> c.getPlayer() != null ? c.getPlayer().getName() : "-"),
                col("Card Type", c -> c.getCardType().name()),
                col("Minute", c -> c.getMinuteIssued() + "'"),
                col("Reason", CardRecord::getReason)
        );
        VBox.setVgrow(matchCardsTable, Priority.ALWAYS);

        cardIssueBox.getChildren().addAll(cardFormRow, new Label("Cards Issued in Selected Match:"), matchCardsTable);
        HBox.setHgrow(cardIssueBox, Priority.ALWAYS);

        HBox bottomRow = new HBox(12, scoreCard, cardIssueBox);
        VBox.setVgrow(bottomRow, Priority.ALWAYS);

        root.getChildren().addAll(matchCard, bottomRow);
        refresh();
        return root;
    }

    public void refresh() {
        Match previouslySelected = matchTable != null ? matchTable.getSelectionModel().getSelectedItem() : null;
        if (matchTable != null) {
            matchTable.setItems(FXCollections.observableArrayList(tournamentService.getAllMatches()));
            if (previouslySelected != null) {
                matchTable.getSelectionModel().select(previouslySelected);
            } else if (!matchTable.getItems().isEmpty()) {
                matchTable.getSelectionModel().select(0);
            }
            refreshMatchCards(matchTable.getSelectionModel().getSelectedItem());
        }
        if (playerCombo != null) {
            playerCombo.setItems(FXCollections.observableArrayList(clubService.getAllPlayers()));
            if (!playerCombo.getItems().isEmpty() && playerCombo.getValue() == null) {
                playerCombo.setValue(playerCombo.getItems().get(0));
            }
        }
    }

    private void refreshMatchCards(Match match) {
        if (matchCardsTable != null) {
            matchCardsTable.setItems(FXCollections.observableArrayList(tournamentService.getMatchCards(match)));
        }
    }

    private <T> TableColumn<T, String> col(String title, java.util.function.Function<T, String> mapper) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new SimpleStringProperty(mapper.apply(data.getValue())));
        return column;
    }
}
