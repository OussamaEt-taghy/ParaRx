package oussama.pararx.controllers;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.utils.UserSession;

import java.io.IOException;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.ResourceBundle;

/**
 * Contrôleur principal de l'application ParaRx
 * Gère le tableau de bord et la navigation entre les modules
 */
@Slf4j
public class MainController implements Initializable {

    // === Composants de l'interface ===
    @FXML private Label welcomeLabel;
    @FXML private Label statusLabel;
    @FXML private Label timeLabel;
    @FXML private StackPane contentArea;

    // Boutons de navigation
    @FXML private Button dashboardButton;
    @FXML private Button patientsButton;
    @FXML private Button medicamentsButton;
    @FXML private Button prescriptionsButton;
    @FXML private Button usersButton;

    // === Services ===
    private final UserSession userSession;
    private Timeline clockTimeline;

    public MainController() {
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupUserInterface();
        startClock();
        updateUserInfo();
        showDashboard(); // Vue par défaut
    }

    /**
     * Configuration initiale de l'interface
     */
    private void setupUserInterface() {
        statusLabel.setText("Système initialisé avec succès");
        log.info("Interface principale chargée pour l'utilisateur: {}",
                userSession.getCurrentUsername());

        // Configuration des permissions selon le rôle
        if (!userSession.isAdmin()) {
            usersButton.setVisible(false);
            log.debug("Module utilisateurs masqué pour les non-administrateurs");
        }
    }

    /**
     * Mise à jour des informations utilisateur
     */
    private void updateUserInfo() {
        String fullName = userSession.getCurrentUserFullName();
        String role = userSession.getCurrentUserRole() != null ?
                     userSession.getCurrentUserRole().toString() : "Non défini";

        welcomeLabel.setText(String.format("Bienvenue, %s (%s)", fullName, role));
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
            .format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        timeLabel.setText(currentTime);

        // Vérification périodique de l'expiration de session
        userSession.checkAndExpireSession();
        if (!userSession.isLoggedIn()) {
            handleSessionExpired();
        }
    }

    /**
     * Gestion de l'expiration de session
     */
    private void handleSessionExpired() {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Session expirée");
            alert.setHeaderText("Votre session a expiré");
            alert.setContentText("Vous allez être redirigé vers la page de connexion.");
            alert.showAndWait();

            redirectToLogin();
        });
    }

    // === Navigation entre modules ===

    @FXML
    private void showDashboard() {
        setActiveButton(dashboardButton);
        statusLabel.setText("Tableau de bord");
        log.debug("Navigation vers le tableau de bord");
        // Le tableau de bord est déjà affiché par défaut dans le FXML
    }

    @FXML
    private void showPatients() {
        setActiveButton(patientsButton);
        statusLabel.setText("Module Patients");
        log.debug("Navigation vers le module Patients");
        // TODO: Charger la vue des patients
        showModuleInDevelopment("Patients");
    }

    @FXML
    private void showMedicaments() {
        setActiveButton(medicamentsButton);
        statusLabel.setText("Module Médicaments");
        log.debug("Navigation vers le module Médicaments");
        // TODO: Charger la vue des médicaments
        showModuleInDevelopment("Médicaments");
    }

    @FXML
    private void showPrescriptions() {
        setActiveButton(prescriptionsButton);
        statusLabel.setText("Module Prescriptions");
        log.debug("Navigation vers le module Prescriptions");
        // TODO: Charger la vue des prescriptions
        showModuleInDevelopment("Prescriptions");
    }

    @FXML
    private void showUsers() {
        if (!userSession.isAdmin()) {
            showAccessDenied();
            return;
        }

        setActiveButton(usersButton);
        statusLabel.setText("Module Utilisateurs");
        log.debug("Navigation vers le module Utilisateurs");
        // TODO: Charger la vue des utilisateurs
        showModuleInDevelopment("Utilisateurs");
    }

    /**
     * Gestion de la déconnexion
     */
    @FXML
    private void handleLogout() {
        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("Confirmation");
        confirmAlert.setHeaderText("Déconnexion");
        confirmAlert.setContentText("Êtes-vous sûr de vouloir vous déconnecter ?");

        Optional<ButtonType> result = confirmAlert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            log.info("Déconnexion de l'utilisateur: {}", userSession.getCurrentUsername());

            // Nettoyage de la session
            userSession.logout();

            // Redirection vers la page de connexion
            redirectToLogin();
        }
    }

    /**
     * Redirection vers la page de connexion
     */
    private void redirectToLogin() {
        try {
            // Arrêt de l'horloge
            if (clockTimeline != null) {
                clockTimeline.stop();
            }

            // Chargement de la vue de connexion
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/login-view.fxml"));
            Parent loginView = loader.load();

            // Configuration de la nouvelle scène
            Scene loginScene = new Scene(loginView, 1000, 700);
            loginScene.getStylesheets().add(getClass().getResource("/oussama/pararx/css/login-styles.css").toExternalForm());

            // Transition vers la nouvelle fenêtre
            Stage currentStage = (Stage) welcomeLabel.getScene().getWindow();
            currentStage.setScene(loginScene);
            currentStage.setTitle("ParaRx - Connexion");
            currentStage.setResizable(false);
            currentStage.centerOnScreen();

        } catch (IOException e) {
            log.error("Erreur lors du retour à la page de connexion", e);
            // En cas d'erreur, fermer l'application
            Platform.exit();
        }
    }

    // === Méthodes utilitaires ===

    /**
     * Définit le bouton actif dans la navigation
     */
    private void setActiveButton(Button activeButton) {
        // Retirer la classe active de tous les boutons
        dashboardButton.getStyleClass().remove("nav-button-active");
        patientsButton.getStyleClass().remove("nav-button-active");
        medicamentsButton.getStyleClass().remove("nav-button-active");
        prescriptionsButton.getStyleClass().remove("nav-button-active");
        usersButton.getStyleClass().remove("nav-button-active");

        // Ajouter la classe active au bouton sélectionné
        activeButton.getStyleClass().add("nav-button-active");
    }

    /**
     * Affichage temporaire pour les modules en développement
     */
    private void showModuleInDevelopment(String moduleName) {
        Alert info = new Alert(Alert.AlertType.INFORMATION);
        info.setTitle("Module en développement");
        info.setHeaderText("Module " + moduleName);
        info.setContentText("Ce module est en cours de développement et sera disponible prochainement.");
        info.showAndWait();
    }

    /**
     * Affichage d'un message d'accès refusé
     */
    private void showAccessDenied() {
        Alert warning = new Alert(Alert.AlertType.WARNING);
        warning.setTitle("Accès refusé");
        warning.setHeaderText("Permissions insuffisantes");
        warning.setContentText("Vous n'avez pas les permissions nécessaires pour accéder à ce module.");
        warning.showAndWait();
    }

    /**
     * Nettoyage des ressources lors de la fermeture
     */
    public void cleanup() {
        if (clockTimeline != null) {
            clockTimeline.stop();
        }
        log.info("Ressources du contrôleur principal nettoyées");
    }
}