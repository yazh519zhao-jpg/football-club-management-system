package com.football.ui;

import com.football.model.Coach;
import com.football.model.Contract;
import com.football.model.Player;
import com.football.model.PlayerPosition;
import com.football.model.Staff;
import com.football.model.Team;
import com.football.model.TeamStatus;
import com.football.model.TransferRecord;
import com.football.model.User;
import com.football.service.ClubService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;

/**
 * ClubManager operations tab (FR-06 to FR-10, NFR-05):
 * - Teams CRUD (demonstrating Aggregation: deleting a team preserves its players & coaches)
 * - Players CRUD + Contract updates (preserving previous contract history)
 * - Coaches & Staff management
 * - Transfer Window (initiating player transfers and appending TransferRecords)
 */
public class ManagerTab {

    private final User currentUser;
    private final ClubService clubService;
    private final Runnable onDataChanged;

    private TableView<Team> teamTable;
    private TableView<Player> playerTable;
    private ListView<String> contractHistoryList;
    private TableView<Coach> coachTable;
    private TableView<Staff> staffTable;
    private TableView<TransferRecord> transferTable;

    private ComboBox<Team> assignCoachTeamBox;
    private ComboBox<Player> transferPlayerBox;
    private ComboBox<Team> transferTargetTeamBox;

    public ManagerTab(User currentUser, ClubService clubService, Runnable onDataChanged) {
        this.currentUser = currentUser;
        this.clubService = clubService;
        this.onDataChanged = onDataChanged;
    }

    public Node createContent() {
        TabPane subTabs = new TabPane();
        subTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        subTabs.getTabs().addAll(
                new Tab("Teams CRUD (FR-06)", buildTeamsPane()),
                new Tab("Players & Contracts (FR-07, FR-09)", buildPlayersAndContractsPane()),
                new Tab("Coaches & Staff (FR-08)", buildCoachesAndStaffPane()),
                new Tab("Transfer Window (FR-10)", buildTransferPane())
        );

        VBox wrapper = new VBox(subTabs);
        wrapper.setPadding(new Insets(12));
        VBox.setVgrow(subTabs, Priority.ALWAYS);

        refresh();
        return wrapper;
    }

    // -------------------------------------------------------------------------
    // Sub-tab 1: Teams CRUD
    // -------------------------------------------------------------------------
    private VBox buildTeamsPane() {
        VBox card = UiHelper.createCard(10);
        card.getChildren().add(UiHelper.createSectionTitle("Manage Teams (Aggregation with Players & Coaches)"));

        teamTable = new TableView<>();
        teamTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        teamTable.getColumns().addAll(
                col("ID", Team::getTeamId),
                col("Team Name", Team::getTeamName),
                col("Category", Team::getTeamCategory),
                col("Formation", Team::getFormation),
                col("Status", t -> t.getStatus().name()),
                col("Players", t -> String.valueOf(t.getActivePlayers().size())),
                col("Coaches", t -> String.valueOf(t.getCoaches().size()))
        );
        VBox.setVgrow(teamTable, Priority.ALWAYS);

        TextField nameField = new TextField();
        nameField.setPromptText("Team Name");
        TextField categoryField = new TextField();
        categoryField.setPromptText("Category (e.g. U21 Men)");
        TextField formationField = new TextField();
        formationField.setPromptText("Formation (e.g. 4-3-3)");
        ComboBox<TeamStatus> statusBox = new ComboBox<>();
        statusBox.getItems().addAll(TeamStatus.values());
        statusBox.setValue(TeamStatus.ACTIVE);

        teamTable.getSelectionModel().selectedItemProperty().addListener((obs, oldT, newT) -> {
            if (newT != null) {
                nameField.setText(newT.getTeamName());
                categoryField.setText(newT.getTeamCategory());
                formationField.setText(newT.getFormation());
                statusBox.setValue(newT.getStatus());
            }
        });

        Button addBtn = new Button("Create Team");
        addBtn.getStyleClass().add("primary-button");
        addBtn.setOnAction(e -> {
            if (nameField.getText().isBlank()) {
                UiHelper.showError("Invalid Input", "Team name is required.");
                return;
            }
            Team team = new Team(null, nameField.getText().trim(),
                    categoryField.getText().isBlank() ? "Senior" : categoryField.getText().trim(),
                    formationField.getText().isBlank() ? "4-4-2" : formationField.getText().trim(),
                    statusBox.getValue());
            clubService.createTeam(currentUser, team);
            nameField.clear();
            categoryField.clear();
            formationField.clear();
            refresh();
            onDataChanged.run();
            UiHelper.showInfo("Team Created", "Created team: " + team.getTeamName());
        });

        Button updateBtn = new Button("Update Selected");
        updateBtn.getStyleClass().add("secondary-button");
        updateBtn.setOnAction(e -> {
            Team selected = teamTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Select a team to update.");
                return;
            }
            selected.setTeamName(nameField.getText().trim());
            selected.setTeamCategory(categoryField.getText().trim());
            selected.setFormation(formationField.getText().trim());
            selected.setStatus(statusBox.getValue());
            clubService.updateTeam(currentUser, selected);
            refresh();
            onDataChanged.run();
            UiHelper.showInfo("Team Updated", "Updated team: " + selected.getTeamName());
        });

