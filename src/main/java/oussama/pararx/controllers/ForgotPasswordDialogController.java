package oussama.pararx.controllers;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.services.PasswordRecoveryService;
import oussama.pararx.services.UserService;
import oussama.pararx.utils.DialogUtils;

import java.net.URL;
import java.util.Optional;
import java.util.ResourceBundle;

@Slf4j
public class ForgotPasswordDialogController implements Initializable {

    // ===== FXML Components =====
    @FXML private TextField usernameField;
    @FXML private VBox recoveryCodeBox;
    @FXML private TextField recoveryCodeField;
    @FXML private Button copyCodeButton;
    @FXML private HBox errorContainer;
    @FXML private Label errorLabel;
    @FXML private HBox actionButtons;
    @FXML private Button cancelButton;
    @FXML private Button generateButton;
    @FXML private Button closeButton;

    // ===== Services =====
    private final PasswordRecoveryService recoveryService;
    private final UserService userService;
    private Dialog<ButtonType> parentDialog;

    public ForgotPasswordDialogController() {
        this.recoveryService = new PasswordRecoveryService();
        this.userService = new UserService();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== Initialisation du dialogue de récupération de mot de passe ===");
        setupValidation();
    }

    /**
     * Configure la validation en temps réel
     */
    private void setupValidation() {
        // Valider en temps réel
        usernameField.textProperty().addListener((obs, old, newVal) -> {
            // Activer/désactiver le bouton selon le champ
            generateButton.setDisable(newVal == null || newVal.trim().isEmpty());

            // Cacher les erreurs quand l'utilisateur tape
            if (errorContainer.isVisible()) {
                errorContainer.setVisible(false);
                errorContainer.setManaged(false);
            }
        });

        // Focus initial
        Platform.runLater(() -> usernameField.requestFocus());
    }

    /**
     * Gère la génération du code de récupération
     */
    @FXML
    private void handleGenerate() {
        String username = usernameField.getText().trim();

        if (username.isEmpty()) {
            showError("Veuillez entrer votre nom d'utilisateur.");
            return;
        }

        try {
            // Vérifier si l'utilisateur existe
            if (!userService.existsByUsername(username)) {
                showError("Aucun utilisateur trouvé avec ce nom d'utilisateur.");
                return;
            }

            // Générer un code de récupération
            String recoveryCode = recoveryService.generateRecoveryCode(username);

            log.info("Code de récupération généré pour l'utilisateur: {}", username);

            // Afficher le code
            displayRecoveryCode(recoveryCode);

        } catch (Exception e) {
            log.error("Erreur lors de la génération du code de récupération", e);
            showError("Une erreur est survenue lors de la génération du code.");
        }
    }

    /**
     * Affiche le code de récupération généré
     */
    private void displayRecoveryCode(String code) {
        Platform.runLater(() -> {
            // Remplir le champ avec le code
            recoveryCodeField.setText(code);

            // Afficher la boîte de code de récupération
            recoveryCodeBox.setVisible(true);
            recoveryCodeBox.setManaged(true);

            // Désactiver le champ username
            usernameField.setDisable(true);

            // Cacher les boutons initiaux et afficher le bouton Fermer
            generateButton.setVisible(false);
            generateButton.setManaged(false);
            cancelButton.setVisible(false);
            cancelButton.setManaged(false);

            closeButton.setVisible(true);
            closeButton.setManaged(true);

            // Sélectionner automatiquement le code pour faciliter la copie
            recoveryCodeField.selectAll();
        });
    }

    /**
     * Copie le code de récupération dans le presse-papier
     */
    @FXML
    private void handleCopyCode() {
        String code = recoveryCodeField.getText();

        if (code != null && !code.isEmpty()) {
            Clipboard clipboard = Clipboard.getSystemClipboard();
            ClipboardContent content = new ClipboardContent();
            content.putString(code);
            clipboard.setContent(content);

            // Feedback visuel
            DialogUtils.showInfo("Code copié",
                "Le code de récupération a été copié dans le presse-papier !");

            log.info("Code de récupération copié dans le presse-papier");
        }
    }

    /**
     * Affiche un message d'erreur
     */
    private void showError(String message) {
        Platform.runLater(() -> {
            errorLabel.setText(message);
            errorContainer.setVisible(true);
            errorContainer.setManaged(true);
        });
    }

    /**
     * Gère l'annulation
     */
    @FXML
    private void handleCancel() {
        log.info("Annulation de la récupération de mot de passe");
        if (parentDialog != null) {
            parentDialog.setResult(ButtonType.CANCEL);
            parentDialog.close();
        }
    }

    /**
     * Gère la fermeture après génération du code
     */
    @FXML
    private void handleClose() {
        log.info("Fermeture du dialogue après génération du code");
        if (parentDialog != null) {
            parentDialog.setResult(ButtonType.OK);
            parentDialog.close();
        }
    }

    /**
     * Définit le dialogue parent (pour pouvoir le fermer)
     */
    public void setParentDialog(Dialog<ButtonType> dialog) {
        this.parentDialog = dialog;
    }
}
