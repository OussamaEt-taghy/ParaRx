package oussama.pararx.controllers;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.scene.control.Hyperlink;
import javafx.util.Duration;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.dtos.user.LoginRequest;
import oussama.pararx.entities.User;
import oussama.pararx.services.AuthService;
import oussama.pararx.utils.UserSession;
import java.io.IOException;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.ResourceBundle;

@Slf4j
public class authController implements Initializable {
    @FXML private Label subtitleLabel;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private TextField passwordTextField;
    @FXML private Button loginButton;
    @FXML private Button togglePasswordButton;
    @FXML private Hyperlink forgotPasswordLink;
    @FXML private Label statusLabel;
    @FXML private ProgressIndicator loadingIndicator;
    @FXML private Label timeLabel;
    @FXML private Label versionLabel;
    @FXML private CheckBox rememberMeCheckBox;
    @FXML private javafx.scene.image.ImageView logoImage;
    @FXML private Label sloganLabel;

    // Animation du slogan
    private Timeline sloganAnimation;

    // === Services et gestion d'état ===
    private final AuthService authService;
    private final UserSession userSession;
    private Timeline clockTimeline;
    private int loginAttempts = 0;
    private static final int MAX_LOGIN_ATTEMPTS = 3;
    private LocalDateTime lockoutEndTime;

    public authController() {
        this.authService = new AuthService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // Créer un binding qui vérifie si les deux champs sont remplis
        BooleanBinding fieldsEmpty = Bindings.createBooleanBinding(
                () -> usernameField.getText().trim().isEmpty() ||
                        passwordField.getText().trim().isEmpty(),
                usernameField.textProperty(),
                passwordField.textProperty()
        );

        // Le bouton est désactivé quand les champs sont vides
        loginButton.disableProperty().bind(fieldsEmpty);
        setupInitialState();
        setupValidation();
        setupKeyboardShortcuts();
        setupAnimations();
        startClock();
        loadRememberedCredentials();
    }

    /**
     * Configuration de l'état initial de l'interface
     */
    private void setupInitialState() {
        // Configuration des labels
        versionLabel.setText("Version 1.0.0");
        // État initial des composants
        loadingIndicator.setVisible(false);
        statusLabel.setText("");
        // Focus sur le champ username au démarrage
        Platform.runLater(() -> usernameField.requestFocus());
    }

    /**
     * Configuration de la validation en temps réel
     */
    private void setupValidation() {
        // Validation username - limite de caractères seulement
        usernameField.textProperty().addListener((obs, oldText, newText) -> {
            if (newText.length() > 50) {
                usernameField.setText(oldText);
            }
        });

        // Validation password - limite de caractères seulement
        passwordField.textProperty().addListener((obs, oldText, newText) -> {
            if (newText.length() > 100) {
                passwordField.setText(oldText);
            }
        });
    }

