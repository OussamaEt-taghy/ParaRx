package oussama.pararx.controllers;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Stock;
import oussama.pararx.services.StockService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.math.BigDecimal;
import java.net.URL;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.ResourceBundle;

@Slf4j
public class StockController implements Initializable {

    // ===== FXML Components =====
    @FXML private TextField searchField;
    @FXML private Button lowStockButton;
    @FXML private Button emptyStockButton;
    @FXML private Button allStocksButton;
    @FXML private Button initStocksButton;

    // Stat Cards Labels
    @FXML private Label totalProductsLabel;
    @FXML private Label lowStockCountLabel;
    @FXML private Label emptyStockCountLabel;

    // Table
    @FXML private TableView<Stock> stocksTable;
    @FXML private TableColumn<Stock, String> productNameColumn;
    @FXML private TableColumn<Stock, String> currentQuantityColumn;
    @FXML private TableColumn<Stock, String> minThresholdColumn;
    @FXML private TableColumn<Stock, String> statusColumn;
    @FXML private TableColumn<Stock, String> createdAtColumn;
    @FXML private TableColumn<Stock, String> updatedAtColumn;
    @FXML private TableColumn<Stock, Void> actionsColumn;

    // Footer Labels
    @FXML private Label totalLabel;
    @FXML private Label filteredLabel;
    @FXML private Label lowStockLabel;
    @FXML private Label emptyStockLabel;
    @FXML private Label totalValueLabel;
    @FXML private Label statusLabel;

    // Pagination
    @FXML private Button prevButton;
    @FXML private Button nextButton;
    @FXML private HBox pageButtonsContainer;
    @FXML private HBox paginationBox;

    // ===== Services & Data =====
    private final StockService stockService;
    private final UserSession userSession;
    private ObservableList<Stock> stocksList;
    private FilteredList<Stock> filteredData;
    private SortedList<Stock> sortedData;

    // ===== Pagination =====
    private int rowsPerPage = 10;
    private static final int MAX_PAGE_BUTTONS = 5;
    private int currentPage = 0;
    private int totalPages = 0;

    // ===== Filter State =====
    private FilterMode currentFilter = FilterMode.ALL;

    // ===== Formatters =====
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final NumberFormat CURRENCY_FORMATTER;
    private static final NumberFormat QUANTITY_FORMATTER = NumberFormat.getIntegerInstance(Locale.FRANCE);

    static {
        CURRENCY_FORMATTER = NumberFormat.getCurrencyInstance(new Locale("fr", "MA"));
        if (CURRENCY_FORMATTER instanceof java.text.DecimalFormat) {
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setPositiveSuffix(" DH");
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setNegativeSuffix(" DH");
        }
    }

    // ===== Filter Enum =====
    private enum FilterMode {
        ALL, LOW_STOCK, EMPTY_STOCK
    }

    public StockController() {
        this.stockService = new StockService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        System.out.println("=== Initialisation de la page Stocks ===");
        log.info("=== Initialisation de la page Stocks ===");
        setupTableColumns();
        setupSearchFilter();
        setupTableHeight();
        setupPagination();
        loadStocks();

        // Forcer le calcul initial après le rendu complet de la scène
        Platform.runLater(() -> {
            Platform.runLater(() -> {
                System.out.println("=== Calcul initial de rowsPerPage après rendu ===");
                log.info("=== Calcul initial de rowsPerPage après rendu ===");
                calculateRowsPerPage();
            });
        });
    }

    /**
     * Configure la hauteur responsive de la table
     */
    private void setupTableHeight() {
        double rowHeight = 50;
        stocksTable.setFixedCellSize(rowHeight);

        System.out.println(">>> setupTableHeight() - Configuration initiale");

        stocksTable.heightProperty().addListener((obs, oldHeight, newHeight) -> {
            System.out.println(">>> Table height changed: " + oldHeight.doubleValue() + " -> " + newHeight.doubleValue());
            if (newHeight.doubleValue() > 100) {
                calculateRowsPerPage();
            }
        });
    }

