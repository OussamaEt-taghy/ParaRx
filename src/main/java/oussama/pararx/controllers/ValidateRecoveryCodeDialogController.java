package oussama.pararx.controllers;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.services.PasswordRecoveryService;
import oussama.pararx.services.UserService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.SecurityUtil;
import oussama.pararx.utils.UserSession;

import java.net.URL;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.UUID;

@Slf4j
public class ValidateRecoveryCodeDialogController implements Initializable {

    // ===== FXML Components =====
    @FXML private TextField recoveryCodeField;
    @FXML private VBox usernameBox;
    @FXML private Label usernameLabel;
    @FXML private VBox newPasswordBox;
    @FXML private PasswordField newPasswordField;
    @FXML private TextField newPasswordVisibleField;
    @FXML private Button togglePasswordBtn;
    @FXML private FontIcon passwordIcon;
    @FXML private VBox confirmPasswordBox;
    @FXML private PasswordField confirmPasswordField;
    @FXML private TextField confirmPasswordVisibleField;
    @FXML private Button toggleConfirmPasswordBtn;
    @FXML private FontIcon confirmPasswordIcon;
    @FXML private HBox errorContainer;
    @FXML private Label errorLabel;
    @FXML private Button cancelButton;
    @FXML private Button validateButton;
    @FXML private Button resetButton;

    // ===== Services & State =====
    private final PasswordRecoveryService recoveryService;
    private final UserService userService;
    private final UserSession userSession;
    private Dialog<ButtonType> parentDialog;
    private String validatedUsername = null;

    public ValidateRecoveryCodeDialogController() {
        this.recoveryService = new PasswordRecoveryService();
        this.userService = new UserService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== Initialisation du dialogue de validation de code de récupération ===");
        setupPasswordFieldBindings();
        setupValidation();
    }