        Button deleteBtn = new Button("Delete Selected Team");
        deleteBtn.getStyleClass().add("danger-button");
        deleteBtn.setOnAction(e -> {
            Team selected = teamTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Select a team to delete.");
                return;
            }
            boolean confirmed = UiHelper.showConfirm(
                    "Confirm Team Deletion (Aggregation)",
                    "Delete team '" + selected.getTeamName() + "'?",
                    "Note: Because Team uses Aggregation (◇) for Players and Coaches, "
                            + "its " + selected.getActivePlayers().size() + " player(s) and "
                            + selected.getCoaches().size() + " coach(es) will NOT be deleted — they will simply become unassigned."
            );
            if (confirmed) {
                clubService.deleteTeam(currentUser, selected.getTeamId());
                refresh();
                onDataChanged.run();
                UiHelper.showInfo("Team Deleted",
                        "Team removed. All players and coaches remain safely stored in the system.");
            }
        });

        HBox formRow = new HBox(8, nameField, categoryField, formationField, statusBox, addBtn, updateBtn, deleteBtn);
        card.getChildren().addAll(teamTable, formRow);
        return card;
    }

    // -------------------------------------------------------------------------
    // Sub-tab 2: Players CRUD & Contract History (FR-07, FR-09, NFR-05)
    // -------------------------------------------------------------------------
    private VBox buildPlayersAndContractsPane() {
        VBox container = new VBox(10);
        container.setPadding(new Insets(6));

        VBox playerCard = UiHelper.createCard(8);
        playerCard.getChildren().add(UiHelper.createSectionTitle("Players Roster & CRUD"));

        playerTable = new TableView<>();
        playerTable.setPrefHeight(210);
        playerTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        playerTable.getColumns().addAll(
                col("ID", Player::getPlayerId),
                col("Name", Player::getName),
                col("Team", p -> p.getTeam() != null ? p.getTeam().getTeamName() : "Free Agent"),
                col("Position", p -> p.getPosition().name()),
                col("Age", p -> String.valueOf(p.getAge())),
                col("Rating", p -> String.format("%.1f", p.getRating())),
                col("Active Contract", p -> p.getContract() != null
                        ? p.getContract().getContractType() + " ($" + String.format("%,.0f", p.getContract().getSalary()) + ")"
                        : "None")
        );

        TextField pNameField = new TextField();
        pNameField.setPromptText("Player Name");
        TextField pEmailField = new TextField();
        pEmailField.setPromptText("Email");
        TextField pAgeField = new TextField();
        pAgeField.setPromptText("Age");
        pAgeField.setPrefWidth(65);
        ComboBox<PlayerPosition> pPosBox = new ComboBox<>();
        pPosBox.getItems().addAll(PlayerPosition.values());
        pPosBox.setValue(PlayerPosition.FORWARD);

        Button addPlayerBtn = new Button("Add Player");
        addPlayerBtn.getStyleClass().add("primary-button");
        addPlayerBtn.setOnAction(e -> {
            try {
                int age = Integer.parseInt(pAgeField.getText().trim());
                Player p = new Player(
                        null, pNameField.getText().trim(), pEmailField.getText().trim(), "123456",
                        age, "Male", "Healthy",
                        null, LocalDate.now().minusYears(age), pPosBox.getValue(),
                        180.0, 75.0, 78.0, "Paris, France", "New signing"
                );
                p.setEmailValidated(true);
                clubService.createPlayer(currentUser, p);
                pNameField.clear();
                pEmailField.clear();
                pAgeField.clear();
                refresh();
                onDataChanged.run();
                UiHelper.showInfo("Player Created", "Added player: " + p.getName());
            } catch (NumberFormatException nfe) {
                UiHelper.showError("Invalid Age", "Please enter a valid integer age.");
            } catch (Exception ex) {
                UiHelper.showError("Error", ex.getMessage());
            }
        });

        Button deletePlayerBtn = new Button("Delete Selected Player");
        deletePlayerBtn.getStyleClass().add("danger-button");
        deletePlayerBtn.setOnAction(e -> {
            Player selected = playerTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Selection", "Please select a player to delete.");
                return;
            }
            if (UiHelper.showConfirm("Delete Player", "Delete player " + selected.getName() + "?",
                    "This removes the player record from the club.")) {
                clubService.deletePlayer(currentUser, selected.getPlayerId());
                refresh();
                onDataChanged.run();
            }
        });

        HBox playerForm = new HBox(8, pNameField, pEmailField, pAgeField, pPosBox, addPlayerBtn, deletePlayerBtn);
        playerCard.getChildren().addAll(playerTable, playerForm);

        // Contract Update + Contract History panel
        VBox contractCard = UiHelper.createCard(8);
        contractCard.getChildren().add(UiHelper.createSectionTitle("Contract Management & History (FR-09 & NFR-05)"));

        TextField cTypeField = new TextField("Full-Time Renewal");
        TextField cSalaryField = new TextField();
        cSalaryField.setPromptText("Annual Salary (e.g. 160000)");
        TextField cBonusField = new TextField();
        cBonusField.setPromptText("Bonus (e.g. 20000)");
        TextField cMonthsField = new TextField("24");
        cMonthsField.setPrefWidth(70);

        Button updateContractBtn = new Button("Assign / Renew Contract");
        updateContractBtn.getStyleClass().add("secondary-button");
        updateContractBtn.setOnAction(e -> {
            Player selected = playerTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                UiHelper.showError("No Player Selected", "Select a player above before updating their contract.");
                return;
            }
            try {
                double salary = Double.parseDouble(cSalaryField.getText().trim());
                double bonus = cBonusField.getText().isBlank() ? 0.0 : Double.parseDouble(cBonusField.getText().trim());
                int months = Integer.parseInt(cMonthsField.getText().trim());

                Contract newContract = new Contract(
                        null, cTypeField.getText().trim(), salary, bonus, months,
                        LocalDate.now(), LocalDate.now().plusMonths(months)
                );
                clubService.assignOrUpdateContract(currentUser, selected, newContract);
                refresh();
                refreshContractHistory(selected);
                onDataChanged.run();
                UiHelper.showInfo("Contract Updated",
                        "New active contract assigned to " + selected.getName()
                                + ". Previous contract has been preserved in contract history!");
            } catch (NumberFormatException nfe) {
                UiHelper.showError("Invalid Number", "Please enter valid numeric salary, bonus, and duration.");
            } catch (Exception ex) {
                UiHelper.showError("Contract Error", ex.getMessage());
            }
        });

        HBox contractForm = new HBox(8,
                new Label("Type:"), cTypeField,
                new Label("Salary:"), cSalaryField,
                new Label("Bonus:"), cBonusField,
                new Label("Months:"), cMonthsField,
                updateContractBtn
        );

        contractHistoryList = new ListView<>();
        contractHistoryList.setPrefHeight(120);
        VBox.setVgrow(contractHistoryList, Priority.ALWAYS);

        playerTable.getSelectionModel().selectedItemProperty().addListener((obs, oldP, newP) -> refreshContractHistory(newP));

        contractCard.getChildren().addAll(contractForm, new Label("Archived Previous Contracts of Selected Player:"), contractHistoryList);
        VBox.setVgrow(contractCard, Priority.ALWAYS);

        container.getChildren().addAll(playerCard, contractCard);
        return container;
    }

    // -------------------------------------------------------------------------
    // Sub-tab 3: Coaches & Staff (FR-08)
    // -------------------------------------------------------------------------
    private VBox buildCoachesAndStaffPane() {
        VBox container = new VBox(12);
        container.setPadding(new Insets(6));

        VBox coachCard = UiHelper.createCard(8);
        coachCard.getChildren().add(UiHelper.createSectionTitle("Coaches & Team Assignment"));

        coachTable = new TableView<>();
        coachTable.setPrefHeight(170);
        coachTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        coachTable.getColumns().addAll(
                col("Coach ID", Coach::getCoachId),
                col("Name", Coach::getName),
                col("Role Type", c -> c.getClass().getSimpleName()),
                col("Designation", Coach::getDesignation),
                col("Assigned Team", c -> c.viewAssignedTeam() != null ? c.viewAssignedTeam().getTeamName() : "Unassigned")
        );

        assignCoachTeamBox = new ComboBox<>();
        assignCoachTeamBox.setPromptText("Target Team");
        Button assignBtn = new Button("Assign Selected Coach to Team");
        assignBtn.getStyleClass().add("primary-button");
        assignBtn.setOnAction(e -> {
            Coach coach = coachTable.getSelectionModel().getSelectedItem();
            Team team = assignCoachTeamBox.getValue();
            if (coach == null || team == null) {
                UiHelper.showError("Selection Required", "Select both a coach and a target team.");
                return;
            }
            clubService.assignCoachToTeam(currentUser, coach, team);
            refresh();
            onDataChanged.run();
            UiHelper.showInfo("Coach Assigned", coach.getName() + " assigned to " + team.getTeamName());
        });

        coachCard.getChildren().addAll(coachTable, new HBox(8, new Label("Assign to:"), assignCoachTeamBox, assignBtn));

        VBox staffCard = UiHelper.createCard(8);
        staffCard.getChildren().add(UiHelper.createSectionTitle("Club Staff CRUD"));

        staffTable = new TableView<>();
        staffTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        staffTable.getColumns().addAll(
                col("Staff ID", Staff::getStaffId),
                col("Name", Staff::getName),
                col("Email", Staff::getEmail),
                col("Staff Role", Staff::getStaffRole),
                col("Leave Days", s -> String.valueOf(s.getLeaveDays()))
        );
        VBox.setVgrow(staffTable, Priority.ALWAYS);

        TextField sNameField = new TextField();
        sNameField.setPromptText("Staff Name");
        TextField sEmailField = new TextField();
        sEmailField.setPromptText("Email");
        TextField sRoleField = new TextField();
        sRoleField.setPromptText("Role (e.g. Logistics)");

        Button addStaffBtn = new Button("Add Staff");
        addStaffBtn.getStyleClass().add("secondary-button");
        addStaffBtn.setOnAction(e -> {
            if (sNameField.getText().isBlank() || sEmailField.getText().isBlank()) {
                UiHelper.showError("Invalid Input", "Staff name and email are required.");
                return;
            }
            Staff staff = new Staff(null, sNameField.getText().trim(), sEmailField.getText().trim(), "123456",
                    30, "Unknown", "Healthy", null,
                    sRoleField.getText().isBlank() ? "Club Staff" : sRoleField.getText().trim(),
                    15, "Added by ClubManager");
            staff.setEmailValidated(true);
            clubService.createStaff(currentUser, staff);
            sNameField.clear();
            sEmailField.clear();
            sRoleField.clear();
            refresh();
            onDataChanged.run();
        });

        Button delStaffBtn = new Button("Delete Selected Staff");
        delStaffBtn.getStyleClass().add("danger-button");
        delStaffBtn.setOnAction(e -> {
            Staff selected = staffTable.getSelectionModel().getSelectedItem();
            if (selected != null) {
                clubService.deleteStaff(currentUser, selected.getStaffId());
                refresh();
                onDataChanged.run();
            }
        });

        staffCard.getChildren().addAll(staffTable, new HBox(8, sNameField, sEmailField, sRoleField, addStaffBtn, delStaffBtn));
        VBox.setVgrow(staffCard, Priority.ALWAYS);

        container.getChildren().addAll(coachCard, staffCard);
        return container;
    }

    // -------------------------------------------------------------------------
    // Sub-tab 4: Transfer Window (FR-10 & NFR-05)
    // -------------------------------------------------------------------------
    private VBox buildTransferPane() {
        VBox card = UiHelper.createCard(10);
        card.getChildren().add(UiHelper.createSectionTitle("Initiate Player Transfer (FR-10 & NFR-05)"));

        transferPlayerBox = new ComboBox<>();
        transferPlayerBox.setPromptText("Select Player");
        transferTargetTeamBox = new ComboBox<>();
        transferTargetTeamBox.setPromptText("Destination Team");

        ComboBox<String> transferTypeBox = new ComboBox<>();
        transferTypeBox.getItems().addAll("BUY / INTERNAL TRANSFER", "SELL TO EXTERNAL CLUB");
        transferTypeBox.setValue("BUY / INTERNAL TRANSFER");

        TextField seasonField = new TextField("2026-2027");
        TextField feeField = new TextField("5000000");
        TextField contractTypeField = new TextField("Full-Time Senior");

        Button executeTransferBtn = new Button("Initiate Transfer");
        executeTransferBtn.getStyleClass().add("primary-button");
        executeTransferBtn.setOnAction(e -> {
            Player player = transferPlayerBox.getValue();
            if (player == null) {
                UiHelper.showError("No Player", "Please select a player to transfer.");
                return;
            }
            try {
                double fee = Double.parseDouble(feeField.getText().trim());
                boolean isSale = "SELL TO EXTERNAL CLUB".equals(transferTypeBox.getValue());
                Team targetTeam = isSale ? null : transferTargetTeamBox.getValue();
                if (!isSale && targetTeam == null) {
                    UiHelper.showError("No Destination Team", "Please select a destination team.");
                    return;
                }

                String saleId = isSale ? "SALE-" + System.currentTimeMillis() % 10000 : "";
                String buyId = isSale ? "" : "BUY-" + System.currentTimeMillis() % 10000;

                TransferRecord record = new TransferRecord(
                        null, saleId, buyId, seasonField.getText().trim(),
                        fee, contractTypeField.getText().trim(), false
                );
                clubService.initiateTransfer(currentUser, player, player.getTeam(), targetTeam, record);
                refresh();
                onDataChanged.run();
                UiHelper.showInfo("Transfer Completed",
                        "TransferRecord " + record.getTransferId() + " saved for " + player.getName()
                                + " -> " + (targetTeam != null ? targetTeam.getTeamName() : "External Club"));
            } catch (NumberFormatException nfe) {
                UiHelper.showError("Invalid Fee", "Please enter a valid numeric transfer fee.");
            } catch (Exception ex) {
                UiHelper.showError("Transfer Error", ex.getMessage());
            }
        });

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.add(new Label("Player:"), 0, 0);
        grid.add(transferPlayerBox, 1, 0);
        grid.add(new Label("Transfer Mode:"), 2, 0);
        grid.add(transferTypeBox, 3, 0);
        grid.add(new Label("Target Team:"), 4, 0);
        grid.add(transferTargetTeamBox, 5, 0);

        grid.add(new Label("Season:"), 0, 1);
        grid.add(seasonField, 1, 1);
        grid.add(new Label("Fee ($):"), 2, 1);
        grid.add(feeField, 3, 1);
        grid.add(new Label("Contract:"), 4, 1);
        grid.add(new HBox(8, contractTypeField, executeTransferBtn), 5, 1);

        transferTable = new TableView<>();
        transferTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        transferTable.getColumns().addAll(
                col("Transfer ID", TransferRecord::getTransferId),
                col("Player", tr -> tr.getPlayer() != null ? tr.getPlayer().getName() : "-"),
                col("Current Team", tr -> tr.getPlayer() != null && tr.getPlayer().getTeam() != null
                        ? tr.getPlayer().getTeam().getTeamName() : "External / Free Agent"),
                col("Season", TransferRecord::getSeasonYear),
                col("Fee ($)", tr -> String.format("%,.0f", tr.getTransferFee())),
                col("Sale ID", TransferRecord::getSaleId),
                col("Buy ID", TransferRecord::getBuyId),
                col("Completed", tr -> tr.isCompleted() ? "Yes" : "No")
        );
        VBox.setVgrow(transferTable, Priority.ALWAYS);

        card.getChildren().addAll(grid, transferTable);
        return card;
    }

    public void refresh() {
        if (teamTable != null) {
            teamTable.setItems(FXCollections.observableArrayList(clubService.getAllTeams()));
        }
        if (playerTable != null) {
            Player sel = playerTable.getSelectionModel().getSelectedItem();
            playerTable.setItems(FXCollections.observableArrayList(clubService.getAllPlayers()));
            if (sel != null) {
                playerTable.getSelectionModel().select(sel);
                refreshContractHistory(sel);
            }
        }
        if (coachTable != null) {
            coachTable.setItems(FXCollections.observableArrayList(clubService.getAllCoaches()));
        }
        if (staffTable != null) {
            staffTable.setItems(FXCollections.observableArrayList(clubService.getAllStaff()));
        }
        if (assignCoachTeamBox != null) {
            assignCoachTeamBox.setItems(FXCollections.observableArrayList(clubService.getAllTeams()));
        }
        if (transferPlayerBox != null) {
            transferPlayerBox.setItems(FXCollections.observableArrayList(clubService.getAllPlayers()));
        }
        if (transferTargetTeamBox != null) {
            transferTargetTeamBox.setItems(FXCollections.observableArrayList(clubService.getAllTeams()));
        }
        if (transferTable != null) {
            transferTable.setItems(FXCollections.observableArrayList(clubService.getAllTransferRecords()));
        }
    }

    private void refreshContractHistory(Player player) {
        if (contractHistoryList == null) {
            return;
        }
        if (player == null) {
            contractHistoryList.setItems(FXCollections.observableArrayList());
            return;
        }
        var items = FXCollections.<String>observableArrayList();
        for (Contract old : clubService.getContractHistory(player)) {
            items.add(old.getContractId() + " | " + old.getContractType()
                    + " | Salary: $" + String.format("%,.0f", old.getSalary())
                    + " | Period: " + old.getStartDate() + " to " + old.getEndDate()
                    + " | Active: " + old.isContractActive());
        }
        if (items.isEmpty()) {
            items.add("(No archived previous contracts yet — renew contract above to see NFR-05 history in action)");
        }
        contractHistoryList.setItems(items);
    }

    private <T> TableColumn<T, String> col(String title, java.util.function.Function<T, String> mapper) {
        TableColumn<T, String> column = new TableColumn<>(title);
        column.setCellValueFactory(data -> new SimpleStringProperty(mapper.apply(data.getValue())));
        return column;
    }
}
