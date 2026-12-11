package com.football.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.Optional;

/**
 * Simple UI utility methods for alerts, styled section titles, cards, and role badges.
 */
public final class UiHelper {

    private UiHelper() {
    }

    public static void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static boolean showConfirm(String title, String header, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(header);
        alert.setContentText(message);
        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    public static Label createSectionTitle(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-title");
        return label;
    }

    public static VBox createCard(double spacing) {
        VBox box = new VBox(spacing);
        box.getStyleClass().add("card-pane");
        return box;
    }

    public static Label createRoleBadge(String roleName) {
        Label badge = new Label(roleName);
        badge.getStyleClass().add("role-badge");
        String bgColor = switch (roleName) {
            case "Administrator" -> "#6b46c1";
            case "ClubManager" -> "#2b6cb0";
            case "Referee" -> "#d69e2e";
            case "TeamCoach" -> "#2f855a";
            case "SubCoach" -> "#0987a0";
            case "HealthCoach" -> "#c53030";
            default -> "#4a5568";
        };
        badge.setStyle("-fx-background-color: " + bgColor + ";");
        return badge;
    }

    public static Label createStorageBadge(boolean cloudConnected) {
        Label badge = new Label();
        badge.getStyleClass().add("role-badge");
        updateStorageBadge(badge, cloudConnected);
        return badge;
    }

    public static void updateStorageBadge(Label badge, boolean cloudConnected) {
        if (cloudConnected) {
            badge.setText("Cloud SQL Connected");
            badge.setStyle("-fx-background-color: #2f855a;");
        } else {
            badge.setText("Offline Demo Mode");
            badge.setStyle("-fx-background-color: #dd6b20;");
        }
    }
}
