package oussama.pararx.controllers;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.util.Duration;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Sale;
import oussama.pararx.entities.SaleItem;
import oussama.pararx.enums.PaymentMethod;
import oussama.pararx.services.SaleService;
import oussama.pararx.utils.DialogUtils;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URL;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import javafx.stage.FileChooser;

/**
 * Contrôleur pour l'historique des ventes
 */
@Slf4j
public class SalesHistoryController implements Initializable {

    // Filtres
    @FXML private TextField searchField;
    @FXML private ComboBox<String> dateRangeComboBox;
    @FXML private HBox customDateBox;
    @FXML private DatePicker startDatePicker;
    @FXML private DatePicker endDatePicker;
    @FXML private Button applyDateFilterButton;
    @FXML private Button exportButton;
    @FXML private ProgressIndicator loadingIndicator;

    // Statistiques
    @FXML private Label totalRevenueLabel;
    @FXML private Label totalTransactionsLabel;
    @FXML private Label averageSaleLabel;

    // Table des ventes
    @FXML private TableView<Sale> salesTable;
    @FXML private TableColumn<Sale, String> saleNumberColumn;
    @FXML private TableColumn<Sale, LocalDateTime> saleDateColumn;
    @FXML private TableColumn<Sale, String> sellerColumn;
    @FXML private TableColumn<Sale, Integer> itemsCountColumn;
    @FXML private TableColumn<Sale, String> productsColumn;
    @FXML private TableColumn<Sale, BigDecimal> subtotalColumn;
    @FXML private TableColumn<Sale, BigDecimal> taxColumn;
    @FXML private TableColumn<Sale, BigDecimal> totalColumn;
    @FXML private TableColumn<Sale, Void> actionsColumn;

    // Pagination
    @FXML private HBox paginationBox;
    @FXML private Button prevButton;
    @FXML private HBox pageButtonsContainer;
    @FXML private Button nextButton;

    // Footer labels
    @FXML private Label totalLabel;
    @FXML private Label filteredLabel;
    @FXML private Label selectedPeriodLabel;
    @FXML private Label statusLabel;

    // Services
    private final SaleService saleService;

    // Data
    private final ObservableList<Sale> sales = FXCollections.observableArrayList();
    private ObservableList<Sale> allSales = FXCollections.observableArrayList();

    // Pagination
    private int rowsPerPage = 10;
    private static final int MAX_PAGE_BUTTONS = 5;
    private int currentPage = 0;
    private int totalPages = 0;

    // Formatage
    private static final NumberFormat CURRENCY_FORMATTER;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    static {
        CURRENCY_FORMATTER = NumberFormat.getCurrencyInstance(new Locale("fr", "MA"));
        if (CURRENCY_FORMATTER instanceof java.text.DecimalFormat) {
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setPositiveSuffix(" DH");
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setNegativeSuffix(" DH");
        }
    }

    public SalesHistoryController() {
        this.saleService = new SaleService();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== INITIALISATION SALES HISTORY CONTROLLER ===");

        setupFilters();
        setupSalesTable();
        setupSaleItemsTable();
        setupEventHandlers();
        setupTableHeight();

        // Initialiser la table avec une liste vide pour éviter les problèmes d'affichage
        salesTable.setItems(sales);

        // Cacher l'indicateur de chargement au départ
        if (loadingIndicator != null) {
            loadingIndicator.setVisible(false);
        }

        // Attendre que la scène soit complètement rendue avant de charger les données
        // Utiliser un délai pour permettre à l'interface de se stabiliser
        Platform.runLater(() -> {
            // Attendre un cycle de rendu supplémentaire
            pauseAndLoad();
            // Calculer le nombre de lignes après le rendu
            Platform.runLater(() -> {
                calculateRowsPerPage();
            });
        });

        log.info("Sales History Controller initialisé avec succès");
    }

    /**
     * Pause brièvement pour permettre le rendu complet, puis charge les données
     */
    private void pauseAndLoad() {
        // Utiliser PauseTransition pour un délai non-bloquant
        PauseTransition pause = new PauseTransition(Duration.millis(300));
        pause.setOnFinished(event -> loadSalesAsync());
        pause.play();
    }

    private void setupFilters() {
        // Initialiser les dates
        endDatePicker.setValue(LocalDate.now());
        startDatePicker.setValue(LocalDate.now().minusMonths(1));

        // Initialiser le filtre de période
        dateRangeComboBox.setValue("Ce mois");

        // Ajouter un listener pour le champ de recherche
        searchField.textProperty().addListener((observable, oldValue, newValue) -> handleSearch());
    }

