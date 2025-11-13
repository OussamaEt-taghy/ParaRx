package oussama.pararx.controllers;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Paint;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Segment;
import oussama.pararx.entities.Sale;
import oussama.pararx.entities.SaleItem;
import oussama.pararx.dialogs.CheckoutDialog;
import oussama.pararx.dialogs.CheckoutResult;
import oussama.pararx.repositories.ProductRepository;
import oussama.pararx.repositories.SegmentRepository;
import oussama.pararx.services.ProductService;
import oussama.pararx.services.SaleService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.math.BigDecimal;
import java.net.URL;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
public class PosController implements Initializable {

    // Header Components
    @FXML private Label sellerNameLabel;
    @FXML private Label sessionTimeLabel;
    @FXML private Button logoutButton;

    // Search Components
    @FXML private TextField productSearchField;
    @FXML private ScrollPane categoriesScrollPane;
    @FXML private HBox categoriesContainer;

    // Product Grid
    @FXML private ScrollPane productsScrollPane;
    @FXML private GridPane productsGrid;

    // Cart Components
    @FXML private Label cartItemCountLabel;
    @FXML private ScrollPane cartScrollPane;
    @FXML private VBox cartItemsContainer;
    @FXML private VBox emptyCartPlaceholder;

    // Cart Summary
    @FXML private Label subtotalLabel;
    @FXML private Label taxLabel;
    @FXML private HBox discountRow;
    @FXML private Label discountLabel;
    @FXML private Label totalLabel;

    // Cart Actions
    @FXML private Button discountButton;
    @FXML private Button clearCartButton;
    @FXML private Button checkoutButton;

    // Status Bar
    @FXML private Label statusLabel;
    @FXML private Label dailySalesLabel;
    @FXML private Label totalTransactionsLabel;
    @FXML private Label currentTimeLabel;

    // Services and Repositories
    private final UserSession userSession;
    private final ProductRepository productRepository;
    private final SegmentRepository segmentRepository;
    private final ProductService productService;
    private final SaleService saleService;

    // Data
    private final ObservableList<Product> allProducts = FXCollections.observableArrayList();
    private final ObservableList<Product> filteredProducts = FXCollections.observableArrayList();
    private final ObservableList<Segment> segments = FXCollections.observableArrayList();
    private final Map<Product, Integer> cart = new HashMap<>();
    private Segment selectedCategory = null;

    // Configuration
    private static final int PRODUCTS_PER_ROW = 4;
    private static final BigDecimal TAX_RATE = new BigDecimal("0.20"); // 20% TVA
    private static final NumberFormat CURRENCY_FORMATTER;

    static {
        CURRENCY_FORMATTER = NumberFormat.getCurrencyInstance(new Locale("fr", "MA"));
        if (CURRENCY_FORMATTER instanceof java.text.DecimalFormat) {
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setPositiveSuffix(" DH");
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setNegativeSuffix(" DH");
        }
    }

    // Time updater
    private ScheduledExecutorService timeUpdater;

    // Barcode Scanner Detection (méthode KeyEvent - ne fonctionne pas bien avec Symbol)
    private StringBuilder barcodeBuffer = new StringBuilder();
    private long lastKeyTime = 0;
    private static final long BARCODE_SCAN_THRESHOLD_MS = 200;

    // Timer-based scanner detection (MÉTHODE STANDARD - fonctionne avec tous les scanners)
    private javafx.animation.PauseTransition scannerTimer;
    private long lastTextChangeTime = 0;
    private static final long SCANNER_COMPLETE_DELAY_MS = 150; // Attendre 150ms après le dernier caractère

    public PosController() {
        this.userSession = UserSession.getInstance();
        this.productRepository = new ProductRepository();
        this.segmentRepository = new SegmentRepository();
        this.productService = new ProductService();
        this.saleService = new SaleService();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== INITIALISATION POS CONTROLLER ===");

        setupUserInfo();
        setupTimeUpdater();
        loadInitialData();
        setupEventHandlers();
        updateCartDisplay();
        updateCartButtons();
        updateDailySalesStats();

        statusLabel.setText("Interface POS prête - Sélectionnez des produits");
        log.info("Interface POS initialisée avec succès");
    }