    /**
     * Calcule dynamiquement le nombre de lignes par page selon la hauteur de la table
     */
    private void calculateRowsPerPage() {
        double tableHeight = stocksTable.getHeight();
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
     * Configuration des colonnes du TableView
     */
    private void setupTableColumns() {
        // Colonne Produit (nom + code-barres)
        productNameColumn.setCellValueFactory(cellData -> {
            Product product = cellData.getValue().getProduct();
            String productInfo = product.getName() + " (" + product.getCodeBarre() + ")";
            return new SimpleStringProperty(productInfo);
        });

        // Colonne Quantité en Stock
        currentQuantityColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(QUANTITY_FORMATTER.format(cellData.getValue().getCurrentQuantity()))
        );

        // Style pour la colonne quantité (couleur selon le stock)
        currentQuantityColumn.setCellFactory(column -> new TableCell<Stock, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    getStyleClass().removeAll("stock-empty", "stock-low", "stock-normal");
                } else {
                    setText(item);
                    Stock stock = getTableView().getItems().get(getIndex());
                    Product product = stock.getProduct();

                    getStyleClass().removeAll("stock-empty", "stock-low", "stock-normal");
                    if (stock.getCurrentQuantity() == 0) {
                        getStyleClass().add("stock-empty");
                    } else if (stock.getCurrentQuantity() <= product.getMinStockLevel()) {
                        getStyleClass().add("stock-low");
                    } else {
                        getStyleClass().add("stock-normal");
                    }
                }
            }
        });

        // Colonne Date Création
        createdAtColumn.setCellValueFactory(cellData -> {
            String date = cellData.getValue().getCreatedAt() != null
                ? cellData.getValue().getCreatedAt().format(DATE_FORMATTER)
                : "-";
            return new SimpleStringProperty(date);
        });

        // Colonne Seuil Minimum
        minThresholdColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(QUANTITY_FORMATTER.format(cellData.getValue().getProduct().getMinStockLevel()))
        );

        // Colonne Statut
        statusColumn.setCellValueFactory(cellData -> {
            Stock stock = cellData.getValue();
            String status;
            if (stock.getCurrentQuantity() == 0) {
                status = "Stock Vide";
            } else if (stock.getCurrentQuantity() <= stock.getProduct().getMinStockLevel()) {
                status = "Stock Faible";
            } else {
                status = "Normal";
            }
            return new SimpleStringProperty(status);
        });

        // Style pour la colonne statut
        statusColumn.setCellFactory(column -> new TableCell<Stock, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    getStyleClass().removeAll("status-normal", "status-low", "status-empty");
                } else {
                    setText(item);
                    getStyleClass().removeAll("status-normal", "status-low", "status-empty");
                    if (item.equals("Stock Vide")) {
                        getStyleClass().add("status-empty");
                    } else if (item.equals("Stock Faible")) {
                        getStyleClass().add("status-low");
                    } else {
                        getStyleClass().add("status-normal");
                    }
                }
            }
        });

        // Colonne Date Création
        createdAtColumn.setCellValueFactory(cellData -> {
            String date = cellData.getValue().getCreatedAt() != null
                ? cellData.getValue().getCreatedAt().format(DATE_FORMATTER)
                : "-";
            return new SimpleStringProperty(date);
        });

        // Colonne Dernière MAJ
        updatedAtColumn.setCellValueFactory(cellData -> {
            String date = cellData.getValue().getUpdatedAt() != null
                ? cellData.getValue().getUpdatedAt().format(DATE_FORMATTER)
                : "-";
            return new SimpleStringProperty(date);
        });

        // Colonne Actions
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button editButton = createActionButton("mdi2p-pencil", "#0077B6", "Ajuster Stock");
            private final Button infoButton = createActionButton("mdi2i-information", "#195927", "Informations");
            private final HBox actionBox = new HBox(6, editButton, infoButton);

            {
                actionBox.setAlignment(Pos.CENTER);

                editButton.setOnAction(event -> {
                    Stock stock = getTableView().getItems().get(getIndex());
                    handleEditStock(stock);
                });

                infoButton.setOnAction(event -> {
                    Stock stock = getTableView().getItems().get(getIndex());
                    handleShowStockInfo(stock);
                });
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
    }

    /**
     * Crée un bouton d'action stylisé
     */
    private Button createActionButton(String iconLiteral, String iconColor, String tooltip) {
        Button button = new Button();
        FontIcon icon = new FontIcon(iconLiteral);
        icon.setIconSize(16);
        icon.setIconColor(javafx.scene.paint.Paint.valueOf(iconColor));
        button.setGraphic(icon);
        button.setTooltip(new Tooltip(tooltip));
        button.getStyleClass().add("action-button");
        return button;
    }

    /**
     * Configuration du filtre de recherche en temps réel
     */
    private void setupSearchFilter() {
        stocksList = FXCollections.observableArrayList();
        filteredData = new FilteredList<>(stocksList, p -> true);

        sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(stocksTable.comparatorProperty());

        searchField.textProperty().addListener((observable, oldValue, newValue) -> {
            applyFilters();
        });
    }

    /**
     * Applique les filtres (recherche + filtre mode)
     */
    private void applyFilters() {
        filteredData.setPredicate(stock -> {
            // Filtre par mode (tous, stock faible, stock vide)
            boolean modeFilter = true;
            switch (currentFilter) {
                case LOW_STOCK:
                    modeFilter = stock.getCurrentQuantity() <= stock.getProduct().getMinStockLevel() && stock.getCurrentQuantity() > 0;
                    break;
                case EMPTY_STOCK:
                    modeFilter = stock.getCurrentQuantity() == 0;
                    break;
                case ALL:
                default:
                    modeFilter = true;
                    break;
            }

            if (!modeFilter) {
                return false;
            }

            // Filtre par recherche
            String searchTerm = searchField.getText();
            if (searchTerm == null || searchTerm.trim().isEmpty()) {
                return true;
            }

            String lowerCaseFilter = searchTerm.toLowerCase();
            Product product = stock.getProduct();

            // Recherche dans le nom du produit
            if (product.getName().toLowerCase().contains(lowerCaseFilter)) {
                return true;
            }

            // Recherche dans le code-barres
            if (product.getCodeBarre().toLowerCase().contains(lowerCaseFilter)) {
                return true;
            }

            // Recherche dans le segment
            if (product.getSegment().getName().toLowerCase().contains(lowerCaseFilter)) {
                return true;
            }

            // Recherche dans le fournisseur
            if (product.getSupplier().getName().toLowerCase().contains(lowerCaseFilter)) {
                return true;
            }

            return false;
        });

        updatePagination();
        updateStats();
    }

    /**
     * Configuration de la pagination
     */
    private void setupPagination() {
        currentPage = 0;
        updatePaginationButtons();
    }

    /**
     * Met à jour les boutons de pagination
     */
    private void updatePaginationButtons() {
        totalPages = (int) Math.ceil((double) sortedData.size() / rowsPerPage);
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
        int toIndex = Math.min(fromIndex + rowsPerPage, sortedData.size());

        if (sortedData.isEmpty()) {
            stocksTable.setItems(FXCollections.observableArrayList());
        } else {
            ObservableList<Stock> pageData = FXCollections.observableArrayList();
            for (int i = fromIndex; i < toIndex; i++) {
                pageData.add(sortedData.get(i));
            }

            stocksTable.setItems(pageData);
            stocksTable.refresh();
        }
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
        int newTotalPages = (int) Math.ceil((double) sortedData.size() / rowsPerPage);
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
     * Charge les stocks depuis la base de données
     */
    private void loadStocks() {
        try {
            statusLabel.setText("Chargement...");
            List<Stock> stocks = stockService.getAllStocks();
            stocksList.setAll(stocks);
            updatePagination();
            updateStats();
            statusLabel.setText("Données chargées");
            log.info("Stocks chargés: {}", stocks.size());
        } catch (Exception e) {
            log.error("Erreur lors du chargement des stocks", e);
            DialogUtils.showError("Erreur de chargement", "Impossible de charger les stocks: " + e.getMessage());
            statusLabel.setText("Erreur de chargement");
        }
    }

    /**
     * Met à jour les statistiques
     */
    private void updateStats() {
        int total = filteredData.size();
        long lowStockCount = filteredData.stream()
            .mapToLong(s -> (s.getCurrentQuantity() <= s.getProduct().getMinStockLevel() && s.getCurrentQuantity() > 0) ? 1 : 0)
            .sum();
        long emptyStockCount = filteredData.stream()
            .mapToLong(s -> s.getCurrentQuantity() == 0 ? 1 : 0)
            .sum();

        double totalValue = filteredData.stream()
            .mapToDouble(s -> s.getProduct().getPurchasePrice().multiply(BigDecimal.valueOf(s.getCurrentQuantity())).doubleValue())
            .sum();

        // Mettre à jour les cartes de statistiques
        totalProductsLabel.setText(String.valueOf(total));
        lowStockCountLabel.setText(String.valueOf(lowStockCount));
        emptyStockCountLabel.setText(String.valueOf(emptyStockCount));
        totalValueLabel.setText(CURRENCY_FORMATTER.format(totalValue));

        // Mettre à jour les labels du footer
        totalLabel.setText(String.format("Total: %d stock%s", total, total > 1 ? "s" : ""));
        filteredLabel.setText(String.format("Affichés: %d", stocksTable.getItems().size()));
        lowStockLabel.setText(String.format("Stock faible: %d", lowStockCount));
        emptyStockLabel.setText(String.format("Stock vide: %d", emptyStockCount));
    }

    /**
     * Handlers pour les filtres
     */
    @FXML
    private void handleShowAllStocks() {
        setFilterMode(FilterMode.ALL);
        updateFilterButtonStyles();
        applyFilters();
    }

    @FXML
    private void handleShowLowStock() {
        setFilterMode(FilterMode.LOW_STOCK);
        updateFilterButtonStyles();
        applyFilters();
    }

    @FXML
    private void handleShowEmptyStock() {
        setFilterMode(FilterMode.EMPTY_STOCK);
        updateFilterButtonStyles();
        applyFilters();
    }

    private void setFilterMode(FilterMode mode) {
        this.currentFilter = mode;
    }

    private void updateFilterButtonStyles() {
        // Retirer les styles actifs
        allStocksButton.getStyleClass().remove("btn-filter-active");
        lowStockButton.getStyleClass().remove("btn-filter-active");
        emptyStockButton.getStyleClass().remove("btn-filter-active");

        // Ajouter le style actif au bouton sélectionné
        switch (currentFilter) {
            case ALL:
                allStocksButton.getStyleClass().add("btn-filter-active");
                break;
            case LOW_STOCK:
                lowStockButton.getStyleClass().add("btn-filter-active");
                break;
            case EMPTY_STOCK:
                emptyStockButton.getStyleClass().add("btn-filter-active");
                break;
        }
    }

    @FXML
    private void handleInitializeStocks() {
        log.info("Initialisation des stocks manquants");

        if (DialogUtils.showConfirmation("Initialiser les stocks",
            "Cette action va créer des stocks avec une quantité de 0 pour tous les produits qui n'en ont pas encore.\n\nVoulez-vous continuer ?")) {

            try {
                String currentUser = userSession.getCurrentUserFullName();
                int initialized = stockService.initializeMissingStocks(currentUser);

                loadStocks();

                String message = String.format("Initialisation terminée !\n\n%d nouveau%s stock%s créé%s.",
                    initialized,
                    initialized > 1 ? "x" : "",
                    initialized > 1 ? "s" : "",
                    initialized > 1 ? "s" : "");

                DialogUtils.showSuccess("Stocks initialisés", message);
                log.info("Stocks initialisés: {} nouveaux stocks créés", initialized);
            } catch (Exception e) {
                log.error("Erreur lors de l'initialisation des stocks", e);
                DialogUtils.showError("Erreur", "Une erreur est survenue lors de l'initialisation : " + e.getMessage());
            }
        }
    }

    /**
     * Gère l'édition/ajustement d'un stock
     */
    private void handleEditStock(Stock stock) {
        log.info("Ouverture du dialogue d'ajustement pour: {}", stock.getProduct().getName());
        createStockDialog(stock);
    }

    /**
     * Affiche les informations détaillées d'un stock
     */
    private void handleShowStockInfo(Stock stock) {
        Product product = stock.getProduct();
        String info = String.format(
            "Informations détaillées du stock\n\n" +
            "Produit: %s\n" +
            "Code-barres: %s\n" +
            "Segment: %s\n" +
            "Fournisseur: %s\n\n" +
            "Quantité actuelle: %s\n" +
            "Stock minimum: %s\n" +
            "Prix unitaire: %s\n" +
            "Valeur totale: %s\n\n" +
            "Dernière mise à jour: %s\n" +
            "Mise à jour par: %s",
            product.getName(),
            product.getCodeBarre(),
            product.getSegment().getName(),
            product.getSupplier().getName(),
            QUANTITY_FORMATTER.format(stock.getCurrentQuantity()),
            QUANTITY_FORMATTER.format(product.getMinStockLevel()),
            CURRENCY_FORMATTER.format(product.getPurchasePrice()),
            CURRENCY_FORMATTER.format(product.getPurchasePrice().multiply(BigDecimal.valueOf(stock.getCurrentQuantity()))),
            stock.getUpdatedAt() != null ? stock.getUpdatedAt().format(DATE_FORMATTER) :
                (stock.getCreatedAt() != null ? stock.getCreatedAt().format(DATE_FORMATTER) : "Non disponible"),
            stock.getUpdatedBy() != null ? stock.getUpdatedBy() :
                (stock.getCreatedBy() != null ? stock.getCreatedBy() : "Non disponible")
        );

        DialogUtils.showInfo("Informations du Stock", info);
    }

    /**
     * Crée et affiche le dialogue d'ajustement de stock
     */
    private void createStockDialog(Stock stock) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/stock-dialog.fxml"));
            VBox dialogContent = loader.load();

            // Récupération des composants FXML
            Label productNameLabel = (Label) dialogContent.lookup("#productNameLabel");
            Label codeBarreLabel = (Label) dialogContent.lookup("#codeBarreLabel");
            Label segmentLabel = (Label) dialogContent.lookup("#segmentLabel");
            Label minStockLabel = (Label) dialogContent.lookup("#minStockLabel");
            Label currentQuantityLabel = (Label) dialogContent.lookup("#currentQuantityLabel");
            Label newQuantityLabel = (Label) dialogContent.lookup("#newQuantityLabel");

            TextField exactQuantityField = (TextField) dialogContent.lookup("#exactQuantityField");
            TextField adjustmentField = (TextField) dialogContent.lookup("#adjustmentField");

            Button setExactButton = (Button) dialogContent.lookup("#setExactButton");
            Button adjustButton = (Button) dialogContent.lookup("#adjustButton");
            Button add10Button = (Button) dialogContent.lookup("#add10Button");
            Button add50Button = (Button) dialogContent.lookup("#add50Button");
            Button sub10Button = (Button) dialogContent.lookup("#sub10Button");
            Button sub50Button = (Button) dialogContent.lookup("#sub50Button");
            Button zeroButton = (Button) dialogContent.lookup("#zeroButton");

            HBox errorContainer = (HBox) dialogContent.lookup("#errorContainer");
            Label errorLabel = (Label) dialogContent.lookup("#errorLabel");

            Button cancelButton = (Button) dialogContent.lookup("#cancelButton");
            Button saveButton = (Button) dialogContent.lookup("#saveButton");

            // Remplir les informations du produit
            Product product = stock.getProduct();
            productNameLabel.setText(product.getName());
            codeBarreLabel.setText(product.getCodeBarre());
            segmentLabel.setText(product.getSegment().getName());
            minStockLabel.setText(QUANTITY_FORMATTER.format(product.getMinStockLevel()));
            currentQuantityLabel.setText(QUANTITY_FORMATTER.format(stock.getCurrentQuantity()));

            // Variable pour stocker la nouvelle quantité
            final int[] newQuantity = {stock.getCurrentQuantity()};

            // Méthode pour mettre à jour l'affichage de la nouvelle quantité
            Runnable updateNewQuantityDisplay = () -> {
                newQuantityLabel.setText(QUANTITY_FORMATTER.format(newQuantity[0]));

                // Mettre à jour le style en fonction du statut
                newQuantityLabel.getStyleClass().removeAll("quantity-normal", "quantity-low", "quantity-empty");
                if (newQuantity[0] == 0) {
                    newQuantityLabel.getStyleClass().add("quantity-empty");
                } else if (newQuantity[0] <= product.getMinStockLevel()) {
                    newQuantityLabel.getStyleClass().add("quantity-low");
                } else {
                    newQuantityLabel.getStyleClass().add("quantity-normal");
                }
            };

            // Initialiser l'affichage
            updateNewQuantityDisplay.run();

            // Handlers pour les boutons
            setExactButton.setOnAction(e -> {
                try {
                    int quantity = Integer.parseInt(exactQuantityField.getText().trim());
                    if (quantity < 0) {
                        showError(errorContainer, errorLabel, "La quantité ne peut pas être négative");
                        return;
                    }
                    newQuantity[0] = quantity;
                    updateNewQuantityDisplay.run();
                    hideError(errorContainer, errorLabel);
                    exactQuantityField.clear();
                } catch (NumberFormatException ex) {
                    showError(errorContainer, errorLabel, "Veuillez saisir un nombre valide");
                }
            });

            adjustButton.setOnAction(e -> {
                try {
                    String input = adjustmentField.getText().trim();
                    int adjustment = Integer.parseInt(input.startsWith("+") ? input.substring(1) : input);
                    int resultQuantity = newQuantity[0] + adjustment;
                    if (resultQuantity < 0) {
                        showError(errorContainer, errorLabel, "La quantité résultante ne peut pas être négative");
                        return;
                    }
                    newQuantity[0] = resultQuantity;
                    updateNewQuantityDisplay.run();
                    hideError(errorContainer, errorLabel);
                    adjustmentField.clear();
                } catch (NumberFormatException ex) {
                    showError(errorContainer, errorLabel, "Veuillez saisir un nombre valide (ex: +10, -5)");
                }
            });

            add10Button.setOnAction(e -> {
                newQuantity[0] += 10;
                updateNewQuantityDisplay.run();
                hideError(errorContainer, errorLabel);
            });

            add50Button.setOnAction(e -> {
                newQuantity[0] += 50;
                updateNewQuantityDisplay.run();
                hideError(errorContainer, errorLabel);
            });

            sub10Button.setOnAction(e -> {
                if (newQuantity[0] >= 10) {
                    newQuantity[0] -= 10;
                    updateNewQuantityDisplay.run();
                    hideError(errorContainer, errorLabel);
                } else {
                    showError(errorContainer, errorLabel, "Impossible de soustraire 10 (quantité insuffisante)");
                }
            });

            sub50Button.setOnAction(e -> {
                if (newQuantity[0] >= 50) {
                    newQuantity[0] -= 50;
                    updateNewQuantityDisplay.run();
                    hideError(errorContainer, errorLabel);
                } else {
                    showError(errorContainer, errorLabel, "Impossible de soustraire 50 (quantité insuffisante)");
                }
            });

            zeroButton.setOnAction(e -> {
                newQuantity[0] = 0;
                updateNewQuantityDisplay.run();
                hideError(errorContainer, errorLabel);
            });

            // Créer le dialogue
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("Ajuster le Stock");
            dialog.getDialogPane().setContent(dialogContent);

            // Ajouter les types de boutons
            ButtonType cancelButtonType = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
            ButtonType saveButtonType = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(cancelButtonType, saveButtonType);

            // Masquer les boutons par défaut et utiliser les nôtres
            dialog.getDialogPane().lookupButton(cancelButtonType).setVisible(false);
            dialog.getDialogPane().lookupButton(saveButtonType).setVisible(false);

            // Gestion des boutons personnalisés
            cancelButton.setOnAction(e -> dialog.setResult(cancelButtonType));
            saveButton.setOnAction(e -> {
                if (newQuantity[0] != stock.getCurrentQuantity()) {
                    dialog.setResult(saveButtonType);
                } else {
                    showError(errorContainer, errorLabel, "Aucun changement détecté");
                }
            });

            // Appliquer les styles CSS
            dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/oussama/pararx/css/admin-styles.css").toExternalForm());
            dialog.getDialogPane().getStyleClass().add("dialog-pane");

            // Afficher le dialogue et traiter le résultat
            Optional<ButtonType> result = dialog.showAndWait();
            if (result.isPresent() && result.get().getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                saveStockAdjustment(stock, newQuantity[0]);
            }

        } catch (Exception e) {
            log.error("Erreur lors de l'ouverture du dialogue d'ajustement de stock", e);
            DialogUtils.showError("Erreur", "Impossible d'ouvrir le dialogue: " + e.getMessage());
        }
    }

    private void showError(HBox errorContainer, Label errorLabel, String message) {
        errorLabel.setText(message);
        errorContainer.setVisible(true);
        errorContainer.setManaged(true);
    }

    private void hideError(HBox errorContainer, Label errorLabel) {
        errorContainer.setVisible(false);
        errorContainer.setManaged(false);
    }

    /**
     * Sauvegarde l'ajustement de stock
     */
    private void saveStockAdjustment(Stock stock, int newQuantity) {
        try {
            String currentUser = userSession.getCurrentUserFullName();
            Stock updatedStock = stockService.updateStockQuantity(stock.getId(), newQuantity, currentUser);

            // Mettre à jour l'objet local dans la liste
            int index = stocksList.indexOf(stock);
            if (index >= 0) {
                stocksList.set(index, updatedStock);
            }

            // Forcer le rafraîchissement de la table
            Platform.runLater(() -> {
                stocksTable.refresh();
                updateTableData();
            });
            updateStats();

            String message = String.format("Stock ajusté pour '%s': %s → %s",
                stock.getProduct().getName(),
                QUANTITY_FORMATTER.format(stock.getCurrentQuantity()),
                QUANTITY_FORMATTER.format(newQuantity));

            DialogUtils.showSuccess("Stock mis à jour", message);
            log.info("Stock ajusté: {} (ID: {}) {} -> {}",
                stock.getProduct().getName(), stock.getId(), stock.getCurrentQuantity(), newQuantity);
        } catch (Exception e) {
            log.error("Erreur lors de la mise à jour du stock", e);
            DialogUtils.showError("Erreur", "Une erreur est survenue lors de la mise à jour : " + e.getMessage());
        }
    }
}