    /**
     * Configuration des raccourcis clavier
     */
    private void setupKeyboardShortcuts() {
        // Navigation par Tab
        usernameField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                passwordField.requestFocus();
            }
        });

        passwordField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                handleLogin();
            }
        });
    }

    /**
     * Configuration des animations pour une UX moderne
     */
    private void setupAnimations() {
        // Animation du slogan avec effet fade et translate
        if (sloganLabel != null) {
            // Créer l'animation de fade in/out
            FadeTransition fadeOut = new FadeTransition(Duration.seconds(2), sloganLabel);
            fadeOut.setFromValue(1.0);
            fadeOut.setToValue(0.6);

            FadeTransition fadeIn = new FadeTransition(Duration.seconds(2), sloganLabel);
            fadeIn.setFromValue(0.6);
            fadeIn.setToValue(1.0);

            // Créer l'animation de translation verticale
            TranslateTransition translateUp = new TranslateTransition(Duration.seconds(2), sloganLabel);
            translateUp.setFromY(0);
            translateUp.setToY(-8);

            TranslateTransition translateDown = new TranslateTransition(Duration.seconds(2), sloganLabel);
            translateDown.setFromY(-8);
            translateDown.setToY(0);

            // Combiner les animations
            ParallelTransition parallelOut = new ParallelTransition(fadeOut, translateUp);
            ParallelTransition parallelIn = new ParallelTransition(fadeIn, translateDown);

            SequentialTransition sequentialAnimation = new SequentialTransition(
                parallelOut,
                parallelIn
            );

            sequentialAnimation.setCycleCount(Timeline.INDEFINITE);
            sequentialAnimation.play();
        }
    }


    /**
     * Démarrage de l'horloge en temps réel
     */
    private void startClock() {
        clockTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateTime()));
        clockTimeline.setCycleCount(Timeline.INDEFINITE);
        clockTimeline.play();
    }

    private void updateTime() {
        String currentTime = LocalDateTime.now()
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        timeLabel.setText(currentTime);
    }


    /**
     * Gestion principale de l'authentification
     */
    @FXML
    private void handleLogin() {
        if (isAccountLocked()) {
            showLockoutMessage();
            return;
        }
        // Préparation de l'interface pour l'authentification
        setUIState(false);
        showStatus("Authentification en cours...", "status-info");
        // Création de la tâche d'authentification en arrière-plan
        Task<Optional<User>> authTask = createAuthenticationTask();
        // Configuration des callbacks
        authTask.setOnSucceeded(e -> handleAuthenticationSuccess(authTask.getValue()));
        authTask.setOnFailed(e -> handleAuthenticationFailure(authTask.getException()));
        // Exécution en arrière-plan pour ne pas bloquer l'UI
        Thread authThread = new Thread(authTask);
        authThread.setDaemon(true);
        authThread.start();
    }


    /**
     * Création de la tâche d'authentification asynchrone
     */
    private Task<Optional<User>> createAuthenticationTask() {
        return new Task<Optional<User>>() {
            @Override
            protected Optional<User> call() throws Exception {
                // Simulation d'un délai réseau réaliste pour une meilleure UX
                Thread.sleep(500);
                LoginRequest loginRequest = LoginRequest.builder()
                    .username(usernameField.getText().trim())
                    .password(passwordField.getText())
                    .build();
                return authService.authenticate(loginRequest);
            }
        };
    }

    /**
     * Gestion du succès d'authentification
     */
    private void handleAuthenticationSuccess(Optional<User> userOptional) {
        Platform.runLater(() -> {
            if (userOptional.isPresent()) {
                User user = userOptional.get();
                // Connexion de l'utilisateur dans la session
                userSession.login(user);
                // Sauvegarde des préférences si demandé
                if (rememberMeCheckBox.isSelected()) {
                    saveCredentials();
                }
                // Réinitialisation du compteur de tentatives
                resetLoginAttempts();

                // Animation et redirection
                showStatus("Connexion réussie! Redirection...", "status-success");
                // Délai avant redirection pour permettre à l'utilisateur de voir le message
                Timeline redirectDelay = new Timeline(new KeyFrame(Duration.seconds(1.5),
                    e -> redirectToMainApplication()));
                redirectDelay.play();

            } else {
                handleLoginFailure();
            }
        });
    }

    /**
     * Gestion de l'échec d'authentification
     */
    private void handleLoginFailure() {
        loginAttempts++;

        if (loginAttempts >= MAX_LOGIN_ATTEMPTS) {
            lockAccount();
            showStatus("Compte verrouillé pour 15 minutes suite à plusieurs tentatives échouées.", "status-error");
        } else {
            int remainingAttempts = MAX_LOGIN_ATTEMPTS - loginAttempts;
            showStatus(String.format("Identifiants incorrects. %d tentative(s) restante(s).",
                remainingAttempts), "status-warning");
        }
        // Animation de secousse pour indiquer l'erreur
        shakeLoginBox();
        setUIState(true);
        // Effacement du mot de passe pour la sécurité
        passwordField.clear();
        usernameField.requestFocus();
    }
    /**
     * Gestion des erreurs d'authentification
     */
    private void handleAuthenticationFailure(Throwable exception) {
        Platform.runLater(() -> {
            log.error("Erreur lors de l'authentification", exception);
            showStatus("Erreur de connexion. Veuillez réessayer.", "status-error");
            setUIState(true);
        });
    }
    /**
     * Redirection vers l'application principale selon le rôle
     */
    private void redirectToMainApplication() {
        try {
            // Arrêt de l'horloge
            if (clockTimeline != null) {
                clockTimeline.stop();
            }

            // Récupération de l'utilisateur connecté
            Optional<User> currentUserOpt = userSession.getCurrentUser();
            if (!currentUserOpt.isPresent()) {
                log.error("Aucun utilisateur dans la session");
                showStatus("Erreur: Utilisateur non trouvé.", "status-error");
                setUIState(true);
                return;
            }

            User currentUser = currentUserOpt.get();

            // Détermination de la vue selon le rôle
            String fxmlPath;
            String cssPath;
            String windowTitle;

            switch (currentUser.getRole()) {
                case ADMIN:
                    fxmlPath = "/oussama/pararx/fxml/admin-view.fxml";
                    cssPath = "/oussama/pararx/css/admin-styles.css";
                    windowTitle = "ParaRx - Administration";
                    log.info("Redirection vers l'interface Administration pour: {}", currentUser.getUsername());
                    break;

                case SELLER:
                    fxmlPath = "/oussama/pararx/fxml/pos-view.fxml";
                    cssPath = "/oussama/pararx/css/pos-styles.css";
                    windowTitle = "ParaRx - Point de Vente";
                    log.info("Redirection vers l'interface POS pour: {}", currentUser.getUsername());
                    break;

                default:
                    log.error("Rôle non reconnu: {}", currentUser.getRole());
                    showStatus("Erreur: Rôle utilisateur non reconnu.", "status-error");
                    setUIState(true);
                    return;
            }

            // Chargement de la vue appropriée
            System.out.println("=== REDIRECTION: Chargement du fichier FXML: " + fxmlPath);
            log.info("Chargement du fichier FXML: {}", fxmlPath);
            FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
            System.out.println("=== REDIRECTION: FXMLLoader créé, chargement de la vue...");
            log.info("FXMLLoader créé, chargement de la vue...");
            Parent view = loader.load();
            System.out.println("=== REDIRECTION: Vue chargée avec succès");
            log.info("Vue chargée avec succès");

            // Configuration de la nouvelle scène
            Scene scene = new Scene(view);
            System.out.println("=== REDIRECTION: Ajout du fichier CSS: " + cssPath);
            log.info("Ajout du fichier CSS: {}", cssPath);
            scene.getStylesheets().add(getClass().getResource(cssPath).toExternalForm());
            System.out.println("=== REDIRECTION: CSS ajouté avec succès");
            log.info("CSS ajouté avec succès");

            // Transition vers la nouvelle fenêtre
            Stage currentStage = (Stage) loginButton.getScene().getWindow();

            // Désactiver la maximisation temporairement pour forcer le redimensionnement
            currentStage.setMaximized(false);

            currentStage.setTitle(windowTitle + " - " + userSession.getCurrentUserFullName());
            currentStage.setScene(scene);

            // Maximiser après avoir changé la scène de manière asynchrone
            // pour s'assurer que la scène est complètement rendue
            Platform.runLater(() -> {
                currentStage.setMaximized(true);
                System.out.println("=== REDIRECTION: Fenêtre maximisée");
                log.info("=== REDIRECTION: Fenêtre maximisée avec succès");
            });

            System.out.println("=== REDIRECTION: Redirection réussie vers " + windowTitle);
            log.info("Redirection réussie vers {}", windowTitle);

        } catch (IOException e) {
            System.err.println("=== ERREUR IOException: " + e.getMessage());
            e.printStackTrace();
            log.error("Erreur IOException lors du chargement de l'application", e);
            showStatus("Erreur lors du chargement de l'application.", "status-error");
            setUIState(true);
        } catch (Exception e) {
            System.err.println("=== ERREUR Exception: " + e.getMessage());
            e.printStackTrace();
            log.error("Erreur générale lors du chargement de l'application", e);
            showStatus("Erreur inattendue: " + e.getMessage(), "status-error");
            setUIState(true);
        }
    }

    // === Méthodes utilitaires ===
    private void setUIState(boolean enabled) {
        usernameField.setDisable(!enabled);
        passwordField.setDisable(!enabled);
        // Note: loginButton.disable est géré par le binding, on ne le modifie pas ici
        forgotPasswordLink.setDisable(!enabled);
        rememberMeCheckBox.setDisable(!enabled);
        loadingIndicator.setVisible(!enabled);
    }
    private void showStatus(String message, String styleClass) {
        statusLabel.setText(message);
        statusLabel.getStyleClass().clear();
        statusLabel.getStyleClass().add(styleClass);
    }
    private void lockAccount() {
        lockoutEndTime = LocalDateTime.now().plusMinutes(15);
        log.warn("Compte verrouillé jusqu'à: {}", lockoutEndTime);
    }
    private boolean isAccountLocked() {
        return lockoutEndTime != null && LocalDateTime.now().isBefore(lockoutEndTime);
    }

    private void showLockoutMessage() {
        long minutesLeft = java.time.Duration.between(LocalDateTime.now(), lockoutEndTime).toMinutes();
        showStatus(String.format("Compte verrouillé. Réessayez dans %d minute(s).", minutesLeft), "status-error");
    }

    private void resetLoginAttempts() {
        loginAttempts = 0;
        lockoutEndTime = null;
    }

    private void shakeLoginBox() {
        // Animation de secousse pour feedback visuel
        // Implementation simplifiée - peut être améliorée avec des animations plus complexes
        // Disabled because loginBox is not in FXML
    }

    private void handleKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE) {
            Platform.exit();
        }
    }

    private void saveCredentials() {
        // Implémentation de la sauvegarde sécurisée des identifiants
        // À implémenter selon les besoins de sécurité
        log.info("Sauvegarde des préférences utilisateur");
    }

    private void loadRememberedCredentials() {
        // Chargement des identifiants sauvegardés
        // À implémenter selon les besoins
    }

    @FXML
    private void handleForgotPassword() {
        log.info("Ouverture du dialogue de récupération de mot de passe");
        openForgotPasswordDialog();
    }

    /**
     * Ouvre le dialogue de récupération de mot de passe
     */
    private void openForgotPasswordDialog() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/forgot-password-dialog.fxml"));
            javafx.scene.layout.VBox dialogContent = loader.load();

            // Récupérer le contrôleur
            ForgotPasswordDialogController dialogController = loader.getController();

            // Créer le dialogue
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("Récupération de mot de passe");
            dialog.getDialogPane().setContent(dialogContent);

            // Ajouter les types de boutons (masqués car on utilise les boutons personnalisés)
            ButtonType closeButtonType = new ButtonType("Fermer", ButtonBar.ButtonData.CANCEL_CLOSE);
            dialog.getDialogPane().getButtonTypes().add(closeButtonType);

            // Masquer le bouton par défaut
            dialog.getDialogPane().lookupButton(closeButtonType).setVisible(false);

            // Passer le dialogue au contrôleur
            dialogController.setParentDialog(dialog);

            // Appliquer les styles CSS
            dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/oussama/pararx/css/admin-styles.css").toExternalForm());
            dialog.getDialogPane().getStyleClass().add("dialog-pane");

            // Afficher le dialogue
            dialog.showAndWait();

        } catch (IOException e) {
            log.error("Erreur lors de l'ouverture du dialogue de récupération", e);
            showStatus("Erreur lors de l'ouverture du dialogue de récupération.", "status-error");
        }
    }

    /**
     * Toggle entre l'affichage et le masquage du mot de passe
     */
    @FXML
    private void handleTogglePassword() {
        if (passwordField.isVisible()) {
            // Afficher le mot de passe en clair
            passwordTextField.setText(passwordField.getText());
            passwordField.setVisible(false);
            passwordField.setManaged(false);
            passwordTextField.setVisible(true);
            passwordTextField.setManaged(true);
            // Icône "masquer" (cadenas fermé)
        } else {
            // Masquer le mot de passe
            passwordField.setText(passwordTextField.getText());
            passwordTextField.setVisible(false);
            passwordTextField.setManaged(false);
            passwordField.setVisible(true);
            passwordField.setManaged(true);
            togglePasswordButton.setText("👁");
        }
    }
    /**
     * Nettoyage des ressources lors de la fermeture
     */
    public void cleanup() {
        if (clockTimeline != null) {
            clockTimeline.stop();
        }
    }
}