    /**
     * Configure la synchronisation entre les champs de mot de passe visibles et cachés
     */
    private void setupPasswordFieldBindings() {
        // Synchronisation New Password
        newPasswordField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newPasswordVisibleField.isVisible()) {
                newPasswordVisibleField.setText(newVal);
            }
        });
        newPasswordVisibleField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newPasswordVisibleField.isVisible()) {
                newPasswordField.setText(newVal);
            }
        });

        // Synchronisation Confirm Password
        confirmPasswordField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (confirmPasswordVisibleField.isVisible()) {
                confirmPasswordVisibleField.setText(newVal);
            }
        });
        confirmPasswordVisibleField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (confirmPasswordVisibleField.isVisible()) {
                confirmPasswordField.setText(newVal);
            }
        });
    }

    /**
     * Configure la validation en temps réel
     */
    private void setupValidation() {
        // Valider le code en temps réel
        recoveryCodeField.textProperty().addListener((obs, old, newVal) -> {
            validateButton.setDisable(newVal == null || newVal.trim().length() != 6);
            hideError();
        });

        // Valider les mots de passe en temps réel
        newPasswordField.textProperty().addListener((obs, old, newVal) -> validatePasswordFields());
        newPasswordVisibleField.textProperty().addListener((obs, old, newVal) -> validatePasswordFields());
        confirmPasswordField.textProperty().addListener((obs, old, newVal) -> validatePasswordFields());
        confirmPasswordVisibleField.textProperty().addListener((obs, old, newVal) -> validatePasswordFields());

        // Focus initial
        Platform.runLater(() -> recoveryCodeField.requestFocus());
    }

    /**
     * Valide les champs de mot de passe
     */
    private void validatePasswordFields() {
        if (newPasswordBox.isVisible()) {
            String newPassword = newPasswordField.isVisible()
                ? newPasswordField.getText()
                : newPasswordVisibleField.getText();
            String confirmPassword = confirmPasswordField.isVisible()
                ? confirmPasswordField.getText()
                : confirmPasswordVisibleField.getText();

            boolean isValid = true;
            if (newPassword == null || newPassword.trim().isEmpty() || newPassword.length() < 8) {
                isValid = false;
            }
            if (confirmPassword == null || !newPassword.equals(confirmPassword)) {
                isValid = false;
            }

            resetButton.setDisable(!isValid);
        }
    }

    /**
     * Gère la validation du code de récupération
     */
    @FXML
    private void handleValidate() {
        String code = recoveryCodeField.getText().trim().toUpperCase();

        if (code.length() != 6) {
            showError("Le code de récupération doit contenir 6 caractères.");
            return;
        }

        try {
            // Valider le code
            Optional<String> usernameOpt = recoveryService.validateRecoveryCode(code);

            if (usernameOpt.isEmpty()) {
                showError("Code de récupération invalide, expiré ou déjà utilisé.");
                return;
            }

            String username = usernameOpt.get();
            log.info("Code validé avec succès pour l'utilisateur: {}", username);

            // Afficher les champs de mot de passe
            displayPasswordFields(username);

        } catch (Exception e) {
            log.error("Erreur lors de la validation du code", e);
            showError("Une erreur est survenue lors de la validation du code.");
        }
    }

    /**
     * Affiche les champs de mot de passe après validation du code
     */
    private void displayPasswordFields(String username) {
        Platform.runLater(() -> {
            validatedUsername = username;
            usernameLabel.setText(username);

            // Afficher les éléments
            usernameBox.setVisible(true);
            usernameBox.setManaged(true);
            newPasswordBox.setVisible(true);
            newPasswordBox.setManaged(true);
            confirmPasswordBox.setVisible(true);
            confirmPasswordBox.setManaged(true);

            // Désactiver le champ de code
            recoveryCodeField.setDisable(true);

            // Changer les boutons
            validateButton.setVisible(false);
            validateButton.setManaged(false);
            resetButton.setVisible(true);
            resetButton.setManaged(true);
            resetButton.setDisable(true); // Désactivé jusqu'à ce que les champs soient valides

            // Focus sur le nouveau mot de passe
            newPasswordField.requestFocus();
        });
    }

    /**
     * Gère la réinitialisation du mot de passe
     */
    @FXML
    private void handleReset() {
        String newPassword = newPasswordField.isVisible()
            ? newPasswordField.getText()
            : newPasswordVisibleField.getText();
        String confirmPassword = confirmPasswordField.isVisible()
            ? confirmPasswordField.getText()
            : confirmPasswordVisibleField.getText();

        // Validation finale
        if (newPassword.length() < 8) {
            showError("Le mot de passe doit contenir au moins 8 caractères.");
            return;
        }

        if (!SecurityUtil.isPasswordStrong(newPassword)) {
            showError("Le mot de passe ne respecte pas les critères de sécurité.");
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            showError("Les mots de passe ne correspondent pas.");
            return;
        }

        try {
            // Récupérer l'ID de l'utilisateur
            Optional<oussama.pararx.entities.User> userOpt = userService.getUserByname(validatedUsername);

            if (userOpt.isEmpty()) {
                showError("Utilisateur introuvable.");
                return;
            }

            UUID userId = userOpt.get().getId();

            // Réinitialiser le mot de passe
            String currentAdmin = userSession.getCurrentUserFullName();
            userService.resetUserPassword(userId, newPassword, currentAdmin);

            // Marquer le code comme utilisé
            String code = recoveryCodeField.getText().trim().toUpperCase();
            recoveryService.markCodeAsUsed(code);

            log.info("Mot de passe réinitialisé avec succès pour: {}", validatedUsername);

            Platform.runLater(() -> {
                DialogUtils.showSuccess("Réinitialisation réussie",
                    "Le mot de passe de '" + validatedUsername + "' a été réinitialisé avec succès !");

                if (parentDialog != null) {
                    parentDialog.setResult(ButtonType.OK);
                    parentDialog.close();
                }
            });

        } catch (Exception e) {
            log.error("Erreur lors de la réinitialisation du mot de passe", e);
            showError("Une erreur est survenue lors de la réinitialisation : " + e.getMessage());
        }
    }

    /**
     * Toggle visibility for new password
     */
    @FXML
    private void togglePasswordVisibility() {
        boolean isVisible = newPasswordField.isVisible();

        if (isVisible) {
            newPasswordVisibleField.setText(newPasswordField.getText());
            newPasswordVisibleField.setVisible(true);
            newPasswordVisibleField.setManaged(true);
            newPasswordField.setVisible(false);
            newPasswordField.setManaged(false);
            passwordIcon.setIconLiteral("mdi2e-eye-off-outline");
        } else {
            newPasswordField.setText(newPasswordVisibleField.getText());
            newPasswordField.setVisible(true);
            newPasswordField.setManaged(true);
            newPasswordVisibleField.setVisible(false);
            newPasswordVisibleField.setManaged(false);
            passwordIcon.setIconLiteral("mdi2e-eye-outline");
        }
    }

    /**
     * Toggle visibility for confirm password
     */
    @FXML
    private void toggleConfirmPasswordVisibility() {
        boolean isVisible = confirmPasswordField.isVisible();

        if (isVisible) {
            confirmPasswordVisibleField.setText(confirmPasswordField.getText());
            confirmPasswordVisibleField.setVisible(true);
            confirmPasswordVisibleField.setManaged(true);
            confirmPasswordField.setVisible(false);
            confirmPasswordField.setManaged(false);
            confirmPasswordIcon.setIconLiteral("mdi2e-eye-off-outline");
        } else {
            confirmPasswordField.setText(confirmPasswordVisibleField.getText());
            confirmPasswordField.setVisible(true);
            confirmPasswordField.setManaged(true);
            confirmPasswordVisibleField.setVisible(false);
            confirmPasswordVisibleField.setManaged(false);
            confirmPasswordIcon.setIconLiteral("mdi2e-eye-outline");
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
     * Cache le message d'erreur
     */
    private void hideError() {
        if (errorContainer.isVisible()) {
            errorContainer.setVisible(false);
            errorContainer.setManaged(false);
        }
    }

    /**
     * Gère l'annulation
     */
    @FXML
    private void handleCancel() {
        log.info("Annulation de la validation du code de récupération");
        if (parentDialog != null) {
            parentDialog.setResult(ButtonType.CANCEL);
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
