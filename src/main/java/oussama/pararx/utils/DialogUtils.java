package oussama.pararx.utils;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.Optional;

/**
 * Classe utilitaire pour créer des dialogues modernes et stylisés
 */
public class DialogUtils {

    /**
     * Affiche un message de succès
     */
    public static void showSuccess(String title, String message) {
        Alert alert = createStyledAlert(Alert.AlertType.INFORMATION, title, message);

        // Personnaliser l'icône
        VBox content = (VBox) alert.getDialogPane().getContent();
        HBox header = (HBox) content.getChildren().get(0);
        FontIcon icon = (FontIcon) ((VBox) header.getChildren().get(0)).getChildren().get(0);
        icon.setIconLiteral("mdi2c-check-circle");
        icon.setIconColor(javafx.scene.paint.Paint.valueOf("#00A896"));

        alert.showAndWait();
    }

    /**
     * Affiche un message d'erreur
     */
    public static void showError(String title, String message) {
        Alert alert = createStyledAlert(Alert.AlertType.ERROR, title, message);

        // Personnaliser l'icône
        VBox content = (VBox) alert.getDialogPane().getContent();
        HBox header = (HBox) content.getChildren().get(0);
        FontIcon icon = (FontIcon) ((VBox) header.getChildren().get(0)).getChildren().get(0);
        icon.setIconLiteral("mdi2a-alert-circle");
        icon.setIconColor(javafx.scene.paint.Paint.valueOf("#D62828"));

        alert.showAndWait();
    }

    /**
     * Affiche un message d'avertissement
     */
    public static void showWarning(String title, String message) {
        Alert alert = createStyledAlert(Alert.AlertType.WARNING, title, message);

        // Personnaliser l'icône
        VBox content = (VBox) alert.getDialogPane().getContent();
        HBox header = (HBox) content.getChildren().get(0);
        FontIcon icon = (FontIcon) ((VBox) header.getChildren().get(0)).getChildren().get(0);
        icon.setIconLiteral("mdi2a-alert");
        icon.setIconColor(javafx.scene.paint.Paint.valueOf("#F77F00"));

        alert.showAndWait();
    }

    /**
     * Affiche un message d'information
     */
    public static void showInfo(String title, String message) {
        Alert alert = createStyledAlert(Alert.AlertType.INFORMATION, title, message);

        // Personnaliser l'icône
        VBox content = (VBox) alert.getDialogPane().getContent();
        HBox header = (HBox) content.getChildren().get(0);
        FontIcon icon = (FontIcon) ((VBox) header.getChildren().get(0)).getChildren().get(0);
        icon.setIconLiteral("mdi2i-information-outline");
        icon.setIconColor(javafx.scene.paint.Paint.valueOf("#0077B6"));

        alert.showAndWait();
    }

    /**
     * Affiche une confirmation et retourne true si l'utilisateur clique sur OK
     */
    public static boolean showConfirmation(String title, String message) {
        Alert alert = createStyledConfirmation(title, message);
        Optional<ButtonType> result = alert.showAndWait();
        // Comparer avec ButtonData.OK_DONE au lieu de ButtonType.OK spécifique
        return result.isPresent() && result.get().getButtonData() == ButtonBar.ButtonData.OK_DONE;
    }

    /**
     * Affiche une confirmation de suppression
     */
    public static boolean showDeleteConfirmation(String itemName) {
        Alert alert = createStyledConfirmation(
            "Confirmer la suppression",
            "Êtes-vous sûr de vouloir supprimer '" + itemName + "' ?"
        );

        // Personnaliser l'icône pour la suppression
        VBox content = (VBox) alert.getDialogPane().getContent();
        HBox header = (HBox) content.getChildren().get(0);
        FontIcon icon = (FontIcon) ((VBox) header.getChildren().get(0)).getChildren().get(0);
        icon.setIconLiteral("mdi2d-delete-alert");
        icon.setIconColor(javafx.scene.paint.Paint.valueOf("#D62828"));

        // Changer les boutons
        alert.getButtonTypes().clear();
        ButtonType deleteButton = new ButtonType("Supprimer", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelButton = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().addAll(deleteButton, cancelButton);

        // Styliser le bouton supprimer en rouge
        Button deleteBtn = (Button) alert.getDialogPane().lookupButton(deleteButton);
        deleteBtn.setStyle("-fx-background-color: #D62828; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");

        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == deleteButton;
    }

    /**
     * Crée une alerte stylisée
     */
    private static Alert createStyledAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);

        // Créer le contenu personnalisé
        VBox content = new VBox(20);
        content.setPadding(new Insets(20));
        content.setAlignment(Pos.TOP_LEFT);

        // Header avec icône
        HBox header = new HBox(15);
        header.setAlignment(Pos.CENTER_LEFT);

        // Icône container
        VBox iconContainer = new VBox();
        iconContainer.setAlignment(Pos.CENTER);
        iconContainer.setStyle("-fx-background-color: rgba(0, 168, 150, 0.12); -fx-background-radius: 50%; -fx-min-width: 56; -fx-min-height: 56; -fx-max-width: 56; -fx-max-height: 56;");

