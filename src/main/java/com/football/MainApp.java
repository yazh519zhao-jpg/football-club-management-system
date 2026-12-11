package com.football;

import com.football.model.User;
import com.football.repository.DataStore;
import com.football.service.AuthService;
import com.football.service.ClubService;
import com.football.service.TournamentService;
import com.football.ui.DashboardView;
import com.football.ui.LoginView;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.net.URL;

/**
 * JavaFX main entry point for the Football Club & Tournament Management System.
 */
public class MainApp extends Application {

    private Stage primaryStage;
    private AuthService authService;
    private ClubService clubService;
    private TournamentService tournamentService;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;

        // Initialize shared Singleton DataStore and business services
        DataStore dataStore = DataStore.getInstance();
        this.authService = new AuthService(dataStore);
        this.clubService = new ClubService(dataStore);
        this.tournamentService = new TournamentService(dataStore);

        primaryStage.setTitle("Football Club & Tournament Management System");
        primaryStage.setMinWidth(1050);
        primaryStage.setMinHeight(700);

        showLoginView();
        primaryStage.show();
    }

    private void showLoginView() {
        LoginView loginView = new LoginView(authService, this::showDashboardView);
        setSceneContent(loginView.createView(), 1160, 740);
    }

    private void showDashboardView(User loggedInUser) {
        DashboardView dashboardView = new DashboardView(
                loggedInUser,
                authService,
                clubService,
                tournamentService,
                this::showDashboardView,
                this::showLoginView
        );
        setSceneContent(dashboardView.createView(), 1240, 760);
    }

    private void setSceneContent(Parent root, double width, double height) {
        Scene scene = new Scene(root, width, height);
        URL css = getClass().getResource("/style.css");
        if (css != null) {
            scene.getStylesheets().add(css.toExternalForm());
        }
        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