    private void setupUserInfo() {
        userSession.getCurrentUser().ifPresent(user -> {
            sellerNameLabel.setText("Vendeur: " + user.getFirstName() + " " + user.getLastName());

            // Format session time
            LocalDateTime sessionStart = LocalDateTime.now();
            DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm");
            sessionTimeLabel.setText("Session: " + sessionStart.format(timeFormatter));
        });
    }

    private void setupTimeUpdater() {
        timeUpdater = Executors.newSingleThreadScheduledExecutor();
        timeUpdater.scheduleAtFixedRate(() -> {
            Platform.runLater(() -> {
                LocalDateTime now = LocalDateTime.now();
                DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");
                currentTimeLabel.setText(now.format(timeFormatter));
            });
        }, 0, 1, TimeUnit.SECONDS);
    }

    private void loadInitialData() {
        try {
            // Load segments
            List<Segment> segmentList = segmentRepository.findAll();
            segments.clear();
            segments.addAll(segmentList);
            setupCategoryButtons();

            // Load products
            List<Product> productList = productRepository.findAll();
            allProducts.clear();
            allProducts.addAll(productList);
            filteredProducts.clear();
            filteredProducts.addAll(allProducts);
            updateProductGrid();

            log.info("Données initiales chargées: {} segments, {} produits", segments.size(), allProducts.size());
        } catch (Exception e) {
            log.error("Erreur lors du chargement des données initiales", e);
            statusLabel.setText("Erreur lors du chargement des données");
        }
    }

    private void setupCategoryButtons() {
        categoriesContainer.getChildren().clear();

        // "Tous" button
        Button allButton = createCategoryButton("Tous", null, true);
        categoriesContainer.getChildren().add(allButton);

        // Category buttons
        for (Segment segment : segments) {
            Button categoryButton = createCategoryButton(segment.getName(), segment, false);
            categoriesContainer.getChildren().add(categoryButton);
        }
    }

    private Button createCategoryButton(String name, Segment segment, boolean active) {
        Button button = new Button(name);
        button.getStyleClass().add("pos-category-btn");
        if (active) {
            button.getStyleClass().add("active");
        }

        button.setOnAction(e -> {
            // Remove active class from all buttons
            categoriesContainer.getChildren().forEach(node ->
                node.getStyleClass().remove("active"));

            // Add active class to clicked button
            button.getStyleClass().add("active");

            // Update selected category
            selectedCategory = segment;
            filterProducts();
        });

        return button;
    }

    private void setupEventHandlers() {
        System.out.println("[SETUP] Configuration TIMER-BASED scanner detection (methode standard)");

        // Initialiser le timer pour la détection du scan
        scannerTimer = new javafx.animation.PauseTransition(javafx.util.Duration.millis(SCANNER_COMPLETE_DELAY_MS));
        scannerTimer.setOnFinished(event -> {
            // Le timer a expiré = plus de changement de texte depuis 150ms
            String scannedText = productSearchField.getText().trim();
            System.out.println("[TIMER_EXPIRED] Scan termine, texte final: '" + scannedText + "', longueur: " + scannedText.length());

            if (scannedText.length() >= 8) {
                // C'est probablement un scan de code-barres
                System.out.println("[SCANNER_DETECTED] Code-barres detecte: '" + scannedText + "'");
                processScannedBarcode(scannedText);
                // Vider le champ après traitement
                Platform.runLater(() -> productSearchField.clear());
            } else {
                // Trop court, c'est probablement une saisie manuelle
                System.out.println("[MANUAL_INPUT] Saisie manuelle detectee (< 8 caracteres)");
            }
        });

        // Écouter les changements de texte
        productSearchField.textProperty().addListener((observable, oldValue, newValue) -> {
            long currentTime = System.currentTimeMillis();
            long timeSinceLastChange = currentTime - lastTextChangeTime;

            System.out.println("[TEXT_CHANGE] '" + oldValue + "' -> '" + newValue + "' (delai: " + timeSinceLastChange + "ms)");

            // Redémarrer le timer à chaque changement
            scannerTimer.playFromStart();
            lastTextChangeTime = currentTime;
        });

        // Désactiver la recherche automatique sur KeyReleased pour éviter les conflits
        productSearchField.setOnKeyReleased(event -> {
            // Ne rien faire - le timer s'en occupe
        });

        System.out.println("[SETUP] Timer-based scanner detection configure avec succes (delai: " + SCANNER_COMPLETE_DELAY_MS + "ms)");
    }

