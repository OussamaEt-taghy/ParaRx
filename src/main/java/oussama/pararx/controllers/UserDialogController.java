package oussama.pararx.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;

/**
 * Contrôleur pour le dialogue utilisateur (ajout/modification)
 */
@Slf4j
@Getter
@Setter
public class UserDialogController {

    // Form Fields
    @FXML private TextField usernameField;
    @FXML private ComboBox roleComboBox;
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField phoneField;
    @FXML private CheckBox activeCheckBox;

    // Password fields
    @FXML private VBox passwordBox;
    @FXML private VBox confirmPasswordBox;
    @FXML private PasswordField passwordField;
    @FXML private TextField passwordVisibleField;
    @FXML private Button togglePasswordButton;
    @FXML private FontIcon togglePasswordIcon;
    @FXML private PasswordField confirmPasswordField;
    @FXML private TextField confirmPasswordVisibleField;
    @FXML private Button toggleConfirmPasswordButton;
    @FXML private FontIcon toggleConfirmPasswordIcon;
    @FXML private HBox editModeInfo;

    // Error container
    @FXML private HBox errorContainer;
    @FXML private Label errorLabel;

    // Buttons
    @FXML private Button cancelButton;
    @FXML private Button saveButton;

    // Dialog title
    @FXML private Label dialogTitle;
    @FXML private Label dialogSubtitle;
    @FXML private FontIcon dialogIcon;

    // État de visibilité des mots de passe
    private boolean passwordVisible = false;
    private boolean confirmPasswordVisible = false;

    @FXML
    public void initialize() {
        log.info("UserDialogController initialized");
        setupPasswordToggle();
        setupConfirmPasswordToggle();
    }

    /**
     * Configure le toggle de visibilité pour le champ mot de passe
     */
    private void setupPasswordToggle() {
        if (togglePasswordButton != null && passwordField != null && passwordVisibleField != null) {
            // Synchroniser les champs
            passwordField.textProperty().addListener((obs, oldVal, newVal) -> {
                if (!passwordVisible) {
                    passwordVisibleField.setText(newVal);
                }
            });

            passwordVisibleField.textProperty().addListener((obs, oldVal, newVal) -> {
                if (passwordVisible) {
                    passwordField.setText(newVal);
                }
            });

            // Action du bouton toggle
            togglePasswordButton.setOnAction(e -> togglePasswordVisibility());
        }
    }

    /**
     * Configure le toggle de visibilité pour le champ confirmation mot de passe
     */
    private void setupConfirmPasswordToggle() {
        if (toggleConfirmPasswordButton != null && confirmPasswordField != null && confirmPasswordVisibleField != null) {
            // Synchroniser les champs
            confirmPasswordField.textProperty().addListener((obs, oldVal, newVal) -> {
                if (!confirmPasswordVisible) {
                    confirmPasswordVisibleField.setText(newVal);
                }
            });

            confirmPasswordVisibleField.textProperty().addListener((obs, oldVal, newVal) -> {
                if (confirmPasswordVisible) {
                    confirmPasswordField.setText(newVal);
                }
            });

            // Action du bouton toggle
            toggleConfirmPasswordButton.setOnAction(e -> toggleConfirmPasswordVisibility());
        }
    }

    /**
     * Basculer la visibilité du mot de passe
     */
    private void togglePasswordVisibility() {
        passwordVisible = !passwordVisible;

        if (passwordVisible) {
            // Afficher le mot de passe
            passwordVisibleField.setText(passwordField.getText());
            passwordField.setVisible(false);
            passwordField.setManaged(false);
            passwordVisibleField.setVisible(true);
            passwordVisibleField.setManaged(true);
            togglePasswordIcon.setIconLiteral("mdi2e-eye");
            passwordVisibleField.requestFocus();
            passwordVisibleField.positionCaret(passwordVisibleField.getText().length());
        } else {
            // Masquer le mot de passe
            passwordField.setText(passwordVisibleField.getText());
            passwordVisibleField.setVisible(false);
            passwordVisibleField.setManaged(false);
            passwordField.setVisible(true);
            passwordField.setManaged(true);
            togglePasswordIcon.setIconLiteral("mdi2e-eye-off");
            passwordField.requestFocus();
            passwordField.positionCaret(passwordField.getText().length());
        }
    }

    /**
     * Basculer la visibilité de la confirmation du mot de passe
     */
    private void toggleConfirmPasswordVisibility() {
        confirmPasswordVisible = !confirmPasswordVisible;

        if (confirmPasswordVisible) {
            // Afficher le mot de passe
            confirmPasswordVisibleField.setText(confirmPasswordField.getText());
            confirmPasswordField.setVisible(false);
            confirmPasswordField.setManaged(false);
            confirmPasswordVisibleField.setVisible(true);
            confirmPasswordVisibleField.setManaged(true);
            toggleConfirmPasswordIcon.setIconLiteral("mdi2e-eye");
            confirmPasswordVisibleField.requestFocus();
            confirmPasswordVisibleField.positionCaret(confirmPasswordVisibleField.getText().length());
        } else {
            // Masquer le mot de passe
            confirmPasswordField.setText(confirmPasswordVisibleField.getText());
            confirmPasswordVisibleField.setVisible(false);
            confirmPasswordVisibleField.setManaged(false);
            confirmPasswordField.setVisible(true);
            confirmPasswordField.setManaged(true);
            toggleConfirmPasswordIcon.setIconLiteral("mdi2e-eye-off");
            confirmPasswordField.requestFocus();
            confirmPasswordField.positionCaret(confirmPasswordField.getText().length());
        }
    }
}
