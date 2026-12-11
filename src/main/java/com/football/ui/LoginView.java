package com.football.ui;

import com.football.model.Administrator;
import com.football.model.ClubManager;
import com.football.model.HealthCoach;
import com.football.model.Player;
import com.football.model.PlayerPosition;
import com.football.model.Referee;
import com.football.model.Staff;
import com.football.model.SubCoach;
import com.football.model.TeamCoach;
import com.football.model.User;
import com.football.repository.DataStore;
import com.football.service.AuthService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.Separator;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.function.Consumer;

/**
 * Login & Registration view (FR-01 to FR-03) with 6 one-click Demo Quick Login buttons
 * for fast role switching during live presentation.
 */
public class LoginView {

    private final AuthService authService;
    private final Consumer<User> onLoginSuccess;

    private TextField emailField;
    private PasswordField passwordField;

    public LoginView(AuthService authService, Consumer<User> onLoginSuccess) {
        this.authService = authService;
        this.onLoginSuccess = onLoginSuccess;
    }

    public Parent createView() {
        BorderPane root = new BorderPane();

        // Top banner
        VBox banner = new VBox(4);
        banner.getStyleClass().add("top-bar");
        banner.setAlignment(Pos.CENTER);

        Label title = new Label("Football Club & Tournament Management System");
        title.getStyleClass().add("app-title");
        Label subtitle = new Label("Role-Based Desktop Portal  |  Java 21 + JavaFX");
        subtitle.getStyleClass().add("app-subtitle");
        Label storageBadge = UiHelper.createStorageBadge(DataStore.getInstance().isCloudConnected());
        banner.getChildren().addAll(title, subtitle, storageBadge);
        root.setTop(banner);

        // Center card with Sign In and Register tabs
        TabPane tabPane = new TabPane();
        tabPane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabPane.setMaxWidth(640);

        Tab loginTab = new Tab("Sign In", buildLoginForm());
        Tab registerTab = new Tab("Register & Verify Email", buildRegisterForm());
        tabPane.getTabs().addAll(loginTab, registerTab);

        VBox centerWrapper = new VBox(tabPane);
        centerWrapper.setAlignment(Pos.CENTER);
        centerWrapper.setPadding(new Insets(24));
        root.setCenter(centerWrapper);

        return root;
    }

    private VBox buildLoginForm() {
        VBox card = UiHelper.createCard(14);
        card.setPadding(new Insets(22));

        Label heading = UiHelper.createSectionTitle("Account Login (FR-03)");

        GridPane formGrid = new GridPane();
        formGrid.setHgap(12);
        formGrid.setVgap(10);

        emailField = new TextField();
        emailField.setPromptText("e.g. admin@club.com");
        emailField.setPrefWidth(360);

        passwordField = new PasswordField();
        passwordField.setPromptText("Enter password (default: 123456)");
        passwordField.setPrefWidth(360);

        formGrid.add(new Label("Email:"), 0, 0);
        formGrid.add(emailField, 1, 0);
        formGrid.add(new Label("Password:"), 0, 1);
        formGrid.add(passwordField, 1, 1);

        Button loginBtn = new Button("Sign In");
        loginBtn.getStyleClass().add("primary-button");
        loginBtn.setMaxWidth(Double.MAX_VALUE);
        loginBtn.setDefaultButton(true);
        loginBtn.setOnAction(e -> attemptLogin(emailField.getText(), passwordField.getText()));

        // Demo Quick Login Section (6 buttons for fast role switching)
        Label demoTitle = new Label("Demo Quick Login (One-Click Role Switch)");
        demoTitle.setStyle("-fx-font-weight: bold; -fx-text-fill: #2d3748;");

        GridPane quickGrid = new GridPane();
        quickGrid.setHgap(10);
        quickGrid.setVgap(10);

        addQuickLoginButton(quickGrid, "Administrator\nadmin@club.com", "admin@club.com", "123456", 0, 0);
        addQuickLoginButton(quickGrid, "ClubManager\nmanager@club.com", "manager@club.com", "123456", 1, 0);
        addQuickLoginButton(quickGrid, "Referee\nreferee@club.com", "referee@club.com", "123456", 2, 0);
        addQuickLoginButton(quickGrid, "TeamCoach\ncoach@club.com", "coach@club.com", "123456", 0, 1);
        addQuickLoginButton(quickGrid, "SubCoach\nsubcoach@club.com", "subcoach@club.com", "123456", 1, 1);
        addQuickLoginButton(quickGrid, "HealthCoach\ndoctor@club.com", "doctor@club.com", "123456", 2, 1);

        card.getChildren().addAll(
                heading,
                formGrid,
                loginBtn,
                new Separator(),
                demoTitle,
                quickGrid
        );
        return card;
    }