    /**
     * Détecte automatiquement le scan de code-barres du pistolet Symbol
     * Les scanners USB envoient les caractères très rapidement (< 100ms entre chaque)
     */
    private void handleBarcodeScan(KeyEvent event) {
        long currentTime = System.currentTimeMillis();
        long timeSinceLastKey = currentTime - lastKeyTime;

        // LOG DÉTAILLÉ: Chaque touche pressée
        System.out.println("[KEY] PRESSED - Code: " + event.getCode() +
            ", Char: '" + event.getCharacter() +
            "', Text: '" + event.getText() +
            "', TimeSinceLastKey: " + timeSinceLastKey + "ms" +
            ", BufferSize: " + barcodeBuffer.length());

        // Si ENTER est pressé, c'est la fin du scan
        if (event.getCode() == javafx.scene.input.KeyCode.ENTER) {
            System.out.println("[ENTER] Detecte - Buffer: '" + barcodeBuffer.toString() +
                "', Length: " + barcodeBuffer.length() +
                ", TimeSinceLastKey: " + timeSinceLastKey + "ms");

            if (barcodeBuffer.length() > 0 && timeSinceLastKey < BARCODE_SCAN_THRESHOLD_MS) {
                // C'est un scan de code-barres !
                String barcode = barcodeBuffer.toString().trim();
                System.out.println("[SCAN] CODE-BARRES SCANNE: '" + barcode + "'");

                // Traiter le scan
                processScannedBarcode(barcode);

                // Réinitialiser le buffer
                barcodeBuffer.setLength(0);

                // Empêcher la propagation de l'événement
                event.consume();
                return;
            } else {
                System.out.println("[WARN] ENTER ignore - Buffer trop court ou delai trop long. Buffer: '" +
                    barcodeBuffer.toString() + "', TimeSinceLastKey: " + timeSinceLastKey + "ms");
            }
            // Réinitialiser si c'est un ENTER normal
            barcodeBuffer.setLength(0);
        }
        // Si les caractères arrivent rapidement, c'est probablement un scan
        else if (timeSinceLastKey < BARCODE_SCAN_THRESHOLD_MS || barcodeBuffer.length() == 0) {
            // Ajouter le caractère au buffer
            String character = event.getCharacter();
            if (character != null && !character.isEmpty() && !character.equals("\r") && !character.equals("\n")) {
                barcodeBuffer.append(character);
                System.out.println("[ADD] Caractere ajoute: '" + character + "', Buffer actuel: '" + barcodeBuffer.toString() + "'");
            } else {
                System.out.println("[WARN] Caractere ignore (null/empty/newline)");
            }
        }
        // Sinon, c'est une saisie manuelle, réinitialiser le buffer
        else {
            System.out.println("[RESET] Buffer reinitialise (saisie manuelle lente)");
            barcodeBuffer.setLength(0);
            String character = event.getCharacter();
            if (character != null && !character.isEmpty() && !character.equals("\r") && !character.equals("\n")) {
                barcodeBuffer.append(character);
                System.out.println("[ADD] Nouveau buffer: '" + barcodeBuffer.toString() + "'");
            }
        }

        lastKeyTime = currentTime;
    }

