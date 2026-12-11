package com.football.ui;

import com.football.model.Administrator;
import com.football.model.ClubManager;
import com.football.model.HealthCoach;
import com.football.model.Referee;
import com.football.model.SubCoach;
import com.football.model.TeamCoach;
import com.football.model.User;
import com.football.repository.DataStore;
import com.football.service.AuthService;
import com.football.service.ClubService;
import com.football.service.TournamentService;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * Main Role-Based Dashboard (FR-04):
 * - Top status bar showing logged-in user name, role badge, Cloud SQL storage status badge,
 *   Refresh Data button for multi-user sync, and Switch Account / Logout button
 * - Dynamic TabPane loading the appropriate operational tabs for the current role + shared Overview tab
 */
public class DashboardView {

    private final User currentUser;
    private final AuthService authService;
    private final ClubService clubService;
    private final TournamentService tournamentService;
    private final Consumer<User> onRefreshDashboard;
    private final Runnable onLogout;

    public DashboardView(User currentUser, AuthService authService, ClubService clubService,
                         TournamentService tournamentService, Consumer<User> onRefreshDashboard,
                         Runnable onLogout) {
        this.currentUser = currentUser;
        this.authService = authService;
        this.clubService = clubService;
        this.tournamentService = tournamentService;
        this.onRefreshDashboard = onRefreshDashboard;
        this.onLogout = onLogout;
    }

    public Parent createView() {
        BorderPane root = new BorderPane();
        root.setTop(buildTopStatusBar());
        root.setCenter(buildRoleTabs());
        return root;
    }

    private HBox buildTopStatusBar() {
        HBox bar = new HBox(12);
        bar.getStyleClass().add("top-bar");
        bar.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("Football Club & Tournament Management System");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("Role-Based Operations Dashboard");
        subtitle.getStyleClass().add("app-subtitle");
        VBox titleBox = new VBox(2, title, subtitle);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        DataStore dataStore = DataStore.getInstance();
        Label storageBadge = UiHelper.createStorageBadge(dataStore.isCloudConnected());

        Button refreshDataBtn = new Button("Refresh Data");
        refreshDataBtn.getStyleClass().add("secondary-button");
        refreshDataBtn.setOnAction(e -> {
            boolean connected = dataStore.refreshFromCloud();
            UiHelper.updateStorageBadge(storageBadge, connected);
            User refreshedUser = authService.findUserById(currentUser.getUserId());
            if (refreshedUser == null) {
                refreshedUser = authService.findUserByEmail(currentUser.getEmail());
            }
            if (refreshedUser != null) {
                onRefreshDashboard.accept(refreshedUser);
            } else {
                onRefreshDashboard.accept(currentUser);
            }
            if (connected) {
                UiHelper.showInfo("Cloud SQL Synchronized",
                        "Latest club and tournament data has been refreshed from Google Cloud SQL.");
            } else {
                UiHelper.showInfo("Offline Demo Mode",
                        "Google Cloud SQL is currently unreachable. Running with local in-memory data.");
            }
        });

        String roleName = authService.getRoleName(currentUser);
        Label userNameLabel = new Label("Signed in as: " + currentUser.getName());
        userNameLabel.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 13px;");
        Label roleBadge = UiHelper.createRoleBadge(roleName);

        Button logoutBtn = new Button("Switch Account / Logout");
        logoutBtn.getStyleClass().add("danger-button");
        logoutBtn.setOnAction(e -> {
            authService.logout();
            onLogout.run();
        });

        bar.getChildren().addAll(titleBox, spacer, storageBadge, refreshDataBtn, userNameLabel, roleBadge, logoutBtn);
        return bar;
    }

    private TabPane buildRoleTabs() {
        TabPane tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        OverviewTab overviewTab = new OverviewTab(currentUser, clubService, tournamentService);
        Runnable refreshOverview = overviewTab::refresh;

        // Dynamically load role-specific operational tabs based on authenticated user's concrete class
        if (currentUser instanceof Administrator) {
            AdminTab adminTab = new AdminTab(currentUser, authService, clubService, tournamentService, refreshOverview);
            tabPane.getTabs().add(new Tab("Administrator Console", adminTab.createContent()));
        } else if (currentUser instanceof ClubManager) {
            ManagerTab managerTab = new ManagerTab(currentUser, clubService, refreshOverview);
            tabPane.getTabs().add(new Tab("Club Manager Console", managerTab.createContent()));
        } else if (currentUser instanceof Referee) {
            RefereeTab refereeTab = new RefereeTab(currentUser, clubService, tournamentService, refreshOverview);
            tabPane.getTabs().add(new Tab("Referee Console", refereeTab.createContent()));
        } else if (currentUser instanceof TeamCoach teamCoach) {
            TeamCoachTab teamCoachTab = new TeamCoachTab(teamCoach, clubService, refreshOverview);
            tabPane.getTabs().add(new Tab("Team Coach Console", teamCoachTab.createContent()));
        } else if (currentUser instanceof SubCoach subCoach) {
            SubCoachTab subCoachTab = new SubCoachTab(subCoach, clubService, refreshOverview);
            tabPane.getTabs().add(new Tab("Sub-Coach Console", subCoachTab.createContent()));
        } else if (currentUser instanceof HealthCoach healthCoach) {
            HealthCoachTab healthCoachTab = new HealthCoachTab(healthCoach, clubService, refreshOverview);
            tabPane.getTabs().add(new Tab("Health Coach (Medical Portal)", healthCoachTab.createContent()));
        }

        // Shared read-only Club & Tournament Overview tab visible to all roles
        tabPane.getTabs().add(new Tab("Club & Tournament Overview (Read-Only)", overviewTab.createContent()));

        return tabPane;
    }
}