        FontIcon icon = new FontIcon("mdi2i-information");
        icon.setIconSize(28);
        icon.setIconColor(javafx.scene.paint.Paint.valueOf("#00A896"));
        iconContainer.getChildren().add(icon);

        // Titre et message
        VBox textContainer = new VBox(5);
        textContainer.setAlignment(Pos.CENTER_LEFT);

        Label titleLabel = new Label(title);
        titleLabel.setFont(Font.font("System", FontWeight.BOLD, 18));
        titleLabel.setStyle("-fx-text-fill: #1a202c;");

        Label messageLabel = new Label(message);
        messageLabel.setFont(Font.font("System", 13));
        messageLabel.setStyle("-fx-text-fill: #64748B;");
        messageLabel.setWrapText(true);
        messageLabel.setMaxWidth(350);

        textContainer.getChildren().addAll(titleLabel, messageLabel);
        header.getChildren().addAll(iconContainer, textContainer);

        content.getChildren().add(header);
        alert.getDialogPane().setContent(content);

        // Appliquer le CSS
        try {
            alert.getDialogPane().getStylesheets().add(
                DialogUtils.class.getResource("/oussama/pararx/css/admin-styles.css").toExternalForm()
            );
        } catch (Exception e) {
            // Essayer le CSS POS si admin-styles n'est pas trouvé
            try {
                alert.getDialogPane().getStylesheets().add(
                    DialogUtils.class.getResource("/oussama/pararx/css/pos-styles.css").toExternalForm()
                );
            } catch (Exception e2) {
                // CSS non trouvé, continuer sans
            }
        }

        // Styliser les boutons
        alert.getDialogPane().getButtonTypes().forEach(buttonType -> {
            Button button = (Button) alert.getDialogPane().lookupButton(buttonType);
            if (buttonType.getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                button.setStyle("-fx-background-color: #00A896; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 10 20; -fx-cursor: hand;");
            } else {
                button.setStyle("-fx-background-color: #F1F5F9; -fx-text-fill: #475569; -fx-font-weight: 600; -fx-padding: 10 20; -fx-cursor: hand;");
            }
        });

        return alert;
    }

    /**
     * Crée une alerte de confirmation stylisée
     */
    private static Alert createStyledConfirmation(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);

        // Créer le contenu personnalisé
        VBox content = new VBox(20);
        content.setPadding(new Insets(20));
        content.setAlignment(Pos.TOP_LEFT);

        // Header avec icône
        HBox header = new HBox(15);
        header.setAlignment(Pos.CENTER_LEFT);

        // Icône container
        VBox iconContainer = new VBox();
        iconContainer.setAlignment(Pos.CENTER);
        iconContainer.setStyle("-fx-background-color: rgba(247, 127, 0, 0.12); -fx-background-radius: 50%; -fx-min-width: 56; -fx-min-height: 56; -fx-max-width: 56; -fx-max-height: 56;");

        FontIcon icon = new FontIcon("mdi2h-help-circle");
        icon.setIconSize(28);
        icon.setIconColor(javafx.scene.paint.Paint.valueOf("#F77F00"));
        iconContainer.getChildren().add(icon);

        // Titre et message
        VBox textContainer = new VBox(5);
        textContainer.setAlignment(Pos.CENTER_LEFT);

        Label titleLabel = new Label(title);
        titleLabel.setFont(Font.font("System", FontWeight.BOLD, 18));
        titleLabel.setStyle("-fx-text-fill: #1a202c;");

        Label messageLabel = new Label(message);
        messageLabel.setFont(Font.font("System", 13));
        messageLabel.setStyle("-fx-text-fill: #64748B;");
        messageLabel.setWrapText(true);
        messageLabel.setMaxWidth(350);

        textContainer.getChildren().addAll(titleLabel, messageLabel);
        header.getChildren().addAll(iconContainer, textContainer);

        content.getChildren().add(header);
        alert.getDialogPane().setContent(content);

        // Appliquer le CSS
        try {
            alert.getDialogPane().getStylesheets().add(
                DialogUtils.class.getResource("/oussama/pararx/css/admin-styles.css").toExternalForm()
            );
        } catch (Exception e) {
            // Essayer le CSS POS si admin-styles n'est pas trouvé
            try {
                alert.getDialogPane().getStylesheets().add(
                    DialogUtils.class.getResource("/oussama/pararx/css/pos-styles.css").toExternalForm()
                );
            } catch (Exception e2) {
                // CSS non trouvé, continuer sans
            }
        }

        // Styliser les boutons
        alert.getButtonTypes().clear();
        ButtonType okButton = new ButtonType("Confirmer", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelButton = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
        alert.getButtonTypes().addAll(okButton, cancelButton);

        Button okBtn = (Button) alert.getDialogPane().lookupButton(okButton);
        okBtn.setStyle("-fx-background-color: #00A896; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 10 20; -fx-cursor: hand;");

        Button cancelBtn = (Button) alert.getDialogPane().lookupButton(cancelButton);
        cancelBtn.setStyle("-fx-background-color: #F1F5F9; -fx-text-fill: #475569; -fx-font-weight: 600; -fx-padding: 10 20; -fx-cursor: hand;");

        return alert;
    }
}