    /**
     * Traite le code-barres scanné par le pistolet Symbol
     */
    private void processScannedBarcode(String barcode) {
        System.out.println("[PROCESS] processScannedBarcode() appele avec barcode: '" + barcode + "'");
        Platform.runLater(() -> {
            try {
                System.out.println("[PROCESS] Debut du traitement dans Platform.runLater()");

                // Log de tous les codes-barres disponibles
                System.out.println("[SEARCH] Recherche du produit avec code-barres: '" + barcode + "'");
                System.out.println("[SEARCH] Total de produits en memoire: " + allProducts.size());

                // Afficher les 5 premiers codes-barres pour debug
                System.out.println("[DEBUG] Premiers produits en base:");
                allProducts.stream()
                    .limit(5)
                    .forEach(p -> System.out.println("   - Produit: " + p.getName() + ", Code-barres: '" + p.getCodeBarre() + "'"));

                // Chercher le produit par code-barres
                System.out.println("[SEARCH] Recherche du produit avec equals()...");
                Optional<Product> productOpt = allProducts.stream()
                    .filter(p -> p.getCodeBarre() != null && p.getCodeBarre().equals(barcode))
                    .findFirst();

                if (productOpt.isPresent()) {
                    Product product = productOpt.get();
                    System.out.println("[SUCCESS] Produit trouve: " + product.getName());

                    // Ajouter au panier
                    addToCart(product);

                    // Feedback visuel et sonore
                    showScanSuccessFeedback(product);

                    // Vider le champ de recherche
                    productSearchField.clear();

                    System.out.println("[SUCCESS] Produit scanne ajoute: " + product.getCodeBarre() + " - " + product.getName());
                } else {
                    // Produit non trouvé
                    System.out.println("[ERROR] Code-barres non trouve: '" + barcode + "'");
                    showScanErrorFeedback(barcode);
                }
            } catch (Exception e) {
                System.err.println("[EXCEPTION] Erreur lors du traitement du code-barres scanne:");
                e.printStackTrace();
                statusLabel.setText("Erreur lors du scan");
            }
        });
    }

    /**
     * Affiche un feedback visuel de succès après le scan
     */
    private void showScanSuccessFeedback(Product product) {
        // Animation du statut
        statusLabel.setText("✅ SCANNÉ: " + product.getName());
        statusLabel.setStyle("-fx-background-color: #10B981; -fx-text-fill: white; -fx-padding: 8;");

        // Réinitialiser le style après 2 secondes
        javafx.animation.PauseTransition pause = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(2));
        pause.setOnFinished(e -> statusLabel.setStyle(""));
        pause.play();