    private void addQuickLoginButton(GridPane grid, String label, String email, String password, int col, int row) {
        Button btn = new Button(label);
        btn.getStyleClass().add("quick-login-button");
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER);
        GridPane.setHgrow(btn, Priority.ALWAYS);
        btn.setOnAction(e -> {
            emailField.setText(email);
            passwordField.setText(password);
            attemptLogin(email, password);
        });
        grid.add(btn, col, row);
    }

    private VBox buildRegisterForm() {
        VBox card = UiHelper.createCard(12);
        card.setPadding(new Insets(22));

        Label regTitle = UiHelper.createSectionTitle("Step 1: Register New Account (FR-01)");

        GridPane regGrid = new GridPane();
        regGrid.setHgap(10);
        regGrid.setVgap(8);

        TextField nameField = new TextField();
        nameField.setPromptText("Full name");
        TextField regEmailField = new TextField();
        regEmailField.setPromptText("user@club.com");
        PasswordField regPassField = new PasswordField();
        regPassField.setPromptText("Password");

        ComboBox<String> roleCombo = new ComboBox<>();
        roleCombo.getItems().addAll(
                "Administrator", "ClubManager", "Referee",
                "TeamCoach", "SubCoach", "HealthCoach", "Staff", "Player"
        );
        roleCombo.setValue("ClubManager");
        roleCombo.setMaxWidth(Double.MAX_VALUE);

        regGrid.add(new Label("Full Name:"), 0, 0);
        regGrid.add(nameField, 1, 0);
        regGrid.add(new Label("Email:"), 0, 1);
        regGrid.add(regEmailField, 1, 1);
        regGrid.add(new Label("Password:"), 0, 2);
        regGrid.add(regPassField, 1, 2);
        regGrid.add(new Label("Role:"), 0, 3);
        regGrid.add(roleCombo, 1, 3);

        Label tokenDisplayLabel = new Label("Verification token will appear here after registration.");
        tokenDisplayLabel.setStyle("-fx-text-fill: #2b6cb0; -fx-font-weight: bold;");

        // Step 2: Email validation controls
        Label verifyTitle = UiHelper.createSectionTitle("Step 2: Validate Email Token (FR-02)");
        TextField verifyEmailField = new TextField();
        verifyEmailField.setPromptText("Registered email");
        TextField tokenInputField = new TextField();
        tokenInputField.setPromptText("Enter verification token (e.g. VERIFY-XXXXXX)");

        Button registerBtn = new Button("Register & Generate Token");
        registerBtn.getStyleClass().add("secondary-button");
        registerBtn.setOnAction(e -> {
            try {
                User newUser = buildUserForRole(
                        roleCombo.getValue(),
                        nameField.getText().trim(),
                        regEmailField.getText().trim(),
                        regPassField.getText()
                );
                String token = authService.registerUser(newUser);
                tokenDisplayLabel.setText("Generated Email Token: " + token + "  (copy below to activate)");
                verifyEmailField.setText(newUser.getEmail());
                tokenInputField.setText(token);
                UiHelper.showInfo("Registration Successful",
                        "Account created! Please complete Step 2 using token: " + token);
            } catch (Exception ex) {
                UiHelper.showError("Registration Error", ex.getMessage());
            }
        });

        Button verifyBtn = new Button("Validate Email");
        verifyBtn.getStyleClass().add("primary-button");
        verifyBtn.setOnAction(e -> {
            boolean ok = authService.validateEmail(verifyEmailField.getText().trim(), tokenInputField.getText().trim());
            if (ok) {
                emailField.setText(verifyEmailField.getText().trim());
                UiHelper.showInfo("Email Validated",
                        "Your email is now verified! Switch to the 'Sign In' tab to log in.");
            } else {
                UiHelper.showError("Validation Failed", "Invalid email or verification token.");
            }
        });

        HBox verifyRow = new HBox(10, verifyEmailField, tokenInputField, verifyBtn);
        HBox.setHgrow(verifyEmailField, Priority.ALWAYS);
        HBox.setHgrow(tokenInputField, Priority.ALWAYS);

        card.getChildren().addAll(
                regTitle,
                regGrid,
                registerBtn,
                tokenDisplayLabel,
                new Separator(),
                verifyTitle,
                verifyRow
        );
        return card;
    }

    private void attemptLogin(String email, String password) {
        try {
            User user = authService.login(email, password);
            onLoginSuccess.accept(user);
        } catch (Exception ex) {
            UiHelper.showError("Login Failed", ex.getMessage());
        }
    }

    private User buildUserForRole(String role, String name, String email, String password) {
        return switch (role) {
            case "Administrator" -> new Administrator(null, name, email, password);
            case "ClubManager" -> new ClubManager(null, name, email, password);
            case "Referee" -> new Referee(null, name, email, password, null, "National Level 1");
            case "TeamCoach" -> new TeamCoach(null, name, email, password, 35, "Unknown", "Healthy",
                    null, "Head Coach", "Balanced");
            case "SubCoach" -> new SubCoach(null, name, email, password, 32, "Unknown", "Healthy",
                    null, "Assistant Coach", "General Tactics");
            case "HealthCoach" -> new HealthCoach(null, name, email, password, 38, "Unknown", "Healthy",
                    null, "Medical Coach", "MED-NEW", "Sports Medicine");
            case "Staff" -> new Staff(null, name, email, password, 30, "Unknown", "Healthy",
                    null, "Operations Staff", 15, "Registered via portal");
            case "Player" -> new Player(null, name, email, password, 22, "Unknown", "Healthy",
                    null, LocalDate.of(2004, 1, 1), PlayerPosition.MIDFIELDER,
                    178.0, 72.0, 75.0, "Paris, France", "Newly registered player");
            default -> throw new IllegalArgumentException("Unknown role: " + role);
        };
    }
}
