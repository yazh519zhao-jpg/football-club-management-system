package com.football.ui;

import com.football.model.CardRecord;
import com.football.model.Match;
import com.football.model.Player;
import com.football.model.PlayerPosition;
import com.football.model.Team;
import com.football.model.TransferRecord;
import com.football.model.User;
import com.football.service.ClubService;
import com.football.service.TournamentService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;

/**
 * Read-only Club & Tournament Overview tab visible to all authenticated roles.
 * Clearly demonstrates NFR-02 medical privacy: only HealthCoach sees real medical notes;
 * all other roles see "*** Restricted: HealthCoach Only ***".
 */
public class OverviewTab {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final User currentUser;
    private final ClubService clubService;
    private final TournamentService tournamentService;

    private TableView<Player> playerTable;
    private TableView<Team> teamTable;
    private TableView<Match> matchTable;
    private TableView<TransferRecord> transferTable;
    private TableView<CardRecord> cardTable;

    private TextField searchPlayerField;
    private ComboBox<String> positionFilterBox;

    public OverviewTab(User currentUser, ClubService clubService, TournamentService tournamentService) {
        this.currentUser = currentUser;
        this.clubService = clubService;
        this.tournamentService = tournamentService;
    }

    public Node createContent() {
        TabPane subTabs = new TabPane();
        subTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        subTabs.getTabs().addAll(
                new Tab("Players Directory", buildPlayersPane()),
                new Tab("Teams Overview", buildTeamsPane()),
                new Tab("Fixtures & Results", buildMatchesPane()),
                new Tab("Transfer & Card History (NFR-05)", buildHistoryPane())
        );

        VBox wrapper = new VBox(subTabs);
        wrapper.setPadding(new Insets(12));
        VBox.setVgrow(subTabs, Priority.ALWAYS);

        refresh();
        return wrapper;
    }

    private VBox buildPlayersPane() {
        VBox card = UiHelper.createCard(10);

        searchPlayerField = new TextField();
        searchPlayerField.setPromptText("Search by player name, ID, or location...");
        searchPlayerField.setPrefWidth(280);
        searchPlayerField.textProperty().addListener((obs, oldV, newV) -> refreshPlayers());

        positionFilterBox = new ComboBox<>();
        positionFilterBox.getItems().add("ALL POSITIONS");
        for (PlayerPosition pos : PlayerPosition.values()) {
            positionFilterBox.getItems().add(pos.name());
        }
        positionFilterBox.setValue("ALL POSITIONS");
        positionFilterBox.setOnAction(e -> refreshPlayers());

        Button refreshBtn = new Button("Refresh");
        refreshBtn.setOnAction(e -> refresh());

        HBox filterBar = new HBox(10,
                UiHelper.createSectionTitle("Players Directory"),
                searchPlayerField,
                positionFilterBox,
                refreshBtn
        );
        filterBar.setAlignment(Pos.CENTER_LEFT);

        playerTable = new TableView<>();
        playerTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        TableColumn<Player, String> idCol = col("Player ID", Player::getPlayerId);
        TableColumn<Player, String> nameCol = col("Name", Player::getName);
        TableColumn<Player, String> teamCol = col("Team",
                p -> p.getTeam() != null ? p.getTeam().getTeamName() : "Free Agent");
        TableColumn<Player, String> posCol = col("Position",
                p -> p.getPosition() != null ? p.getPosition().name() : "-");
        TableColumn<Player, String> ratingCol = col("Rating",
                p -> String.format("%.1f", p.getRating()));
        TableColumn<Player, String> contractCol = col("Active Contract",
                p -> p.getContract() != null
                        ? p.getContract().getContractType() + " ($" + String.format("%,.0f", p.getContract().getSalary()) + ")"
                        : "None");
        // NFR-02: Calls ClubService.viewMedicalCondition -> masked for all non-HealthCoach roles
        TableColumn<Player, String> medicalCol = col("Medical Condition (NFR-02)",
                p -> clubService.viewMedicalCondition(currentUser, p));
        TableColumn<Player, String> descCol = col("Tactical Description",
                p -> p.getPlayerDescription() != null ? p.getPlayerDescription() : "");

        playerTable.getColumns().addAll(idCol, nameCol, teamCol, posCol, ratingCol, contractCol, medicalCol, descCol);
        VBox.setVgrow(playerTable, Priority.ALWAYS);

        card.getChildren().addAll(filterBar, playerTable);
        return card;
    }

    private VBox buildTeamsPane() {
        VBox card = UiHelper.createCard(10);
        card.getChildren().add(UiHelper.createSectionTitle("Teams & Standings"));

        teamTable = new TableView<>();
        teamTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        teamTable.getColumns().addAll(
                col("Team ID", Team::getTeamId),
                col("Team Name", Team::getTeamName),
                col("Category", Team::getTeamCategory),
                col("Formation", Team::getFormation),
                col("Captain", t -> t.getCaptain() != null ? t.getCaptain().getName() : "Unassigned"),
                col("Squad Size", t -> String.valueOf(t.getActivePlayers().size())),
                col("W-D-L", t -> t.getWins() + "-" + t.getDraws() + "-" + t.getLosses()),
                col("Win Ratio", t -> String.format("%.0f%%", t.calculateWinRatio() * 100)),
                col("Status", t -> t.getStatus() != null ? t.getStatus().name() : "-")
        );
        VBox.setVgrow(teamTable, Priority.ALWAYS);

        card.getChildren().add(teamTable);
        return card;
    }