        // Animation du champ de recherche
        productSearchField.setStyle("-fx-border-color: #10B981; -fx-border-width: 2;");
        javafx.animation.PauseTransition pauseField = new javafx.animation.PauseTransition(javafx.util.Duration.millis(500));
        pauseField.setOnFinished(e -> productSearchField.setStyle(""));
        pauseField.play();
    }

    /**
     * Affiche un feedback visuel d'erreur si le produit n'est pas trouvé
     */
    private void showScanErrorFeedback(String barcode) {
        // Animation du statut
        statusLabel.setText("❌ Code-barres non trouvé: " + barcode);
        statusLabel.setStyle("-fx-background-color: #EF4444; -fx-text-fill: white; -fx-padding: 8;");

        // Son d'erreur (optionnel - nécessite un fichier audio)
        // javafx.scene.media.AudioClip errorSound = new javafx.scene.media.AudioClip(getClass().getResource("/sounds/error.wav").toString());
        // errorSound.play();

        // Réinitialiser le style après 3 secondes
        javafx.animation.PauseTransition pause = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(3));
        pause.setOnFinished(e -> {
            statusLabel.setStyle("");
            statusLabel.setText("Prêt pour nouvelle vente");
        });
        pause.play();

        // Animation du champ de recherche (secousse)
        productSearchField.setStyle("-fx-border-color: #EF4444; -fx-border-width: 2;");
        javafx.animation.TranslateTransition shake = new javafx.animation.TranslateTransition(javafx.util.Duration.millis(50), productSearchField);
        shake.setFromX(0);
        shake.setByX(10);
        shake.setCycleCount(6);
        shake.setAutoReverse(true);
        shake.setOnFinished(e -> {
            productSearchField.setStyle("");
            productSearchField.clear();
        });
        shake.play();

        // Afficher une alerte
        DialogUtils.showWarning("Produit non trouvé",
            "Le code-barres scanné n'existe pas dans la base de données:\n\n" + barcode);
    }

    @FXML
    private void handleProductSearch(KeyEvent event) {
        // Recherche manuelle normale (pour la saisie au clavier)
        filterProducts();
    }

    private void filterProducts() {
        String searchText = productSearchField.getText().toLowerCase().trim();

        filteredProducts.clear();

        allProducts.stream()
            .filter(product -> {
                // Filter by category
                if (selectedCategory != null && !product.getSegment().equals(selectedCategory)) {
                    return false;
                }

                // Filter by search text
                if (!searchText.isEmpty()) {
                    return product.getName().toLowerCase().contains(searchText) ||
                           (product.getCodeBarre() != null && product.getCodeBarre().toLowerCase().contains(searchText));
                }

                return true;
            })
            .forEach(filteredProducts::add);

        updateProductGrid();

        statusLabel.setText("Trouvé " + filteredProducts.size() + " produits");
    }

    private void updateProductGrid() {
        productsGrid.getChildren().clear();
        productsGrid.getRowConstraints().clear();
        productsGrid.getColumnConstraints().clear();

        // Setup column constraints
        for (int i = 0; i < PRODUCTS_PER_ROW; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setHgrow(Priority.ALWAYS);
            cc.setPercentWidth(100.0 / PRODUCTS_PER_ROW);
            productsGrid.getColumnConstraints().add(cc);
        }

        // Add products
        for (int i = 0; i < filteredProducts.size(); i++) {
            Product product = filteredProducts.get(i);
            VBox productCard = createProductCard(product);

            int row = i / PRODUCTS_PER_ROW;
            int col = i % PRODUCTS_PER_ROW;

            productsGrid.add(productCard, col, row);
        }
    }

    private VBox createProductCard(Product product) {
        VBox card = new VBox(8);
        card.getStyleClass().add("pos-product-card");
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(12));
        card.setPrefHeight(180);
        card.setMaxHeight(180);

        // Product image placeholder
        VBox imagePlaceholder = new VBox();
        imagePlaceholder.getStyleClass().add("pos-product-image");
        imagePlaceholder.setAlignment(Pos.CENTER);
        imagePlaceholder.setPrefHeight(80);
        imagePlaceholder.setMaxHeight(80);

        FontIcon productIcon = new FontIcon("mdi2m-medical-bag");
        productIcon.setIconSize(40);
        productIcon.setIconColor(Paint.valueOf("#94A3B8"));
        imagePlaceholder.getChildren().add(productIcon);

        // Product name
        Label nameLabel = new Label(product.getName());
        nameLabel.getStyleClass().add("pos-product-name");
        nameLabel.setWrapText(true);
        nameLabel.setMaxWidth(Double.MAX_VALUE);
        nameLabel.setFont(Font.font("System Bold", 13));

        // Product price (TTC - Prix avec TVA)
        Label priceLabel = new Label(CURRENCY_FORMATTER.format(product.getSellingPriceWithVat()));
        priceLabel.getStyleClass().add("pos-product-price");
        priceLabel.setFont(Font.font("System Bold", 14));

        // Stock info
        String stockText = "Stock: " + (product.getStock() != null ?
            product.getStock().getCurrentQuantity() : "N/A");
        Label stockLabel = new Label(stockText);
        stockLabel.getStyleClass().add("pos-product-stock");

        // Add low stock styling if needed
        if (product.getStock() != null &&
            product.getStock().getCurrentQuantity() <= product.getMinStockLevel()) {
            stockLabel.getStyleClass().add("low");
        }

        card.getChildren().addAll(imagePlaceholder, nameLabel, priceLabel, stockLabel);

        // Click handler
        card.setOnMouseClicked(e -> addToCart(product));

        return card;
    }

    private void addToCart(Product product) {
        // Check stock availability
        if (product.getStock() == null || product.getStock().getCurrentQuantity() <= 0) {
            DialogUtils.showWarning("Stock insuffisant", "Ce produit n'est pas disponible en stock.");
            return;
        }

        int currentQuantity = cart.getOrDefault(product, 0);
        if (currentQuantity >= product.getStock().getCurrentQuantity()) {
            DialogUtils.showWarning("Stock insuffisant", "Quantité maximale disponible atteinte.");
            return;
        }

        cart.put(product, currentQuantity + 1);
        updateCartDisplay();
        updateCartButtons();

        statusLabel.setText("Produit ajouté: " + product.getName());
        log.info("Produit ajouté au panier: {} (quantité: {})", product.getName(), currentQuantity + 1);
    }

    private void updateCartDisplay() {
        cartItemsContainer.getChildren().clear();

        if (cart.isEmpty()) {
            cartItemsContainer.getChildren().add(emptyCartPlaceholder);
            emptyCartPlaceholder.setVisible(true);
        } else {
            emptyCartPlaceholder.setVisible(false);

            for (Map.Entry<Product, Integer> entry : cart.entrySet()) {
                VBox cartItem = createCartItem(entry.getKey(), entry.getValue());
                cartItemsContainer.getChildren().add(cartItem);
            }
        }

        updateCartSummary();
    }

    private VBox createCartItem(Product product, int quantity) {
        VBox item = new VBox(8);
        item.getStyleClass().add("pos-cart-item");
        item.setPadding(new Insets(12));

        // Product info
        HBox productInfo = new HBox(10);
        productInfo.setAlignment(Pos.CENTER_LEFT);

        Label nameLabel = new Label(product.getName());
        nameLabel.getStyleClass().add("pos-cart-item-name");
        nameLabel.setWrapText(true);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label priceLabel = new Label(CURRENCY_FORMATTER.format(product.getSellingPriceWithVat()));
        priceLabel.getStyleClass().add("pos-cart-item-price");

        productInfo.getChildren().addAll(nameLabel, spacer, priceLabel);

        // Quantity controls
        HBox quantityBox = new HBox(8);
        quantityBox.setAlignment(Pos.CENTER_LEFT);

        Button minusBtn = new Button("-");
        minusBtn.getStyleClass().add("pos-quantity-btn");
        minusBtn.setOnAction(e -> updateCartItemQuantity(product, quantity - 1));

        TextField quantityField = new TextField(String.valueOf(quantity));
        quantityField.getStyleClass().add("pos-quantity-field");
        quantityField.setEditable(false);

        Button plusBtn = new Button("+");
        plusBtn.getStyleClass().add("pos-quantity-btn");
        plusBtn.setOnAction(e -> updateCartItemQuantity(product, quantity + 1));

        Button removeBtn = new Button();
        removeBtn.getStyleClass().add("pos-remove-btn");
        FontIcon trashIcon = new FontIcon("mdi2d-delete");
        trashIcon.setIconSize(14);
        trashIcon.setIconColor(Paint.valueOf("#D62828"));
        removeBtn.setGraphic(trashIcon);
        removeBtn.setOnAction(e -> removeFromCart(product));

        Region spacer2 = new Region();
        HBox.setHgrow(spacer2, Priority.ALWAYS);

        // Total de ligne en TTC (prix TTC × quantité)
        BigDecimal itemTotal = product.getSellingPriceWithVat().multiply(BigDecimal.valueOf(quantity));
        Label totalLabel = new Label(CURRENCY_FORMATTER.format(itemTotal));
        totalLabel.getStyleClass().add("pos-cart-item-total");

        quantityBox.getChildren().addAll(minusBtn, quantityField, plusBtn, removeBtn, spacer2, totalLabel);

        item.getChildren().addAll(productInfo, quantityBox);
        return item;
    }

    private void updateCartItemQuantity(Product product, int newQuantity) {
        if (newQuantity <= 0) {
            removeFromCart(product);
            return;
        }

        if (newQuantity > product.getStock().getCurrentQuantity()) {
            DialogUtils.showWarning("Stock insuffisant", "Quantité maximale disponible: " +
                product.getStock().getCurrentQuantity());
            return;
        }

        cart.put(product, newQuantity);
        updateCartDisplay();
        updateCartButtons();
    }

    private void removeFromCart(Product product) {
        cart.remove(product);
        updateCartDisplay();
        updateCartButtons();
        statusLabel.setText("Produit retiré du panier: " + product.getName());
    }

    private void updateCartSummary() {
        int totalItems = cart.values().stream().mapToInt(Integer::intValue).sum();
        cartItemCountLabel.setText(totalItems + " article" + (totalItems > 1 ? "s" : ""));

        // Calculer le total HT, TVA et TTC ligne par ligne
        BigDecimal totalHT = BigDecimal.ZERO;
        BigDecimal totalTVA = BigDecimal.ZERO;
        BigDecimal totalTTC = BigDecimal.ZERO;

        for (Map.Entry<Product, Integer> entry : cart.entrySet()) {
            Product product = entry.getKey();
            int quantity = entry.getValue();

            // Prix HT ligne = prix de vente HT × quantité
            BigDecimal ligneHT = product.getSellingPrice().multiply(BigDecimal.valueOf(quantity));

            // TVA ligne = Prix HT × (taux TVA / 100)
            BigDecimal ligneTVA = ligneHT.multiply(product.getVatRate()).divide(BigDecimal.valueOf(100), 2, BigDecimal.ROUND_HALF_UP);

            // Prix TTC ligne = Prix HT + TVA
            BigDecimal ligneTTC = ligneHT.add(ligneTVA);

            totalHT = totalHT.add(ligneHT);
            totalTVA = totalTVA.add(ligneTVA);
            totalTTC = totalTTC.add(ligneTTC);
        }

        subtotalLabel.setText(CURRENCY_FORMATTER.format(totalHT));
        taxLabel.setText(CURRENCY_FORMATTER.format(totalTVA) + " (dont TVA)");
        totalLabel.setText(CURRENCY_FORMATTER.format(totalTTC));
    }

    private void updateCartButtons() {
        boolean hasItems = !cart.isEmpty();
        discountButton.setDisable(!hasItems);
        clearCartButton.setDisable(!hasItems);
        checkoutButton.setDisable(!hasItems);
    }

    @FXML
    private void handleApplyDiscount() {
        // TODO: Implement discount functionality
        DialogUtils.showInfo("Fonctionnalité", "Fonction de remise à implémenter");
    }

    @FXML
    private void handleClearCart() {
        if (!cart.isEmpty()) {
            boolean confirmed = DialogUtils.showConfirmation(
                "Vider le panier",
                "Êtes-vous sûr de vouloir vider le panier ?\n\nTous les articles seront supprimés."
            );

            if (confirmed) {
                cart.clear();
                updateCartDisplay();
                updateCartButtons();
                statusLabel.setText("Panier vidé");
                log.info("Panier vidé par l'utilisateur");
            }
        }
    }

    @FXML
    private void handleCheckout() {
        if (cart.isEmpty()) {
            return;
        }

        try {
            log.info("=== DÉBUT CHECKOUT ===");

            // Calculer le total HT, TVA et TTC ligne par ligne (même logique que updateCartSummary)
            BigDecimal subtotalHT = BigDecimal.ZERO;
            BigDecimal taxAmount = BigDecimal.ZERO;
            BigDecimal totalTTC = BigDecimal.ZERO;

            for (Map.Entry<Product, Integer> entry : cart.entrySet()) {
                Product product = entry.getKey();
                int quantity = entry.getValue();

                // Prix HT ligne = prix de vente HT × quantité
                BigDecimal ligneHT = product.getSellingPrice().multiply(BigDecimal.valueOf(quantity));

                // TVA ligne = Prix HT × (taux TVA / 100)
                BigDecimal ligneTVA = ligneHT.multiply(product.getVatRate()).divide(BigDecimal.valueOf(100), 2, BigDecimal.ROUND_HALF_UP);

                // Prix TTC ligne = Prix HT + TVA
                BigDecimal ligneTTC = ligneHT.add(ligneTVA);

                subtotalHT = subtotalHT.add(ligneHT);
                taxAmount = taxAmount.add(ligneTVA);
                totalTTC = totalTTC.add(ligneTTC);
            }

            log.info("Montants calculés - Sous-total HT: {}, TVA: {}, Total TTC: {}",
                CURRENCY_FORMATTER.format(subtotalHT),
                CURRENCY_FORMATTER.format(taxAmount),
                CURRENCY_FORMATTER.format(totalTTC));

            // Créer et afficher le dialogue de paiement
            CheckoutDialog checkoutDialog = new CheckoutDialog(cart, subtotalHT, taxAmount, totalTTC);
            Optional<CheckoutResult> result = checkoutDialog.showAndWait();

            if (result.isPresent()) {
                CheckoutResult checkoutResult = result.get();
                log.info("Checkout confirmé - Méthode: {}, Montant reçu: {}",
                    checkoutResult.getPaymentMethod(),
                    CURRENCY_FORMATTER.format(checkoutResult.getAmountReceived()));

                // Traiter la vente
                processSale(checkoutResult);
            } else {
                log.info("Checkout annulé par l'utilisateur");
                statusLabel.setText("Paiement annulé");
            }

        } catch (Exception e) {
            log.error("Erreur lors du checkout", e);
            DialogUtils.showError("Erreur", "Erreur lors du processus de paiement: " + e.getMessage());
        }
    }

    /**
     * Traite la vente après validation du paiement
     */
    private void processSale(CheckoutResult checkoutResult) {
        try {
            log.info("=== TRAITEMENT DE LA VENTE ===");

            // Récupérer l'utilisateur courant
            var currentUser = userSession.getCurrentUser()
                .orElseThrow(() -> new IllegalStateException("Aucun utilisateur connecté"));

            // Traiter la vente via le service
            Sale sale = saleService.processSale(
                currentUser,
                checkoutResult.getCart(),
                checkoutResult.getPaymentMethod(),
                checkoutResult.getAmountReceived(),
                currentUser.getUsername()
            );

            log.info("Vente traitée avec succès: {}", sale.getSaleNumber());

            // Afficher le résultat
            showSaleSuccess(sale, checkoutResult.getChange());

            // Vider le panier
            cart.clear();
            updateCartDisplay();
            updateCartButtons();

            // Recharger les produits pour mettre à jour le stock
            loadInitialData();

            // Mettre à jour les statistiques du jour
            updateDailySalesStats();

            statusLabel.setText("Vente terminée: " + sale.getSaleNumber());
            log.info("=== FIN TRAITEMENT VENTE RÉUSSIE ===");

        } catch (Exception e) {
            log.error("Erreur lors du traitement de la vente", e);
            DialogUtils.showError("Erreur",
                "Impossible de finaliser la vente:\n" + e.getMessage());
        }
    }

    /**
     * Affiche le succès de la vente
     */
    private void showSaleSuccess(Sale sale, BigDecimal changeAmount) {
        StringBuilder message = new StringBuilder();
        message.append("Vente N° ").append(sale.getSaleNumber()).append("\n\n");
        message.append("Montant total: ").append(CURRENCY_FORMATTER.format(sale.getTotalAmount())).append("\n");

        if (sale.getPaymentMethod() == oussama.pararx.enums.PaymentMethod.CASH) {
            message.append("Montant reçu: ").append(CURRENCY_FORMATTER.format(sale.getAmountReceived())).append("\n");
            message.append("Rendu: ").append(CURRENCY_FORMATTER.format(changeAmount)).append("\n");
        }

        message.append("\nVente enregistrée avec succès!");

        DialogUtils.showSuccess("Vente terminée", message.toString());
    }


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


    /**
     * Met à jour les statistiques des ventes du jour
     */
    private void updateDailySalesStats() {
        try {
            BigDecimal todaySales = saleService.getTodayTotalSales();
            int todayTransactions = saleService.getTodayTransactionCount();

            dailySalesLabel.setText("Ventes du jour: " + CURRENCY_FORMATTER.format(todaySales));
            totalTransactionsLabel.setText("Transactions: " + todayTransactions);

            log.info("Statistiques du jour mises à jour - Ventes: {}, Transactions: {}",
                CURRENCY_FORMATTER.format(todaySales), todayTransactions);
        } catch (Exception e) {
            log.error("Erreur lors de la mise à jour des statistiques", e);
            dailySalesLabel.setText("Ventes du jour: 0.00 DH");
            totalTransactionsLabel.setText("Transactions: 0");
        }
    }

    public void shutdown() {
        if (timeUpdater != null && !timeUpdater.isShutdown()) {
            timeUpdater.shutdown();
        }
    }
}