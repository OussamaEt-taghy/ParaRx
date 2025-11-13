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
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Segment;
import oussama.pararx.entities.Supplier;
import oussama.pararx.entities.Stock;
import oussama.pararx.services.ProductService;
import oussama.pararx.services.SegmentService;
import oussama.pararx.services.StockService;
import oussama.pararx.services.SupplierService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.math.BigDecimal;
import java.net.URL;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.ResourceBundle;

@Slf4j
public class ProductController implements Initializable {

    // ===== FXML Components =====
    @FXML private TextField searchField;
    @FXML private Button addButton;

    // Stat Cards Labels
    @FXML private Label totalProductsLabel;
    @FXML private Label activeProductsLabel;
    @FXML private Label lowStockProductsLabel;
    @FXML private Label totalValueLabel;

    @FXML private TableView<Product> productsTable;
    @FXML private TableColumn<Product, String> codeBarreColumn;
    @FXML private TableColumn<Product, String> nameColumn;
    @FXML private TableColumn<Product, String> segmentColumn;
    @FXML private TableColumn<Product, String> supplierColumn;
    @FXML private TableColumn<Product, String> purchasePriceColumn;
    @FXML private TableColumn<Product, String> sellingPriceColumn;
    @FXML private TableColumn<Product, String> priceWithVatColumn;
    @FXML private TableColumn<Product, String> vatRateColumn;
    @FXML private TableColumn<Product, String> marginColumn;
    @FXML private TableColumn<Product, String> stockColumn;
    @FXML private TableColumn<Product, String> stockMinColumn;
    @FXML private TableColumn<Product, String> statusColumn;
    @FXML private TableColumn<Product, String> createdAtColumn;
    @FXML private TableColumn<Product, Void> actionsColumn;

    // Footer Labels
    @FXML private Label totalLabel;
    @FXML private Label filteredLabel;
    @FXML private Label statusLabel;

    @FXML private Button prevButton;
    @FXML private Button nextButton;
    @FXML private HBox pageButtonsContainer;
    @FXML private HBox paginationBox;

    // ===== Services & Data =====
    private final ProductService productService;
    private final SegmentService segmentService;
    private final SupplierService supplierService;
    private final UserSession userSession;
    private ObservableList<Product> productsList;
    private FilteredList<Product> filteredData;
    private SortedList<Product> sortedData;

    // ===== Pagination =====
    private int rowsPerPage = 10;
    private static final int MAX_PAGE_BUTTONS = 5;
    private int currentPage = 0;
    private int totalPages = 0;

    // ===== Auto-refresh des stocks =====
    private ScheduledExecutorService stockRefreshExecutor;
    private static final long STOCK_REFRESH_INTERVAL_SECONDS = 10; // Rafraîchir toutes les 10 secondes
    private final StockService stockService;

    // ===== Formatters =====
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final NumberFormat CURRENCY_FORMATTER;

    static {
        CURRENCY_FORMATTER = NumberFormat.getCurrencyInstance(new Locale("fr", "MA"));
        // Personnaliser pour afficher "DH" au lieu du symbole par défaut
        if (CURRENCY_FORMATTER instanceof java.text.DecimalFormat) {
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setPositiveSuffix(" DH");
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setNegativeSuffix(" DH");
        }
    }

    public ProductController() {
        this.productService = new ProductService();
        this.segmentService = new SegmentService();
        this.supplierService = new SupplierService();
        this.stockService = new StockService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        System.out.println("=== Initialisation de la page Produits ===");
        log.info("=== Initialisation de la page Produits ===");
        setupTableColumns();
        setupSearchFilter();
        setupTableHeight();
        setupPagination();
        loadProducts();

        // Démarrer le rafraîchissement automatique des stocks
        startAutoRefresh();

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
        productsTable.setFixedCellSize(rowHeight);

        System.out.println(">>> setupTableHeight() - Configuration initiale");

        productsTable.heightProperty().addListener((obs, oldHeight, newHeight) -> {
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
        double tableHeight = productsTable.getHeight();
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
        // Colonne Code-barres
        codeBarreColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(cellData.getValue().getCodeBarre())
        );

        // Colonne Nom
        nameColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(cellData.getValue().getName())
        );

        // Colonne Segment
        segmentColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(cellData.getValue().getSegment().getName())
        );