    private VBox buildMatchesPane() {
        VBox card = UiHelper.createCard(10);
        card.getChildren().add(UiHelper.createSectionTitle("Tournament Fixtures & Match Results"));

        matchTable = new TableView<>();
        matchTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        matchTable.getColumns().addAll(
                col("Match ID", Match::getMatchId),
                col("Tournament", m -> m.getTournament() != null ? m.getTournament().getTournamentName() : "-"),
                col("Club Team", m -> m.getTeam() != null ? m.getTeam().getTeamName() : "-"),
                col("Opponent", Match::getOpponentName),
                col("Date & Time", m -> m.getMatchDateTime() != null ? m.getMatchDateTime().format(DATE_FMT) : "-"),
                col("Stadium", Match::getStadiumArea),
                col("Score", m -> m.getGoalsFor() + " - " + m.getGoalsAgainst()),
                col("Status", m -> m.getResultStatus() != null ? m.getResultStatus().name() : "-"),
                col("Cards", m -> String.valueOf(m.getCardRecords().size()))
        );
        VBox.setVgrow(matchTable, Priority.ALWAYS);

        card.getChildren().add(matchTable);
        return card;
    }

    private VBox buildHistoryPane() {
        VBox container = new VBox(12);
        container.setPadding(new Insets(6));

        VBox transferCard = UiHelper.createCard(8);
        transferCard.getChildren().add(UiHelper.createSectionTitle("Player Transfer History (Append-Only)"));
        transferTable = new TableView<>();
        transferTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        transferTable.getColumns().addAll(
                col("Transfer ID", TransferRecord::getTransferId),
                col("Player", tr -> tr.getPlayer() != null ? tr.getPlayer().getName() : "-"),
                col("Season", TransferRecord::getSeasonYear),
                col("Sale ID", tr -> tr.getSaleId() != null ? tr.getSaleId() : "-"),
                col("Buy ID", tr -> tr.getBuyId() != null ? tr.getBuyId() : "-"),
                col("Fee ($)", tr -> String.format("%,.0f", tr.getTransferFee())),
                col("Contract Type", TransferRecord::getContractType),
                col("Completed", tr -> tr.isCompleted() ? "Yes" : "No")
        );
        VBox.setVgrow(transferTable, Priority.ALWAYS);
        transferCard.getChildren().add(transferTable);

        VBox cardHistoryBox = UiHelper.createCard(8);
        cardHistoryBox.getChildren().add(UiHelper.createSectionTitle("Disciplinary Card History (Append-Only)"));
        cardTable = new TableView<>();
        cardTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        cardTable.getColumns().addAll(
                col("Card ID", CardRecord::getCardId),
                col("Player", c -> c.getPlayer() != null ? c.getPlayer().getName() : "-"),
                col("Type", c -> c.getCardType() != null ? c.getCardType().name() : "-"),
                col("Minute", c -> c.getMinuteIssued() + "'"),
                col("Reason", CardRecord::getReason),
                col("Summary", CardRecord::getCardSummary)
        );
        VBox.setVgrow(cardTable, Priority.ALWAYS);
        cardHistoryBox.getChildren().add(cardTable);

        VBox.setVgrow(transferCard, Priority.ALWAYS);
        VBox.setVgrow(cardHistoryBox, Priority.ALWAYS);
        container.getChildren().addAll(transferCard, cardHistoryBox);
        return container;
    }

    public void refresh() {
        refreshPlayers();
        if (teamTable != null) {
            teamTable.setItems(FXCollections.observableArrayList(clubService.getAllTeams()));
        }
        if (matchTable != null) {
            matchTable.setItems(FXCollections.observableArrayList(tournamentService.getAllMatches()));
        }
        if (transferTable != null) {
            transferTable.setItems(FXCollections.observableArrayList(clubService.getAllTransferRecords()));
        }
        if (cardTable != null) {
            cardTable.setItems(FXCollections.observableArrayList(tournamentService.getAllCardRecords()));
        }
    }

    private void refreshPlayers() {
        if (playerTable == null) {
            return;
        }
        String keyword = (searchPlayerField != null) ? searchPlayerField.getText() : "";
        PlayerPosition posFilter = null;
        if (positionFilterBox != null && !"ALL POSITIONS".equals(positionFilterBox.getValue())) {
            posFilter = PlayerPosition.valueOf(positionFilterBox.getValue());
        }
        playerTable.setItems(FXCollections.observableArrayList(clubService.searchPlayers(keyword, posFilter)));
    }

    private <T> TableColumn<T, String> col(String title, java.util.function.Function<T, String> mapper) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new SimpleStringProperty(mapper.apply(data.getValue())));
        return column;
    }
}
