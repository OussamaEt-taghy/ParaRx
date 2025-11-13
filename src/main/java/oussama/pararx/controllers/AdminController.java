package oussama.pararx.controllers;

import javafx.animation.*;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.services.DashboardService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.io.IOException;
import java.net.URL;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.ScheduledExecutorService;

@Slf4j
public class AdminController implements Initializable {

    // ===== SIDEBAR =====
    @FXML private VBox sidebar;
    @FXML private Button toggleBtn;
    @FXML private Label toggleIcon;
    @FXML private VBox logoTextContainer;

    // ===== MENU ITEMS =====
    @FXML private HBox dashboardBtn, productsBtn, categoriesBtn, suppliersBtn, stocksBtn, batchesBtn, movementsBtn, inventoriesBtn, salesBtn, usersBtn;

    // ===== MENU TEXTS =====
    @FXML private Label dashboardText, productsText, categoriesText, suppliersText, stocksText, batchesText, movementsText, inventoriesText, salesText, usersText;

    // ===== LOGOUT ICON =====
    @FXML private FontIcon logoutBtn;

    // ===== BADGE =====
    @FXML private Label inventoryBadge;

    // ===== USER PROFILE =====
    @FXML private VBox userInfo;
    @FXML private Label userNameLabel, userRoleLabel;

    // ===== HEADER =====
    @FXML private Label pageTitle, breadcrumb, headerDateLabel, headerTimeLabel;

    // ===== CONTENT =====
    @FXML private StackPane contentArea;
    @FXML private VBox dashboardContent;

    @FXML private Button logoutButton;

    // ===== DASHBOARD STATS =====
    @FXML private Label revenueValue;
    @FXML private Label ordersValue;
    @FXML private Label productsValue;
    @FXML private Label alertsValue;

    // ===== DASHBOARD CHART =====
    @FXML private BarChart<String, Number> weeklySalesChart;

    // ===== STATE =====
    private final UserSession userSession;
    private HBox currentActiveMenu;
    private Timeline clockTimeline;

    // Time updater
    private ScheduledExecutorService timeUpdater;

    public AdminController() {
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== Initialisation du Dashboard Admin ===");

        loadUserInfo();
        setActiveMenu(dashboardBtn);
        startClock();
        showDashboard();
    }