        // Colonne Fournisseur
        supplierColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(cellData.getValue().getSupplier().getName())
        );

        // Colonne Prix d'achat
        purchasePriceColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(CURRENCY_FORMATTER.format(cellData.getValue().getPurchasePrice()))
        );

        // Colonne Prix de vente
        sellingPriceColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(CURRENCY_FORMATTER.format(cellData.getValue().getSellingPrice()))
        );

        // Colonne Prix TTC
        priceWithVatColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(CURRENCY_FORMATTER.format(cellData.getValue().getSellingPriceWithVat()))
        );

        // Colonne TVA
        vatRateColumn.setCellValueFactory(cellData -> {
            Product product = cellData.getValue();
            BigDecimal vatRate = product.getVatRate();
            return new SimpleStringProperty(String.format("%.1f%%", vatRate.doubleValue()));
        });

        // Colonne Marge
        marginColumn.setCellValueFactory(cellData -> {
            Product product = cellData.getValue();
            BigDecimal marginPercentage = product.getMarginPercentage();
            return new SimpleStringProperty(String.format("%.1f%%", marginPercentage.doubleValue()));
        });

        // Colonne Stock
        stockColumn.setCellValueFactory(cellData -> {
            Product product = cellData.getValue();
            Integer currentStock = product.getCurrentStock();
            return new SimpleStringProperty(currentStock.toString());
        });

        // Style pour la colonne stock (rouge si stock faible)
        stockColumn.setCellFactory(column -> new TableCell<Product, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    getStyleClass().removeAll("stock-low", "stock-normal");
                } else {
                    setText(item);
                    Product product = getTableView().getItems().get(getIndex());
                    getStyleClass().removeAll("stock-low", "stock-normal");
                    getStyleClass().add(product.isLowStock() ? "stock-low" : "stock-normal");
                }
            }
        });

        // Colonne Stock Minimum
        stockMinColumn.setCellValueFactory(cellData -> {
            Product product = cellData.getValue();
            Integer minStockLevel = product.getMinStockLevel();
            return new SimpleStringProperty(minStockLevel.toString());
        });

        // Colonne Statut
        statusColumn.setCellValueFactory(cellData -> {
            boolean isActive = cellData.getValue().getIsActive();
            return new SimpleStringProperty(isActive ? "Actif" : "Inactif");
        });

        // Style pour la colonne statut
        statusColumn.setCellFactory(column -> new TableCell<Product, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    getStyleClass().removeAll("status-active", "status-inactive");
                } else {
                    setText(item);
                    getStyleClass().removeAll("status-active", "status-inactive");
                    getStyleClass().add(item.equals("Actif") ? "status-active" : "status-inactive");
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

        // Colonne Actions
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button editButton = createActionButton("mdi2p-pencil", "#0077B6", "Modifier");
            private final Button toggleButton = createActionButton("mdi2p-power", "#F59E0B", "Activer/Désactiver");
            private final Button deleteButton = createActionButton("mdi2d-delete", "#D62828", "Supprimer");
            private final HBox actionBox = new HBox(6, editButton, toggleButton, deleteButton);

            {
                actionBox.setAlignment(Pos.CENTER);

                editButton.setOnAction(event -> {
                    Product product = getTableView().getItems().get(getIndex());
                    handleEditProduct(product);
                });

                toggleButton.setOnAction(event -> {
                    Product product = getTableView().getItems().get(getIndex());
                    handleToggleProductStatus(product);
                });

                deleteButton.setOnAction(event -> {
                    Product product = getTableView().getItems().get(getIndex());
                    handleDeleteProduct(product);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    // Mettre à jour l'icône du bouton toggle selon le statut
                    Product product = getTableView().getItems().get(getIndex());
                    FontIcon toggleIcon = (FontIcon) toggleButton.getGraphic();
                    if (product.getIsActive()) {
                        toggleIcon.setIconLiteral("mdi2p-pause");
                        toggleIcon.setIconColor(javafx.scene.paint.Paint.valueOf("#F59E0B"));
                        toggleButton.setTooltip(new Tooltip("Désactiver"));
                    } else {
                        toggleIcon.setIconLiteral("mdi2p-play");
                        toggleIcon.setIconColor(javafx.scene.paint.Paint.valueOf("#10B981"));
                        toggleButton.setTooltip(new Tooltip("Activer"));
                    }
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
        productsList = FXCollections.observableArrayList();
        filteredData = new FilteredList<>(productsList, p -> true);

        sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(productsTable.comparatorProperty());

        searchField.textProperty().addListener((observable, oldValue, newValue) -> {
            filteredData.setPredicate(product -> {
                if (newValue == null || newValue.trim().isEmpty()) {
                    return true;
                }

                String lowerCaseFilter = newValue.toLowerCase();

                // Recherche dans le nom
                if (product.getName().toLowerCase().contains(lowerCaseFilter)) {
                    return true;
                }

                // Recherche dans le code-barres
                if (product.getCodeBarre().toLowerCase().contains(lowerCaseFilter)) {
                    return true;
                }

                // Recherche dans la description
                if (product.getDescription() != null &&
                    product.getDescription().toLowerCase().contains(lowerCaseFilter)) {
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
        });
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
            productsTable.setItems(FXCollections.observableArrayList());
        } else {
            ObservableList<Product> pageData = FXCollections.observableArrayList();
            for (int i = fromIndex; i < toIndex; i++) {
                pageData.add(sortedData.get(i));
            }

            productsTable.setItems(pageData);
            productsTable.refresh();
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
     * Charge les produits depuis la base de données
     */
    private void loadProducts() {
        try {
            statusLabel.setText("Chargement...");
            List<Product> products = productService.getAllProducts();
            productsList.setAll(products);
            updatePagination();
            updateStats();
            statusLabel.setText("Données chargées");
            log.info("Produits chargés: {}", products.size());
        } catch (Exception e) {
            log.error("Erreur lors du chargement des produits", e);
            DialogUtils.showError("Erreur de chargement", "Impossible de charger les produits: " + e.getMessage());
            statusLabel.setText("Erreur de chargement");
        }
    }

    /**
     * Met à jour les statistiques
     */
    private void updateStats() {
        int total = filteredData.size();
        long activeCount = filteredData.stream().mapToLong(p -> p.getIsActive() ? 1 : 0).sum();
        long lowStockCount = filteredData.stream().mapToLong(p -> p.isLowStock() ? 1 : 0).sum();

        // Calculer la valeur totale du stock (prix de vente × quantité en stock)
        double totalValue = filteredData.stream()
            .mapToDouble(p -> p.getSellingPrice().multiply(BigDecimal.valueOf(p.getCurrentStock())).doubleValue())
            .sum();

        // Mettre à jour les cartes de statistiques
        totalProductsLabel.setText(String.valueOf(total));
        activeProductsLabel.setText(String.valueOf(activeCount));
        lowStockProductsLabel.setText(String.valueOf(lowStockCount));
        totalValueLabel.setText(CURRENCY_FORMATTER.format(totalValue));

        // Mettre à jour les labels du footer
        totalLabel.setText(String.format("Total: %d produit%s", total, total > 1 ? "s" : ""));
        filteredLabel.setText(String.format("Affichés: %d", productsTable.getItems().size()));
    }

    /**
     * Gère l'ajout d'un nouveau produit
     */
    @FXML
    private void handleAddProduct() {
        log.info("Ouverture du dialogue d'ajout de produit");
        createProductDialog(null);
    }

    /**
     * Gère la modification d'un produit
     */
    private void handleEditProduct(Product product) {
        log.info("Ouverture du dialogue d'édition pour: {}", product.getName());
        createProductDialog(product);
    }

    /**
     * Crée et affiche le dialogue de produit (ajout ou édition)
     */
    private void createProductDialog(Product productToEdit) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/product-dialog.fxml"));
            VBox dialogContent = loader.load();

            // DEBUG: Afficher la structure complète FXML
            System.out.println("=== DEBUG STRUCTURE FXML COMPLÈTE ===");
            debugFXMLStructure(dialogContent, 0);
            System.out.println("=== FIN DEBUG STRUCTURE ===");

            // Récupération des composants FXML avec lookup CSS
            System.out.println("=== DEBUG LOOKUP COMPONENTS ===");

            // Test 1: Lookup direct
            System.out.println(">>> Test 1: Lookup direct depuis dialogContent");
            TextField codeBarreFieldTest1 = (TextField) dialogContent.lookup("#codeBarreField");
            System.out.println("codeBarreField: " + (codeBarreFieldTest1 != null ? "OK" : "NULL"));

            // Test 2: Chercher le ScrollPane et faire lookup depuis lui
            System.out.println(">>> Test 2: Lookup depuis ScrollPane");
            ScrollPane scrollPane = (ScrollPane) dialogContent.lookup("ScrollPane");
            System.out.println("ScrollPane trouvé: " + (scrollPane != null ? "OK" : "NULL"));
            TextField codeBarreFieldTest2 = null;
            if (scrollPane != null) {
                Node scrollContent = scrollPane.getContent();
                System.out.println("ScrollPane content: " + (scrollContent != null ? scrollContent.getClass().getSimpleName() : "NULL"));
                if (scrollContent != null) {
                    codeBarreFieldTest2 = (TextField) scrollContent.lookup("#codeBarreField");
                    System.out.println("codeBarreField depuis ScrollPane content: " + (codeBarreFieldTest2 != null ? "OK" : "NULL"));
                }
            }

            // Test 3: Lookup récursif custom
            System.out.println(">>> Test 3: Lookup récursif custom");
            TextField codeBarreFieldTest3 = (TextField) findNodeById(dialogContent, "codeBarreField");
            System.out.println("codeBarreField avec findNodeById: " + (codeBarreFieldTest3 != null ? "OK" : "NULL"));

            // Déclarer les variables finales pour les composants
            final TextField codeBarreField;
            final TextField nameField;
            final TextArea descriptionField;
            final ComboBox<Segment> segmentComboBox;
            final ComboBox<Supplier> supplierComboBox;
            final TextField purchasePriceField;
            final TextField sellingPriceField;
            final TextField vatRateField;
            final TextField minStockLevelField;
            final CheckBox activeCheckBox;

            // Déterminer quelle méthode de lookup utiliser
            if (codeBarreFieldTest3 != null) {
                System.out.println(">>> Utilisation du lookup récursif");
                codeBarreField = codeBarreFieldTest3;
                nameField = (TextField) findNodeById(dialogContent, "nameField");
                descriptionField = (TextArea) findNodeById(dialogContent, "descriptionField");
                segmentComboBox = (ComboBox<Segment>) findNodeById(dialogContent, "segmentComboBox");
                supplierComboBox = (ComboBox<Supplier>) findNodeById(dialogContent, "supplierComboBox");
                purchasePriceField = (TextField) findNodeById(dialogContent, "purchasePriceField");
                sellingPriceField = (TextField) findNodeById(dialogContent, "sellingPriceField");
                vatRateField = (TextField) findNodeById(dialogContent, "vatRateField");
                minStockLevelField = (TextField) findNodeById(dialogContent, "minStockLevelField");
                activeCheckBox = (CheckBox) findNodeById(dialogContent, "activeCheckBox");
            } else if (codeBarreFieldTest2 != null && scrollPane != null && scrollPane.getContent() != null) {
                System.out.println(">>> Utilisation du lookup depuis ScrollPane content");
                Node content = scrollPane.getContent();
                codeBarreField = codeBarreFieldTest2;
                nameField = (TextField) content.lookup("#nameField");
                descriptionField = (TextArea) content.lookup("#descriptionField");
                segmentComboBox = (ComboBox<Segment>) content.lookup("#segmentComboBox");
                supplierComboBox = (ComboBox<Supplier>) content.lookup("#supplierComboBox");
                purchasePriceField = (TextField) content.lookup("#purchasePriceField");
                sellingPriceField = (TextField) content.lookup("#sellingPriceField");
                vatRateField = (TextField) content.lookup("#vatRateField");
                minStockLevelField = (TextField) content.lookup("#minStockLevelField");
                activeCheckBox = (CheckBox) content.lookup("#activeCheckBox");
            } else {
                System.out.println(">>> Utilisation du lookup direct (fallback)");
                codeBarreField = codeBarreFieldTest1;
                nameField = (TextField) dialogContent.lookup("#nameField");
                descriptionField = (TextArea) dialogContent.lookup("#descriptionField");
                segmentComboBox = (ComboBox<Segment>) dialogContent.lookup("#segmentComboBox");
                supplierComboBox = (ComboBox<Supplier>) dialogContent.lookup("#supplierComboBox");
                purchasePriceField = (TextField) dialogContent.lookup("#purchasePriceField");
                sellingPriceField = (TextField) dialogContent.lookup("#sellingPriceField");
                vatRateField = (TextField) dialogContent.lookup("#vatRateField");
                minStockLevelField = (TextField) dialogContent.lookup("#minStockLevelField");
                activeCheckBox = (CheckBox) dialogContent.lookup("#activeCheckBox");
            }

            System.out.println("=== RÉSULTAT FINAL ===");
            System.out.println("codeBarreField: " + (codeBarreField != null ? "OK" : "NULL"));
            System.out.println("nameField: " + (nameField != null ? "OK" : "NULL"));
            System.out.println("descriptionField: " + (descriptionField != null ? "OK" : "NULL"));
            System.out.println("segmentComboBox: " + (segmentComboBox != null ? "OK" : "NULL"));
            System.out.println("supplierComboBox: " + (supplierComboBox != null ? "OK" : "NULL"));
            System.out.println("purchasePriceField: " + (purchasePriceField != null ? "OK" : "NULL"));
            System.out.println("sellingPriceField: " + (sellingPriceField != null ? "OK" : "NULL"));
            System.out.println("vatRateField: " + (vatRateField != null ? "OK" : "NULL"));
            System.out.println("minStockLevelField: " + (minStockLevelField != null ? "OK" : "NULL"));
            System.out.println("activeCheckBox: " + (activeCheckBox != null ? "OK" : "NULL"));

            // Vérifier si au moins un composant critique est null
            if (segmentComboBox == null || supplierComboBox == null) {
                System.err.println("ERREUR: ComboBox critiques sont null !");
                DialogUtils.showError("Erreur de chargement", "Impossible de charger le dialogue produit. Vérifiez le fichier FXML.");
                return;
            }

            // Labels pour les calculs - utiliser la même méthode de lookup que les autres composants
            final Label marginLabel;
            final Label marginPercentageLabel;
            final Label priceWithVatLabel;

            if (codeBarreFieldTest3 != null) {
                // Utiliser le lookup récursif
                marginLabel = (Label) findNodeById(dialogContent, "marginLabel");
                marginPercentageLabel = (Label) findNodeById(dialogContent, "marginPercentageLabel");
                priceWithVatLabel = (Label) findNodeById(dialogContent, "priceWithVatLabel");
            } else if (codeBarreFieldTest2 != null && scrollPane != null && scrollPane.getContent() != null) {
                // Utiliser le lookup depuis ScrollPane content
                Node content = scrollPane.getContent();
                marginLabel = (Label) content.lookup("#marginLabel");
                marginPercentageLabel = (Label) content.lookup("#marginPercentageLabel");
                priceWithVatLabel = (Label) content.lookup("#priceWithVatLabel");
            } else {
                // Utiliser le lookup direct (fallback)
                marginLabel = (Label) dialogContent.lookup("#marginLabel");
                marginPercentageLabel = (Label) dialogContent.lookup("#marginPercentageLabel");
                priceWithVatLabel = (Label) dialogContent.lookup("#priceWithVatLabel");
            }

            System.out.println("=== RÉSULTAT LOOKUP LABELS CALCULS ===");
            System.out.println("marginLabel: " + (marginLabel != null ? "OK" : "NULL"));
            System.out.println("marginPercentageLabel: " + (marginPercentageLabel != null ? "OK" : "NULL"));
            System.out.println("priceWithVatLabel: " + (priceWithVatLabel != null ? "OK" : "NULL"));

            // Container d'erreur
            HBox errorContainer = (HBox) dialogContent.lookup("#errorContainer");
            Label errorLabel = (Label) dialogContent.lookup("#errorLabel");

            // Boutons
            Button cancelButton = (Button) dialogContent.lookup("#cancelButton");
            Button saveButton = (Button) dialogContent.lookup("#saveButton");

            // Titre du dialogue
            Label dialogTitle = (Label) dialogContent.lookup("#dialogTitle");
            Label dialogSubtitle = (Label) dialogContent.lookup("#dialogSubtitle");

            // Charger les segments et fournisseurs
            populateComboBoxes(segmentComboBox, supplierComboBox);

            // Configuration du mode (ajout ou édition)
            boolean isEditMode = (productToEdit != null);
            if (isEditMode) {
                dialogTitle.setText("Modifier le Produit");
                dialogSubtitle.setText("Modifiez les informations du produit");
                // Changer le texte du Label dans le graphic du bouton
                HBox saveButtonGraphic = (HBox) saveButton.getGraphic();
                if (saveButtonGraphic != null && saveButtonGraphic.getChildren().size() > 1) {
                    Label saveButtonLabel = (Label) saveButtonGraphic.getChildren().get(1);
                    saveButtonLabel.setText("Mettre à jour");
                }
                fillProductData(productToEdit, codeBarreField, nameField, descriptionField,
                               segmentComboBox, supplierComboBox, purchasePriceField,
                               sellingPriceField, vatRateField, minStockLevelField, activeCheckBox);
            } else {
                dialogTitle.setText("Ajouter un Produit");
                dialogSubtitle.setText("Saisissez les informations du produit");
                // Le texte "Enregistrer" est déjà défini dans le FXML, pas besoin de le redéfinir
            }

            // Configuration des calculs en temps réel - seulement si les labels sont trouvés
            if (marginLabel != null && marginPercentageLabel != null && priceWithVatLabel != null) {
                System.out.println(">>> Configuration des calculs en temps réel");
                setupRealTimeCalculations(purchasePriceField, sellingPriceField, vatRateField,
                                        marginLabel, marginPercentageLabel, priceWithVatLabel);
            } else {
                System.err.println("ERREUR: Labels de calculs non trouvés - calculs automatiques désactivés");
                System.err.println("marginLabel: " + (marginLabel != null ? "OK" : "NULL"));
                System.err.println("marginPercentageLabel: " + (marginPercentageLabel != null ? "OK" : "NULL"));
                System.err.println("priceWithVatLabel: " + (priceWithVatLabel != null ? "OK" : "NULL"));
            }

            // Validation en temps réel
            setupFieldValidation(codeBarreField, nameField, segmentComboBox, supplierComboBox,
                               purchasePriceField, sellingPriceField, vatRateField, minStockLevelField,
                               errorContainer, errorLabel, saveButton);

            // Créer le dialogue
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle(isEditMode ? "Modifier le Produit" : "Ajouter un Produit");
            dialog.getDialogPane().setContent(dialogContent);

            // Ajouter les types de boutons
            ButtonType cancelButtonType = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
            ButtonType saveButtonType = new ButtonType(isEditMode ? "Mettre à jour" : "Enregistrer", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(cancelButtonType, saveButtonType);

            // Masquer les boutons par défaut et utiliser les nôtres
            dialog.getDialogPane().lookupButton(cancelButtonType).setVisible(false);
            dialog.getDialogPane().lookupButton(saveButtonType).setVisible(false);

            // Gestion des boutons personnalisés
            cancelButton.setOnAction(e -> dialog.setResult(cancelButtonType));
            saveButton.setOnAction(e -> {
                if (validateForm(codeBarreField, nameField, segmentComboBox, supplierComboBox,
                               purchasePriceField, sellingPriceField, vatRateField, minStockLevelField,
                               errorContainer, errorLabel, isEditMode, productToEdit)) {
                    dialog.setResult(saveButtonType);
                }
            });

            // Appliquer les styles CSS
            dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/oussama/pararx/css/admin-styles.css").toExternalForm());
            dialog.getDialogPane().getStyleClass().add("dialog-pane");

            // Afficher le dialogue et traiter le résultat
            Optional<ButtonType> result = dialog.showAndWait();
            if (result.isPresent() && result.get().getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                saveProduct(isEditMode, productToEdit, codeBarreField, nameField, descriptionField,
                          segmentComboBox, supplierComboBox, purchasePriceField, sellingPriceField,
                          vatRateField, minStockLevelField, activeCheckBox);
            }

        } catch (Exception e) {
            log.error("Erreur lors de l'ouverture du dialogue produit", e);
            DialogUtils.showError("Erreur", "Impossible d'ouvrir le dialogue: " + e.getMessage());
        }
    }

    /**
     * Remplit les ComboBox avec les segments et fournisseurs
     */
    private void populateComboBoxes(ComboBox<Segment> segmentComboBox, ComboBox<Supplier> supplierComboBox) {
        try {
            log.info("=== DÉBUT populateComboBoxes ===");
            System.out.println("=== DÉBUT populateComboBoxes ===");

            // Charger les segments actifs
            log.info("Chargement des segments...");
            System.out.println("Chargement des segments...");
            List<Segment> segments = segmentService.getAllActiveSegments();
            log.info("Segments chargés: {}", segments.size());
            System.out.println("Segments chargés: " + segments.size());

            // Si aucun segment, créer des segments de test
            if (segments.isEmpty()) {
                log.warn("Aucun segment trouvé - création de segments de test");
                System.out.println("Aucun segment trouvé - création de segments de test");
                try {
                    String currentUser = userSession.getCurrentUserFullName();
                    segmentService.createSegment("Médicaments", "Médicaments et produits pharmaceutiques", currentUser);
                    segmentService.createSegment("Parapharmacie", "Produits de parapharmacie et cosmétiques", currentUser);
                    segmentService.createSegment("Matériel médical", "Matériel et équipements médicaux", currentUser);
                    segments = segmentService.getAllActiveSegments();
                    log.info("Segments de test créés: {}", segments.size());
                    System.out.println("Segments de test créés: " + segments.size());
                } catch (Exception ex) {
                    log.error("Erreur lors de la création des segments de test", ex);
                    System.out.println("Erreur création segments: " + ex.getMessage());
                }
            }

            segmentComboBox.setItems(FXCollections.observableArrayList(segments));
            segmentComboBox.setConverter(new StringConverter<Segment>() {
                @Override
                public String toString(Segment segment) {
                    return segment != null ? segment.getName() : "";
                }

                @Override
                public Segment fromString(String string) {
                    return segmentComboBox.getItems().stream()
                        .filter(segment -> segment.getName().equals(string))
                        .findFirst().orElse(null);
                }
            });

            // Charger les fournisseurs actifs
            log.info("Chargement des fournisseurs...");
            System.out.println("Chargement des fournisseurs...");
            List<Supplier> suppliers = supplierService.getAllActiveSuppliers();
            log.info("Fournisseurs chargés: {}", suppliers.size());
            System.out.println("Fournisseurs chargés: " + suppliers.size());

            // Si aucun fournisseur, créer des fournisseurs de test
            if (suppliers.isEmpty()) {
                log.warn("Aucun fournisseur trouvé - création de fournisseurs de test");
                System.out.println("Aucun fournisseur trouvé - création de fournisseurs de test");
                try {
                    String currentUser = userSession.getCurrentUserFullName();
                    supplierService.createSupplier("Laboratoire ABC", "01 23 45 67 89", "123 Rue de la Santé, 75001 Paris", currentUser);
                    supplierService.createSupplier("Pharma Distribution", "01 98 76 54 32", "456 Avenue Médicale, 69000 Lyon", currentUser);
                    supplierService.createSupplier("Médical Supplies Co", "04 12 34 56 78", "789 Boulevard de la Pharmacie, 13000 Marseille", currentUser);
                    suppliers = supplierService.getAllActiveSuppliers();
                    log.info("Fournisseurs de test créés: {}", suppliers.size());
                    System.out.println("Fournisseurs de test créés: " + suppliers.size());
                } catch (Exception ex) {
                    log.error("Erreur lors de la création des fournisseurs de test", ex);
                    System.out.println("Erreur création fournisseurs: " + ex.getMessage());
                }
            }

            supplierComboBox.setItems(FXCollections.observableArrayList(suppliers));
            supplierComboBox.setConverter(new StringConverter<Supplier>() {
                @Override
                public String toString(Supplier supplier) {
                    return supplier != null ? supplier.getName() : "";
                }

                @Override
                public Supplier fromString(String string) {
                    return supplierComboBox.getItems().stream()
                        .filter(supplier -> supplier.getName().equals(string))
                        .findFirst().orElse(null);
                }
            });

            log.info("=== FIN populateComboBoxes - SUCCÈS ===");
            System.out.println("=== FIN populateComboBoxes - SUCCÈS ===");

        } catch (Exception e) {
            log.error("Erreur lors du chargement des données pour les ComboBox", e);
            System.out.println("ERREUR ComboBox: " + e.getMessage());
            e.printStackTrace();
            DialogUtils.showError("Erreur", "Impossible de charger les segments et fournisseurs: " + e.getMessage());
        }
    }

    /**
     * Remplit les champs avec les données du produit à modifier
     */
    private void fillProductData(Product product, TextField codeBarreField, TextField nameField,
                               TextArea descriptionField, ComboBox<Segment> segmentComboBox,
                               ComboBox<Supplier> supplierComboBox, TextField purchasePriceField,
                               TextField sellingPriceField, TextField vatRateField,
                               TextField minStockLevelField, CheckBox activeCheckBox) {

        codeBarreField.setText(product.getCodeBarre());
        nameField.setText(product.getName());
        descriptionField.setText(product.getDescription());

        // Sélectionner le segment
        segmentComboBox.setValue(product.getSegment());

        // Sélectionner le fournisseur
        supplierComboBox.setValue(product.getSupplier());

        purchasePriceField.setText(product.getPurchasePrice().toString());
        sellingPriceField.setText(product.getSellingPrice().toString());
        vatRateField.setText(product.getVatRate().toString());
        minStockLevelField.setText(product.getMinStockLevel().toString());
        activeCheckBox.setSelected(product.getIsActive());
    }

    /**
     * Configure les calculs en temps réel
     */
    private void setupRealTimeCalculations(TextField purchasePriceField, TextField sellingPriceField,
                                         TextField vatRateField, Label marginLabel,
                                         Label marginPercentageLabel, Label priceWithVatLabel) {

        Runnable updateCalculations = () -> {
            try {
                BigDecimal purchasePrice = parseDecimal(purchasePriceField.getText());
                BigDecimal sellingPrice = parseDecimal(sellingPriceField.getText());
                BigDecimal vatRate = parseDecimal(vatRateField.getText());

                if (purchasePrice != null && sellingPrice != null) {
                    // Calcul de la marge
                    BigDecimal margin = sellingPrice.subtract(purchasePrice);
                    marginLabel.setText(CURRENCY_FORMATTER.format(margin));

                    // Calcul du pourcentage de marge
                    if (purchasePrice.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal marginPercentage = margin.divide(purchasePrice, 4, BigDecimal.ROUND_HALF_UP)
                                                           .multiply(BigDecimal.valueOf(100));
                        marginPercentageLabel.setText(String.format("%.1f%%", marginPercentage.doubleValue()));
                    } else {
                        marginPercentageLabel.setText("0.0%");
                    }
                }

                if (sellingPrice != null && vatRate != null) {
                    // Calcul du prix TTC
                    BigDecimal vatMultiplier = BigDecimal.ONE.add(vatRate.divide(BigDecimal.valueOf(100), 4, BigDecimal.ROUND_HALF_UP));
                    BigDecimal priceWithVat = sellingPrice.multiply(vatMultiplier);
                    priceWithVatLabel.setText(CURRENCY_FORMATTER.format(priceWithVat));
                }

            } catch (Exception e) {
                // Ignorer les erreurs de calcul lors de la saisie
            }
        };

        // Ajouter les listeners
        purchasePriceField.textProperty().addListener((obs, old, newVal) -> updateCalculations.run());
        sellingPriceField.textProperty().addListener((obs, old, newVal) -> updateCalculations.run());
        vatRateField.textProperty().addListener((obs, old, newVal) -> updateCalculations.run());

        // Calcul initial
        updateCalculations.run();
    }

    /**
     * Configure la validation en temps réel
     */
    private void setupFieldValidation(TextField codeBarreField, TextField nameField,
                                    ComboBox<Segment> segmentComboBox, ComboBox<Supplier> supplierComboBox,
                                    TextField purchasePriceField, TextField sellingPriceField,
                                    TextField vatRateField, TextField minStockLevelField,
                                    HBox errorContainer, Label errorLabel, Button saveButton) {

        Runnable validateFields = () -> {
            boolean isValid = true;
            StringBuilder errors = new StringBuilder();

            // Validation des champs obligatoires
            if (codeBarreField.getText().trim().isEmpty()) {
                isValid = false;
                errors.append("Le code-barres est obligatoire. ");
            }

            if (nameField.getText().trim().isEmpty()) {
                isValid = false;
                errors.append("Le nom du produit est obligatoire. ");
            }

            if (segmentComboBox.getValue() == null) {
                isValid = false;
                errors.append("Le segment est obligatoire. ");
            }

            if (supplierComboBox.getValue() == null) {
                isValid = false;
                errors.append("Le fournisseur est obligatoire. ");
            }

            // Validation des prix
            if (parseDecimal(purchasePriceField.getText()) == null) {
                isValid = false;
                errors.append("Le prix d'achat doit être un nombre valide. ");
            }

            if (parseDecimal(sellingPriceField.getText()) == null) {
                isValid = false;
                errors.append("Le prix de vente doit être un nombre valide. ");
            }

            if (parseDecimal(vatRateField.getText()) == null) {
                isValid = false;
                errors.append("Le taux de TVA doit être un nombre valide. ");
            }

            if (parseInteger(minStockLevelField.getText()) == null) {
                isValid = false;
                errors.append("Le stock minimum doit être un nombre entier. ");
            }

            // Afficher/masquer les erreurs
            if (isValid) {
                errorContainer.setVisible(false);
                errorContainer.setManaged(false);
            } else {
                errorLabel.setText(errors.toString().trim());
                errorContainer.setVisible(true);
                errorContainer.setManaged(true);
            }

            saveButton.setDisable(!isValid);
        };

        // Ajouter les listeners
        codeBarreField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
        nameField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
        segmentComboBox.valueProperty().addListener((obs, old, newVal) -> validateFields.run());
        supplierComboBox.valueProperty().addListener((obs, old, newVal) -> validateFields.run());
        purchasePriceField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
        sellingPriceField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
        vatRateField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
        minStockLevelField.textProperty().addListener((obs, old, newVal) -> validateFields.run());

        // Validation initiale
        validateFields.run();
    }

    /**
     * Valide le formulaire avant la sauvegarde
     */
    private boolean validateForm(TextField codeBarreField, TextField nameField,
                               ComboBox<Segment> segmentComboBox, ComboBox<Supplier> supplierComboBox,
                               TextField purchasePriceField, TextField sellingPriceField,
                               TextField vatRateField, TextField minStockLevelField,
                               HBox errorContainer, Label errorLabel, boolean isEditMode, Product productToEdit) {

        StringBuilder errors = new StringBuilder();
        boolean isValid = true;

        try {
            // Vérifier l'unicité du code-barres
            String codeBarre = codeBarreField.getText().trim();
            if (!codeBarre.isEmpty()) {
                boolean codeBarreExists = productService.existsByCodeBarre(codeBarre);
                if (codeBarreExists && (!isEditMode || !productToEdit.getCodeBarre().equals(codeBarre))) {
                    isValid = false;
                    errors.append("Ce code-barres existe déjà. ");
                }
            }

            // Vérifications métier
            BigDecimal purchasePrice = parseDecimal(purchasePriceField.getText());
            BigDecimal sellingPrice = parseDecimal(sellingPriceField.getText());

            if (purchasePrice != null && sellingPrice != null) {
                if (purchasePrice.compareTo(BigDecimal.ZERO) <= 0) {
                    isValid = false;
                    errors.append("Le prix d'achat doit être positif. ");
                }

                if (sellingPrice.compareTo(BigDecimal.ZERO) <= 0) {
                    isValid = false;
                    errors.append("Le prix de vente doit être positif. ");
                }

                if (sellingPrice.compareTo(purchasePrice) <= 0) {
                    isValid = false;
                    errors.append("Le prix de vente doit être supérieur au prix d'achat. ");
                }
            }

            BigDecimal vatRate = parseDecimal(vatRateField.getText());
            if (vatRate != null && (vatRate.compareTo(BigDecimal.ZERO) < 0 || vatRate.compareTo(BigDecimal.valueOf(100)) > 0)) {
                isValid = false;
                errors.append("Le taux de TVA doit être entre 0 et 100%. ");
            }

            Integer minStock = parseInteger(minStockLevelField.getText());
            if (minStock != null && minStock < 0) {
                isValid = false;
                errors.append("Le stock minimum ne peut pas être négatif. ");
            }

        } catch (Exception e) {
            isValid = false;
            errors.append("Erreur de validation: ").append(e.getMessage());
        }

        if (!isValid) {
            errorLabel.setText(errors.toString().trim());
            errorContainer.setVisible(true);
            errorContainer.setManaged(true);
        }

        return isValid;
    }

    /**
     * Sauvegarde le produit
     */
    private void saveProduct(boolean isEditMode, Product productToEdit, TextField codeBarreField,
                           TextField nameField, TextArea descriptionField, ComboBox<Segment> segmentComboBox,
                           ComboBox<Supplier> supplierComboBox, TextField purchasePriceField,
                           TextField sellingPriceField, TextField vatRateField,
                           TextField minStockLevelField, CheckBox activeCheckBox) {

        try {
            Product product = isEditMode ? productToEdit : new Product();

            // Remplir les données
            product.setCodeBarre(codeBarreField.getText().trim());
            product.setName(nameField.getText().trim());
            product.setDescription(descriptionField.getText().trim());
            product.setSegment(segmentComboBox.getValue());
            product.setSupplier(supplierComboBox.getValue());
            product.setPurchasePrice(parseDecimal(purchasePriceField.getText()));
            product.setSellingPrice(parseDecimal(sellingPriceField.getText()));
            product.setVatRate(parseDecimal(vatRateField.getText()));
            product.setMinStockLevel(parseInteger(minStockLevelField.getText()));
            product.setIsActive(activeCheckBox.isSelected());

            String currentUser = userSession.getCurrentUserFullName();

            Product savedProduct;
            if (isEditMode) {
                savedProduct = productService.updateProduct(
                    product.getId(),
                    product.getCodeBarre(),
                    product.getName(),
                    product.getDescription(),
                    product.getPurchasePrice(),
                    product.getSellingPrice(),
                    product.getVatRate(),
                    product.getMinStockLevel(),
                    product.getSegment().getId(),
                    product.getSupplier().getId(),
                    currentUser
                );
                log.info("Produit modifié: {}", savedProduct.getName());
                DialogUtils.showSuccess("Modification réussie", "Le produit '" + savedProduct.getName() + "' a été modifié avec succès !");
            } else {
                savedProduct = productService.createProduct(
                    product.getCodeBarre(),
                    product.getName(),
                    product.getDescription(),
                    product.getPurchasePrice(),
                    product.getSellingPrice(),
                    product.getVatRate(),
                    product.getMinStockLevel(),
                    product.getSegment().getId(),
                    product.getSupplier().getId(),
                    currentUser
                );
                productsList.add(savedProduct);
                log.info("Produit créé: {}", savedProduct.getName());
                DialogUtils.showSuccess("Création réussie", "Le produit '" + savedProduct.getName() + "' a été créé avec succès !");
            }

            // Recharger les données pour s'assurer de la cohérence
            loadProducts();

        } catch (Exception e) {
            log.error("Erreur lors de la sauvegarde du produit", e);
            DialogUtils.showError("Erreur de sauvegarde", "Une erreur est survenue lors de la sauvegarde : " + e.getMessage());
        }
    }

    /**
     * Parse un BigDecimal depuis une chaîne
     */
    private BigDecimal parseDecimal(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(text.trim().replace(",", "."));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Parse un Integer depuis une chaîne
     */
    private Integer parseInteger(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Gère l'activation/désactivation d'un produit
     */
    private void handleToggleProductStatus(Product product) {
        System.out.println("=== DÉBUT handleToggleProductStatus (CONTRÔLEUR) ===");
        System.out.println("Product reçu - ID: " + product.getId() + ", Nom: " + product.getName() + ", Statut AVANT: " + product.getIsActive());

        String action = product.getIsActive() ? "désactiver" : "activer";
        String message = String.format("Êtes-vous sûr de vouloir %s le produit '%s' ?", action, product.getName());

        if (DialogUtils.showConfirmation("Confirmation", message)) {
            System.out.println(">>> CONFIRMATION ACCEPTÉE - Entrant dans le bloc try");
            try {
                String currentUser = userSession.getCurrentUserFullName();
                System.out.println(">>> Utilisateur qui modifie: " + currentUser);

                Product updatedProduct = productService.toggleProductStatus(product.getId(), currentUser);

                // Mettre à jour l'objet local
                product.setStatus(updatedProduct.getStatus());
                product.setUpdatedAt(updatedProduct.getUpdatedAt());
                product.setUpdatedBy(updatedProduct.getUpdatedBy());

                // Forcer le rafraîchissement complet de la table
                Platform.runLater(() -> {
                    productsTable.refresh();
                    updateTableData();
                });
                updateStats();

                String statusText = updatedProduct.getIsActive() ? "activé" : "désactivé";
                DialogUtils.showSuccess("Statut modifié", "Le produit '" + product.getName() + "' a été " + statusText + " avec succès !");
                log.info("Statut du produit modifié: {} -> {}", product.getName(), updatedProduct.getStatus());
            } catch (Exception e) {
                log.error("Erreur lors de la modification du statut du produit", e);
                DialogUtils.showError("Erreur", "Une erreur est survenue lors de la modification du statut : " + e.getMessage());
            }
        } else {
            System.out.println("Utilisateur a annulé la modification");
        }
    }

    /**
     * Gère la suppression d'un produit
     */
    private void handleDeleteProduct(Product product) {
        log.info("Tentative de suppression du produit: {}", product.getName());

        // Vérifier si le produit peut être supprimé
        if (!productService.canDeleteProduct(product.getId())) {
            DialogUtils.showWarning("Suppression impossible",
                "Ce produit ne peut pas être supprimé car il a des ventes ou mouvements associés. " +
                "Vous pouvez le désactiver à la place.");
            return;
        }

        if (DialogUtils.showDeleteConfirmation(product.getName())) {
            try {
                productService.deleteProduct(product.getId());

                productsList.remove(product);
                refreshPagination();
                updateStats();
                DialogUtils.showSuccess("Suppression réussie", "Le produit '" + product.getName() + "' a été supprimé avec succès.");
                log.info("Produit supprimé: {}", product.getName());
            } catch (IllegalStateException e) {
                DialogUtils.showWarning("Suppression impossible", e.getMessage());
                log.warn("Impossible de supprimer le produit: {}", e.getMessage());
            } catch (Exception e) {
                log.error("Erreur lors de la suppression du produit", e);
                DialogUtils.showError("Erreur de suppression", "Une erreur est survenue lors de la suppression : " + e.getMessage());
            }
        }
    }

    /**
     * Recherche récursive d'un nœud par son ID dans l'arbre FXML
     */
    private Node findNodeById(Parent parent, String id) {
        if (parent.getId() != null && parent.getId().equals(id)) {
            return parent;
        }

        for (Node child : parent.getChildrenUnmodifiable()) {
            if (child.getId() != null && child.getId().equals(id)) {
                return child;
            }

            if (child instanceof Parent) {
                Node found = findNodeById((Parent) child, id);
                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    /**
     * Debug - Affiche la structure complète de l'arbre FXML
     */
    private void debugFXMLStructure(Node node, int depth) {
        String indent = "  ".repeat(depth);
        String nodeInfo = node.getClass().getSimpleName();
        if (node.getId() != null) {
            nodeInfo += " (ID: " + node.getId() + ")";
        }
        System.out.println(indent + nodeInfo);

        // Cas spécial pour ScrollPane - afficher aussi son content
        if (node instanceof ScrollPane) {
            ScrollPane scrollPane = (ScrollPane) node;
            Node content = scrollPane.getContent();
            if (content != null) {
                System.out.println(indent + "  CONTENT:");
                debugFXMLStructure(content, depth + 2);
            } else {
                System.out.println(indent + "  CONTENT: NULL");
            }
        }

        if (node instanceof Parent) {
            Parent parent = (Parent) node;
            for (Node child : parent.getChildrenUnmodifiable()) {
                debugFXMLStructure(child, depth + 1);
            }
        }
    }

    // ===== MÉTHODES DE RAFRAÎCHISSEMENT AUTOMATIQUE DES STOCKS =====

    /**
     * Démarre le rafraîchissement automatique des stocks toutes les 10 secondes
     */
    private void startAutoRefresh() {
        if (stockRefreshExecutor != null && !stockRefreshExecutor.isShutdown()) {
            return; // Déjà démarré
        }

        stockRefreshExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "StockRefreshThread");
            thread.setDaemon(true); // Thread démon pour qu'il s'arrête avec l'application
            return thread;
        });

        stockRefreshExecutor.scheduleAtFixedRate(() -> {
            try {
                refreshStockData();
            } catch (Exception e) {
                log.error("Erreur lors du rafraîchissement automatique des stocks", e);
            }
        }, STOCK_REFRESH_INTERVAL_SECONDS, STOCK_REFRESH_INTERVAL_SECONDS, TimeUnit.SECONDS);

        log.info("✅ Rafraîchissement automatique des stocks démarré (toutes les {} secondes)", STOCK_REFRESH_INTERVAL_SECONDS);
    }

    /**
     * Rafraîchit uniquement les données de stock sans recharger tous les produits
     * Cette méthode est optimisée pour ne charger que les stocks depuis la DB
     */
    private void refreshStockData() {
        try {
            // Charger tous les stocks depuis la base de données
            List<Stock> allStocks = stockService.getAllStocks();

            // Mettre à jour chaque produit avec son stock correspondant
            Platform.runLater(() -> {
                for (Product product : productsList) {
                    Optional<Stock> matchingStock = allStocks.stream()
                        .filter(stock -> stock.getProduct() != null &&
                                stock.getProduct().getId().equals(product.getId()))
                        .findFirst();

                    if (matchingStock.isPresent()) {
                        Stock updatedStock = matchingStock.get();
                        // Mettre à jour uniquement si la quantité a changé
                        if (!product.getCurrentStock().equals(updatedStock.getCurrentQuantity())) {
                            product.setStock(updatedStock);
                            log.debug("Stock mis à jour pour {}: {} -> {}",
                                product.getName(),
                                product.getCurrentStock(),
                                updatedStock.getCurrentQuantity());
                        }
                    }
                }

                // Rafraîchir l'affichage du tableau
                productsTable.refresh();
                updateStats();

                log.debug("🔄 Rafraîchissement automatique des stocks effectué");
            });

        } catch (Exception e) {
            log.error("Erreur lors du rafraîchissement des stocks", e);
        }
    }

    /**
     * Arrête le rafraîchissement automatique des stocks
     * Cette méthode doit être appelée quand on quitte la page Produits
     */
    public void shutdown() {
        if (stockRefreshExecutor != null && !stockRefreshExecutor.isShutdown()) {
            stockRefreshExecutor.shutdown();
            try {
                if (!stockRefreshExecutor.awaitTermination(2, TimeUnit.SECONDS)) {
                    stockRefreshExecutor.shutdownNow();
                }
                log.info("⏸️ Rafraîchissement automatique des stocks arrêté");
            } catch (InterruptedException e) {
                stockRefreshExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}