    private void setupSalesTable() {
        System.out.println(">>> setupSalesTable() - Configuration des colonnes");

        // Configuration des colonnes
        saleNumberColumn.setCellValueFactory(new PropertyValueFactory<>("saleNumber"));

        saleDateColumn.setCellValueFactory(new PropertyValueFactory<>("saleDate"));
        saleDateColumn.setCellFactory(column -> new TableCell<Sale, LocalDateTime>() {
            @Override
            protected void updateItem(LocalDateTime item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.format(DATE_FORMATTER));
                }
            }
        });

        sellerColumn.setCellValueFactory(cellData -> {
            Sale sale = cellData.getValue();
            if (sale != null && sale.getSeller() != null) {
                String sellerName = sale.getSeller().getFirstName() + " " + sale.getSeller().getLastName();
                return new javafx.beans.property.SimpleStringProperty(sellerName);
            }
            return new javafx.beans.property.SimpleStringProperty("N/A");
        });

        itemsCountColumn.setCellValueFactory(cellData -> {
            Sale sale = cellData.getValue();
            if (sale != null && sale.getSaleItems() != null) {
                return new javafx.beans.property.SimpleIntegerProperty(sale.getSaleItems().size()).asObject();
            }
            return new javafx.beans.property.SimpleIntegerProperty(0).asObject();
        });

        productsColumn.setCellValueFactory(cellData -> {
            Sale sale = cellData.getValue();
            if (sale != null && sale.getSaleItems() != null && !sale.getSaleItems().isEmpty()) {
                StringBuilder products = new StringBuilder();
                for (SaleItem item : sale.getSaleItems()) {
                    if (item.getProduct() != null) {
                        if (products.length() > 0) {
                            products.append(", ");
                        }
                        products.append(item.getProduct().getName())
                                .append(" (x")
                                .append(item.getQuantity())
                                .append(")");
                    }
                }
                return new javafx.beans.property.SimpleStringProperty(products.toString());
            }
            return new javafx.beans.property.SimpleStringProperty("Aucun produit");
        });
        productsColumn.setCellFactory(column -> new TableCell<Sale, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setTooltip(null);
                } else {
                    setText(item);
                    // Ajouter un tooltip pour voir le texte complet si trop long
                    Tooltip tooltip = new Tooltip(item);
                    tooltip.setWrapText(true);
                    tooltip.setMaxWidth(400);
                    setTooltip(tooltip);
                }
            }
        });

        subtotalColumn.setCellValueFactory(new PropertyValueFactory<>("subtotalAmount"));
        subtotalColumn.setCellFactory(column -> new TableCell<Sale, BigDecimal>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(CURRENCY_FORMATTER.format(item));
                }
            }
        });

        taxColumn.setCellValueFactory(new PropertyValueFactory<>("taxAmount"));
        taxColumn.setCellFactory(column -> new TableCell<Sale, BigDecimal>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(CURRENCY_FORMATTER.format(item));
                }
            }
        });

        totalColumn.setCellValueFactory(new PropertyValueFactory<>("totalAmount"));
        totalColumn.setCellFactory(column -> new TableCell<Sale, BigDecimal>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(CURRENCY_FORMATTER.format(item));
                }
            }
        });

        // Configuration de la colonne Actions
        actionsColumn.setCellFactory(column -> new TableCell<Sale, Void>() {
            private final Button viewButton = new Button();
            private final HBox actionBox = new HBox(8);

            {
                // Configuration du bouton Consulter
                viewButton.getStyleClass().add("action-button");
                org.kordamp.ikonli.javafx.FontIcon viewIcon = new org.kordamp.ikonli.javafx.FontIcon("mdi2e-eye");
                viewIcon.setIconSize(18);
                viewIcon.setIconColor(javafx.scene.paint.Color.web("#0077B6"));
                viewButton.setGraphic(viewIcon);
                viewButton.setTooltip(new Tooltip("Consulter les détails"));

                viewButton.setOnAction(event -> {
                    Sale sale = getTableView().getItems().get(getIndex());
                    handleViewSale(sale);
                });

                actionBox.setAlignment(javafx.geometry.Pos.CENTER);
                actionBox.getChildren().add(viewButton);
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    setGraphic(actionBox);
                }
            }
        });

        // Ne PAS lier ici - sera fait dans loadSales()
    }

    private void handleViewSale(Sale sale) {
        if (sale == null) {
            log.warn("Tentative d'affichage d'une vente null");
            return;
        }

        // Afficher un dialog avec les détails de la vente
        StringBuilder details = new StringBuilder();
        details.append("N° Vente: ").append(sale.getSaleNumber()).append("\n");
        details.append("Date: ").append(sale.getSaleDate().format(DATE_FORMATTER)).append("\n");

        // Vérification du vendeur
        if (sale.getSeller() != null) {
            details.append("Vendeur: ").append(sale.getSeller().getFirstName())
                   .append(" ").append(sale.getSeller().getLastName()).append("\n");
        }

        details.append("Méthode de paiement: ").append(sale.getPaymentMethod()).append("\n\n");
        details.append("Articles:\n");

        // Vérification des items
        List<SaleItem> items = sale.getSaleItems();
        if (items != null && !items.isEmpty()) {
            for (SaleItem item : items) {
                details.append("  - ").append(item.getQuantity()).append("x ")
                       .append(" @ ").append(CURRENCY_FORMATTER.format(item.getUnitPrice()))
                       .append(" = ").append(CURRENCY_FORMATTER.format(item.getTotalPrice()))
                       .append("\n");
            }
        } else {
            details.append("  Aucun article\n");
        }

        details.append("\nSous-total: ").append(CURRENCY_FORMATTER.format(sale.getSubtotalAmount())).append("\n");
        details.append("TVA: ").append(CURRENCY_FORMATTER.format(sale.getTaxAmount())).append("\n");
        details.append("Total: ").append(CURRENCY_FORMATTER.format(sale.getTotalAmount()));

        DialogUtils.showInfo("Détails de la vente", details.toString());
    }

    private void setupSaleItemsTable() {
        // Pas de table d'articles dans cette vue
    }

    private void setupEventHandlers() {
        // Pas de gestionnaires d'événements supplémentaires
    }

    @FXML
    private void handleSearch() {
        loadSalesAsync();
    }

    @FXML
    private void handleDateRangeChange() {
        String selectedRange = dateRangeComboBox.getValue();
        log.info("Date range changed to: {}", selectedRange);

        if (selectedRange == null) {
            return;
        }

        LocalDate today = LocalDate.now();
        LocalDate startDate;
        LocalDate endDate = today;

        switch (selectedRange) {
            case "Aujourd'hui":
                startDate = today;
                break;

            case "Cette semaine":
                // Début de la semaine (lundi)
                startDate = today.with(java.time.DayOfWeek.MONDAY);
                break;

            case "Ce mois":
                // Premier jour du mois
                startDate = today.withDayOfMonth(1);
                break;

            case "Cette année":
                // Premier jour de l'année
                startDate = today.withDayOfYear(1);
                break;

            case "Personnalisée":
                // Afficher les DatePickers pour une sélection personnalisée
                customDateBox.setVisible(true);
                customDateBox.setManaged(true);
                return;

            default:
                log.warn("Range de date non reconnue: {}", selectedRange);
                return;
        }

        // Cacher les DatePickers personnalisés si visibles
        customDateBox.setVisible(false);
        customDateBox.setManaged(false);

        // Mettre à jour les DatePickers avec les nouvelles dates
        startDatePicker.setValue(startDate);
        endDatePicker.setValue(endDate);

        // Recharger les ventes avec les nouvelles dates
        loadSalesAsync();
    }

    @FXML
    private void handleApplyDateFilter() {
        log.info("Apply custom date filter");

        // Vérifier que les deux dates sont sélectionnées
        if (startDatePicker.getValue() == null || endDatePicker.getValue() == null) {
            DialogUtils.showWarning("Dates manquantes",
                "Veuillez sélectionner une date de début et une date de fin.");
            return;
        }

        // Vérifier que la date de début est avant la date de fin
        if (startDatePicker.getValue().isAfter(endDatePicker.getValue())) {
            DialogUtils.showWarning("Dates invalides",
                "La date de début doit être antérieure à la date de fin.");
            return;
        }

        // Recharger les ventes avec les dates personnalisées
        loadSalesAsync();
    }

    @FXML
    private void handleExport() {
        log.info("Export clicked");

        // Vérifier qu'il y a des données à exporter
        if (allSales == null || allSales.isEmpty()) {
            DialogUtils.showWarning("Aucune donnée",
                "Aucune vente à exporter. Veuillez ajuster vos filtres.");
            return;
        }

        // Créer un FileChooser pour sélectionner l'emplacement du fichier
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Exporter les ventes");
        fileChooser.setInitialFileName("ventes_" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + ".csv");

        // Ajouter les filtres d'extension
        FileChooser.ExtensionFilter csvFilter = new FileChooser.ExtensionFilter("Fichiers CSV (*.csv)", "*.csv");
        FileChooser.ExtensionFilter allFilter = new FileChooser.ExtensionFilter("Tous les fichiers (*.*)", "*.*");
        fileChooser.getExtensionFilters().addAll(csvFilter, allFilter);
        fileChooser.setSelectedExtensionFilter(csvFilter);

        // Définir le répertoire initial (Documents de l'utilisateur)
        String userHome = System.getProperty("user.home");
        File initialDirectory = new File(userHome, "Documents");
        if (initialDirectory.exists()) {
            fileChooser.setInitialDirectory(initialDirectory);
        }

        // Afficher le dialogue de sauvegarde
        File file = fileChooser.showSaveDialog(exportButton.getScene().getWindow());

        if (file != null) {
            exportToCSV(file);
        }
    }

    /**
     * Exporte les ventes dans un fichier CSV
     */
    private void exportToCSV(File file) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            log.info("Début de l'export vers: {}", file.getAbsolutePath());

            // Écrire l'en-tête du CSV avec BOM UTF-8 pour Excel
            writer.write("\ufeff"); // BOM UTF-8
            writer.write("N° Vente;Date;Vendeur;Nombre d'Articles;Produits;Sous-total (DH);TVA (DH);Total (DH);Méthode de paiement");
            writer.newLine();

            // Écrire les données
            for (Sale sale : allSales) {
                StringBuilder line = new StringBuilder();

                // N° Vente
                line.append(escapeCsvValue(sale.getSaleNumber())).append(";");

                // Date
                line.append(sale.getSaleDate().format(DATE_FORMATTER)).append(";");

                // Vendeur
                String sellerName = "N/A";
                if (sale.getSeller() != null) {
                    sellerName = sale.getSeller().getFirstName() + " " + sale.getSeller().getLastName();
                }
                line.append(escapeCsvValue(sellerName)).append(";");

                // Nombre d'articles
                int itemCount = sale.getSaleItems() != null ? sale.getSaleItems().size() : 0;
                line.append(itemCount).append(";");

                // Produits
                StringBuilder products = new StringBuilder();
                if (sale.getSaleItems() != null && !sale.getSaleItems().isEmpty()) {
                    for (SaleItem item : sale.getSaleItems()) {
                        if (item.getProduct() != null) {
                            if (products.length() > 0) {
                                products.append(", ");
                            }
                            products.append(item.getProduct().getName())
                                    .append(" (x")
                                    .append(item.getQuantity())
                                    .append(")");
                        }
                    }
                }
                line.append(escapeCsvValue(products.toString())).append(";");

                // Sous-total (format décimal avec point)
                line.append(formatDecimal(sale.getSubtotalAmount())).append(";");

                // TVA
                line.append(formatDecimal(sale.getTaxAmount())).append(";");

                // Total
                line.append(formatDecimal(sale.getTotalAmount())).append(";");

                // Méthode de paiement
                line.append(sale.getPaymentMethod() != null ? sale.getPaymentMethod().toString() : "N/A");

                writer.write(line.toString());
                writer.newLine();
            }

            writer.flush();
            log.info("Export terminé avec succès: {} ventes exportées", allSales.size());

            // Afficher un message de succès
            DialogUtils.showSuccess("Export réussi",
                String.format("%d vente(s) exportée(s) avec succès vers:\n%s",
                    allSales.size(), file.getAbsolutePath()));

        } catch (IOException e) {
            log.error("Erreur lors de l'export CSV", e);
            DialogUtils.showError("Erreur d'export",
                "Impossible d'exporter les ventes: " + e.getMessage());
        }
    }

    /**
     * Échappe les valeurs pour le format CSV (gère les guillemets et points-virgules)
     */
    private String escapeCsvValue(String value) {
        if (value == null) {
            return "";
        }

        // Si la valeur contient des guillemets, points-virgules ou retours à la ligne,
        // l'entourer de guillemets et doubler les guillemets internes
        if (value.contains("\"") || value.contains(";") || value.contains("\n") || value.contains("\r")) {
            value = value.replace("\"", "\"\"");
            return "\"" + value + "\"";
        }

        return value;
    }

    /**
     * Formate un BigDecimal pour l'export CSV (avec point comme séparateur décimal)
     */
    private String formatDecimal(BigDecimal value) {
        if (value == null) {
            return "0.00";
        }
        return String.format(Locale.US, "%.2f", value);
    }

    /**
     * Configure la hauteur responsive de la table
     */
    private void setupTableHeight() {
        double rowHeight = 50;
        salesTable.setFixedCellSize(rowHeight);

        salesTable.heightProperty().addListener((obs, oldHeight, newHeight) -> {
            if (newHeight.doubleValue() > 100) {
                calculateRowsPerPage();
            }
        });
    }

    /**
     * Calcule dynamiquement le nombre de lignes par page selon la hauteur de la table
     */
    private void calculateRowsPerPage() {
        double tableHeight = salesTable.getHeight();
        double headerHeight = 40;
        double rowHeight = 50;
        double availableHeight = tableHeight - headerHeight;

        if (availableHeight > 0) {
            int calculatedRows = (int) Math.floor(availableHeight / rowHeight);
            int newRowsPerPage = Math.max(5, Math.min(25, calculatedRows));

            if (newRowsPerPage != rowsPerPage) {
                rowsPerPage = newRowsPerPage;
                updatePagination();
            }
        }
    }

    /**
     * Met à jour les boutons de pagination
     */
    private void updatePaginationButtons() {
        totalPages = (int) Math.ceil((double) allSales.size() / rowsPerPage);
        if (totalPages == 0) totalPages = 1;

        pageButtonsContainer.getChildren().clear();

        int startPage = Math.max(0, currentPage - MAX_PAGE_BUTTONS / 2);
        int endPage = Math.min(totalPages, startPage + MAX_PAGE_BUTTONS);

        if (endPage - startPage < MAX_PAGE_BUTTONS) {
            startPage = Math.max(0, endPage - MAX_PAGE_BUTTONS);
        }

        for (int i = startPage; i < endPage; i++) {
            final int pageIndex = i;
            Button pageButton = new Button(String.valueOf(i + 1));
            pageButton.getStyleClass().add("pagination-page-button");

            if (i == currentPage) {
                pageButton.getStyleClass().add("active");
            }

            pageButton.setOnAction(e -> goToPage(pageIndex));
            pageButtonsContainer.getChildren().add(pageButton);
        }

        prevButton.setDisable(currentPage == 0);
        nextButton.setDisable(currentPage >= totalPages - 1);

        updateTableData();
    }

    /**
     * Met à jour les données affichées dans la table
     */
    private void updateTableData() {
        int fromIndex = currentPage * rowsPerPage;
        int toIndex = Math.min(fromIndex + rowsPerPage, allSales.size());

        if (allSales.isEmpty()) {
            sales.clear();
        } else {
            sales.clear();
            for (int i = fromIndex; i < toIndex; i++) {
                sales.add(allSales.get(i));
            }
        }

        salesTable.setItems(sales);
        salesTable.refresh();
    }

    /**
     * Aller à une page spécifique
     */
    private void goToPage(int pageIndex) {
        if (pageIndex >= 0 && pageIndex < totalPages) {
            currentPage = pageIndex;
            updatePaginationButtons();
        }
    }

    /**
     * Met à jour la pagination après un changement de données
     */
    private void updatePagination() {
        currentPage = 0;
        updatePaginationButtons();
    }

    /**
     * Met à jour la pagination sans changer la page actuelle
     */
    private void refreshPagination() {
        int newTotalPages = (int) Math.ceil((double) allSales.size() / rowsPerPage);
        if (newTotalPages == 0) newTotalPages = 1;

        if (currentPage >= newTotalPages) {
            currentPage = Math.max(0, newTotalPages - 1);
        }

        updatePaginationButtons();
    }

    /**
     * Handler pour le bouton Previous
     */
    @FXML
    private void handlePreviousPage() {
        if (currentPage > 0) {
            goToPage(currentPage - 1);
        }
    }

    /**
     * Handler pour le bouton Next
     */
    @FXML
    private void handleNextPage() {
        if (currentPage < totalPages - 1) {
            goToPage(currentPage + 1);
        }
    }

    /**
     * Charge les ventes de manière asynchrone pour éviter de bloquer l'interface
     */
    private void loadSalesAsync() {
        // Afficher l'indicateur de chargement
        if (loadingIndicator != null) {
            loadingIndicator.setVisible(true);
        }
        if (statusLabel != null) {
            statusLabel.setText("Chargement des ventes...");
        }

        // Désactiver les contrôles pendant le chargement
        setControlsDisabled(true);

        // Créer une tâche asynchrone
        Task<List<Sale>> loadTask = new Task<List<Sale>>() {
            @Override
            protected List<Sale> call() throws Exception {
                log.info("Début du chargement asynchrone des ventes");

                LocalDateTime startDate = startDatePicker.getValue().atStartOfDay();
                LocalDateTime endDate = endDatePicker.getValue().atTime(23, 59, 59);

                // Récupérer les ventes (cette opération se fait en arrière-plan)
                List<Sale> saleList = saleService.getSalesByDateRange(startDate, endDate);

                // Filtrer par recherche
                String searchText = searchField.getText();
                if (searchText != null && !searchText.trim().isEmpty()) {
                    String searchLower = searchText.toLowerCase().trim();
                    saleList = saleList.stream()
                        .filter(sale ->
                            sale.getSaleNumber().toLowerCase().contains(searchLower) ||
                            sale.getSeller().getFirstName().toLowerCase().contains(searchLower) ||
                            sale.getSeller().getLastName().toLowerCase().contains(searchLower)
                        )
                        .toList();
                }

                log.info("Ventes chargées: {}", saleList.size());
                return saleList;
            }
        };

        // Gestion du succès
        loadTask.setOnSucceeded(event -> {
            try {
                List<Sale> saleList = loadTask.getValue();

                allSales.clear();
                allSales.addAll(saleList);

                // Mettre à jour la pagination et la table
                updatePagination();

                updateStatistics();
                updateFooterLabels();

                log.info("Affichage de {} ventes", allSales.size());

                if (statusLabel != null) {
                    statusLabel.setText("Prêt - " + allSales.size() + " vente(s) chargée(s)");
                }
            } catch (Exception e) {
                log.error("Erreur lors de l'affichage des ventes", e);
                if (statusLabel != null) {
                    statusLabel.setText("Erreur lors de l'affichage");
                }
            } finally {
                if (loadingIndicator != null) {
                    loadingIndicator.setVisible(false);
                }
                setControlsDisabled(false);
            }
        });

        // Gestion des erreurs
        loadTask.setOnFailed(event -> {
            Throwable exception = loadTask.getException();
            log.error("Erreur lors du chargement des ventes", exception);

            Platform.runLater(() -> {
                DialogUtils.showError("Erreur",
                    "Impossible de charger les ventes: " + exception.getMessage());

                if (statusLabel != null) {
                    statusLabel.setText("Erreur de chargement");
                }
                if (loadingIndicator != null) {
                    loadingIndicator.setVisible(false);
                }
                setControlsDisabled(false);
            });
        });

        // Lancer la tâche dans un thread séparé
        Thread loadThread = new Thread(loadTask);
        loadThread.setDaemon(true);
        loadThread.start();
    }

    /**
     * Active/désactive les contrôles pendant le chargement
     */
    private void setControlsDisabled(boolean disabled) {
        if (searchField != null) searchField.setDisable(disabled);
        if (dateRangeComboBox != null) dateRangeComboBox.setDisable(disabled);
        if (startDatePicker != null) startDatePicker.setDisable(disabled);
        if (endDatePicker != null) endDatePicker.setDisable(disabled);
        if (applyDateFilterButton != null) applyDateFilterButton.setDisable(disabled);
        if (exportButton != null) exportButton.setDisable(disabled);
    }

    private void updateStatistics() {
        BigDecimal totalRevenue = allSales.stream()
            .map(Sale::getTotalAmount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        int transactionCount = allSales.size();

        BigDecimal averageSale = transactionCount > 0 ?
            totalRevenue.divide(BigDecimal.valueOf(transactionCount), 2, java.math.RoundingMode.HALF_UP) :
            BigDecimal.ZERO;

        totalRevenueLabel.setText(CURRENCY_FORMATTER.format(totalRevenue));
        totalTransactionsLabel.setText(String.valueOf(transactionCount));
        averageSaleLabel.setText(CURRENCY_FORMATTER.format(averageSale));
    }

    private void updateFooterLabels() {
        totalLabel.setText("Total: " + allSales.size() + " ventes");
        filteredLabel.setText("Affichées: " + sales.size());

        // Mettre à jour le label de période
        String period = dateRangeComboBox.getValue();
        selectedPeriodLabel.setText("Période: " + (period != null ? period : "Toutes"));

        // Mettre à jour le statut
        statusLabel.setText("Prêt");
    }
}