    // 🕒 Gestion de la date et heure
    private void startClock() {
        updateDateTime();
        clockTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> updateDateTime()));
        clockTimeline.setCycleCount(Timeline.INDEFINITE);
        clockTimeline.play();
    }

    private void updateDateTime() {
        LocalDateTime now = LocalDateTime.now();
        headerDateLabel.setText(now.format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.FRENCH)));
        headerTimeLabel.setText(now.format(DateTimeFormatter.ofPattern("HH:mm")));
    }

    // 👤 Chargement infos utilisateur
    private void loadUserInfo() {
        userSession.getCurrentUser().ifPresent(user -> {
            userNameLabel.setText(user.getFirstName() + " " + user.getLastName());
            userRoleLabel.setText(user.getRole().toString().equals("ADMIN") ? "Administrateur" : "Vendeur");
        });
    }

    // 📊 Changement du menu actif
    private void setActiveMenu(HBox menuItem) {
        if (currentActiveMenu != null)
            currentActiveMenu.getStyleClass().remove("active");

        menuItem.getStyleClass().add("active");
        currentActiveMenu = menuItem;

        FadeTransition fade = new FadeTransition(Duration.millis(200), contentArea);
        fade.setFromValue(0.7);
        fade.setToValue(1.0);
        fade.play();
    }

    // 🔁 Toggle sidebar (VERSION SIMPLE - sans animation)
    @FXML
    private void toggleSidebar() {
        // TODO: Animation à implémenter dans une prochaine version
        log.info("Toggle sidebar cliqué (fonctionnalité désactivée temporairement)");
    }

    private void showModule(String title, String breadcrumbText, HBox menuItem) {
        setActiveMenu(menuItem);
        pageTitle.setText(title);
        breadcrumb.setText(breadcrumbText);
        dashboardContent.setVisible(false);
        dashboardContent.setManaged(false);

        // Vider le contenu actuel
        contentArea.getChildren().clear();

        log.info("Module '{}' sélectionné - contenu vidé", title);
    }

    private void showModuleWithView(String title, String breadcrumbText, HBox menuItem, String fxmlFile) {
        setActiveMenu(menuItem);
        pageTitle.setText(title);
        breadcrumb.setText(breadcrumbText);
        dashboardContent.setVisible(false);
        dashboardContent.setManaged(false);

        // Effacer immédiatement le contenu actuel pour éviter les perturbations visuelles
        contentArea.getChildren().clear();

        // Charger le FXML de la page
        try {
            log.info("Tentative de chargement du module: {}", fxmlFile);

            // Vérifier que la ressource existe
            URL resourceUrl = getClass().getResource("/oussama/pararx/fxml/" + fxmlFile);
            if (resourceUrl == null) {
                log.error("Resource not found: /oussama/pararx/fxml/{}", fxmlFile);
                throw new IOException("FXML file not found: " + fxmlFile);
            }

            FXMLLoader loader = new FXMLLoader(resourceUrl);
            Node moduleView = loader.load();

            // Ajouter la nouvelle vue avec un léger délai pour stabiliser le rendu
            javafx.application.Platform.runLater(() -> {
                contentArea.getChildren().add(moduleView);
                moduleView.setVisible(true);
                log.info("Module chargé avec succès: {} - Children count: {}", fxmlFile, contentArea.getChildren().size());
            });

        } catch (IOException e) {
            log.error("Erreur lors du chargement du module: {}", fxmlFile, e);
            e.printStackTrace();
        } catch (Exception e) {
            log.error("Erreur inattendue lors du chargement du module: {}", fxmlFile, e);
            e.printStackTrace();
        }
    }

    @FXML private void showDashboard()   {
        showModule("Dashboard", "Accueil / Dashboard", dashboardBtn);
        contentArea.getChildren().clear();
        contentArea.getChildren().add(dashboardContent);
        dashboardContent.setVisible(true);
        dashboardContent.setManaged(true);

        // Charger les données du dashboard
        loadDashboardData();
    }

    /**
     * Charge les données du dashboard de manière dynamique depuis la base de données
     */
    private void loadDashboardData() {
        try {
            log.info("Chargement des données du dashboard...");
            DashboardService dashboardService = new DashboardService();
            NumberFormat currencyFormat = NumberFormat.getNumberInstance(Locale.FRENCH);

            // Revenue total du jour (chiffre d'affaires du jour)
            double revenue = dashboardService.getTotalRevenueToday();
            revenueValue.setText(String.format("%s DH", currencyFormat.format(revenue)));

            // Ventes aujourd'hui
            long sales = dashboardService.getSalesToday();
            ordersValue.setText(String.valueOf(sales));

            // Produits actifs
            long products = dashboardService.getTotalActiveProducts();
            productsValue.setText(currencyFormat.format(products));

            // Alertes stock bas
            long alerts = dashboardService.getLowStockAlerts();
            alertsValue.setText(String.valueOf(alerts));

            // Charger le graphique des ventes de la semaine
            loadWeeklySalesChart(dashboardService);

            log.info("Données du dashboard chargées avec succès - Revenue: {}, Ventes: {}, Produits: {}, Alertes: {}",
                    revenue, sales, products, alerts);

        } catch (Exception e) {
            log.error("Erreur lors du chargement des données du dashboard", e);
            // En cas d'erreur, garder les valeurs par défaut
            revenueValue.setText("0 DH");
            ordersValue.setText("0");
            productsValue.setText("0");
            alertsValue.setText("0");
        }
    }

    /**
     * Charge le graphique des ventes de la semaine
     */
    private void loadWeeklySalesChart(DashboardService dashboardService) {
        try {
            // Récupérer les données de ventes hebdomadaires
            Map<String, Double> weeklySales = dashboardService.getWeeklySalesData();

            // Créer une série de données pour le graphique
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            series.setName("Chiffre d'Affaires");

            // Ajouter les données au graphique
            for (Map.Entry<String, Double> entry : weeklySales.entrySet()) {
                series.getData().add(new XYChart.Data<>(entry.getKey(), entry.getValue()));
            }

            // Nettoyer les données existantes et ajouter la nouvelle série
            weeklySalesChart.getData().clear();
            weeklySalesChart.getData().add(series);

            log.info("Graphique des ventes hebdomadaires chargé avec succès");

        } catch (Exception e) {
            log.error("Erreur lors du chargement du graphique des ventes", e);
        }
    }

    @FXML private void showProducts()    { showModuleWithView("Produits", "Accueil / Produits", productsBtn, "products-view.fxml"); }
    @FXML private void showCategories()  { showModuleWithView("Catégories", "Accueil / Catégories", categoriesBtn, "segments-view.fxml"); }
    @FXML private void showSuppliers()   { showModuleWithView("Fournisseurs", "Accueil / Fournisseurs", suppliersBtn, "suppliers-view.fxml"); }
    @FXML private void showStocks()      { showModuleWithView("Stocks", "Accueil / Stocks", stocksBtn, "stocks-view.fxml"); }
    @FXML private void showBatches()     { showModuleWithView("Lots", "Accueil / Lots", batchesBtn, "batches-view.fxml"); }
    @FXML private void showMovements()   { showModuleWithView("Mouvements", "Accueil / Mouvements", movementsBtn, "movements-history-view.fxml"); }
    @FXML private void showInventories() { showModuleWithView("Inventaires", "Accueil / Inventaires", inventoriesBtn, "inventories-view.fxml"); }
    @FXML private void showSales()       { showModuleWithView("Ventes", "Accueil / Ventes", salesBtn, "sales-history-view.fxml"); }
    @FXML private void showUsers()       { showModuleWithView("Utilisateurs", "Accueil / Utilisateurs", usersBtn, "users-view.fxml"); }


    @FXML
    private void handleLogout() {
        // Utiliser DialogUtils pour une confirmation stylisée
        boolean confirmed = DialogUtils.showConfirmation(
                "Déconnexion",
                "Êtes-vous sûr de vouloir vous déconnecter ?\n\nToutes les données non sauvegardées seront perdues."
        );

        if (confirmed) {
            try {
                // Arrêter le timer de mise à jour
                shutdown();

                // Déconnecter l'utilisateur
                userSession.logout();

                // Charger la vue d'authentification
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/auth-view.fxml"));
                Parent authView = loader.load();
                Scene authScene = new Scene(authView);
                authScene.getStylesheets().add(getClass().getResource("/oussama/pararx/css/auth.css").toExternalForm());

                // Obtenir la fenêtre actuelle et changer la scène
                Stage currentStage = (Stage) logoutButton.getScene().getWindow();
                currentStage.setScene(authScene);
                currentStage.setTitle("ParaRx - Connexion");
                currentStage.centerOnScreen();

                log.info("Déconnexion réussie depuis l'interface POS");

            } catch (Exception e) {
                log.error("Erreur lors de la déconnexion", e);
                DialogUtils.showError("Erreur", "Une erreur s'est produite lors de la déconnexion: " + e.getMessage());
            }
        }
    }

    public void cleanup() {
        if (clockTimeline != null) clockTimeline.stop();
    }

    public void shutdown() {
        if (timeUpdater != null && !timeUpdater.isShutdown()) {
            timeUpdater.shutdown();
        }
    }
}
