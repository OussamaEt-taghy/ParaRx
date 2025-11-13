package oussama.pararx.controllers;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Batch;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Supplier;
import oussama.pararx.enums.BatchStatus;
import oussama.pararx.services.BatchService;
import oussama.pararx.services.ProductService;
import oussama.pararx.services.SupplierService;
import oussama.pararx.utils.DialogUtils;

import java.time.LocalDate;
import java.util.List;

/**
 * Dialogue pour ajouter ou modifier un lot
 */
@Slf4j
public class BatchDialog {

    private final Stage dialogStage;
    private final boolean isEditMode;
    private Batch batch;
    private boolean saved = false;

    // Services
    private final BatchService batchService;
    private final ProductService productService;
    private final SupplierService supplierService;

    // Form fields
    private ComboBox<Product> productComboBox;
    private TextField batchNumberField;
    private Button generateBatchNumberBtn;
    private TextField quantityField;
    private DatePicker receivedDatePicker;
    private DatePicker expirationDatePicker;
    private ComboBox<Supplier> supplierComboBox;
    private TextField purchasePriceField;
    private ComboBox<BatchStatus> statusComboBox;
    private TextArea notesArea;
    private Label errorLabel;

    public BatchDialog(Batch batch, BatchService batchService, ProductService productService, SupplierService supplierService) {
        this.batch = batch;
        this.isEditMode = (batch != null && batch.getId() != null);
        this.batchService = batchService;
        this.productService = productService;
        this.supplierService = supplierService;

        dialogStage = new Stage();
        dialogStage.initModality(Modality.APPLICATION_MODAL);
        dialogStage.initStyle(StageStyle.UNDECORATED);
        dialogStage.setTitle(isEditMode ? "Modifier le Lot" : "Nouveau Lot");

        createDialogContent();
    }

    private void createDialogContent() {
        VBox root = new VBox(20);
        root.setStyle("-fx-background-color: white; -fx-background-radius: 16; -fx-effect: dropshadow(gaussian, rgba(0, 0, 0, 0.15), 20, 0, 0, 5);");
        root.setPadding(new Insets(30));
        root.setPrefWidth(600);
        root.setMaxWidth(600);

        // Header
        HBox header = createHeader();
        root.getChildren().add(header);

        // Separator
        Separator separator = new Separator();
        separator.getStyleClass().add("dialog-separator");
        root.getChildren().add(separator);

        // Form content in ScrollPane
        ScrollPane scrollPane = new ScrollPane(createFormContent());
        scrollPane.setFitToWidth(true);
        scrollPane.setMaxHeight(450);
        scrollPane.getStyleClass().add("dialog-scroll");
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        root.getChildren().add(scrollPane);

        // Error label
        errorLabel = new Label();
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
        errorLabel.setWrapText(true);
        errorLabel.getStyleClass().addAll("error-text");
        VBox errorContainer = new VBox(errorLabel);
        errorContainer.getStyleClass().add("error-container");
        errorContainer.setVisible(false);
        errorContainer.setManaged(false);
        root.getChildren().add(errorContainer);

        // Buttons
        HBox buttons = createButtons();
        root.getChildren().add(buttons);

        // Create scene
        Scene scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("/oussama/pararx/css/admin-styles.css").toExternalForm());
        dialogStage.setScene(scene);

        // Load data if edit mode
        if (isEditMode) {
            loadBatchData();
        } else {
            // Set default values for new batch
            receivedDatePicker.setValue(LocalDate.now());
            statusComboBox.setValue(BatchStatus.ACTIVE);
        }
    }

    private HBox createHeader() {
        HBox header = new HBox(15);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("dialog-header");

        // Icon
        VBox iconContainer = new VBox();
        iconContainer.getStyleClass().add("dialog-icon-container");
        iconContainer.setAlignment(Pos.CENTER);
        FontIcon icon = new FontIcon(isEditMode ? "mdi2p-pencil" : "mdi2p-plus-circle");
        icon.setIconSize(28);
        icon.setIconColor(javafx.scene.paint.Color.web("#00A896"));
        iconContainer.getChildren().add(icon);

        // Title
        VBox titleBox = new VBox(5);
        Label title = new Label(isEditMode ? "Modifier le Lot" : "Nouveau Lot");
        title.getStyleClass().add("dialog-title");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");

        Label subtitle = new Label(isEditMode ? "Modifier les informations du lot" : "Ajouter un nouveau lot au système");
        subtitle.getStyleClass().add("dialog-subtitle");
        subtitle.setStyle("-fx-font-size: 13px;");

        titleBox.getChildren().addAll(title, subtitle);

        header.getChildren().addAll(iconContainer, titleBox);
        return header;
    }

    private VBox createFormContent() {
        VBox form = new VBox(15);
        form.getStyleClass().add("dialog-form");

        // Product selection
        VBox productBox = new VBox(5);
        Label productLabel = new Label("Produit *");
        productLabel.getStyleClass().add("field-label");
        productLabel.setStyle("-fx-font-weight: bold;");

        productComboBox = new ComboBox<>();
        productComboBox.setPromptText("Sélectionner un produit");
        productComboBox.setMaxWidth(Double.MAX_VALUE);
        productComboBox.getStyleClass().add("dialog-field");
        loadProducts();

        productBox.getChildren().addAll(productLabel, productComboBox);

        // Batch number with generate button
        VBox batchNumberBox = new VBox(5);
        Label batchNumberLabel = new Label("Numéro de Lot");
        batchNumberLabel.getStyleClass().add("field-label");
        batchNumberLabel.setStyle("-fx-font-weight: bold;");

        HBox batchNumberContainer = new HBox(8);
        batchNumberField = new TextField();
        batchNumberField.setPromptText("Ex: LOT-DOL-20250118-001 (auto-généré)");
        batchNumberField.setEditable(false);
        batchNumberField.getStyleClass().add("dialog-field");
        HBox.setHgrow(batchNumberField, Priority.ALWAYS);

        generateBatchNumberBtn = new Button("Générer");
        generateBatchNumberBtn.getStyleClass().add("btn-secondary");
        FontIcon refreshIcon = new FontIcon("mdi2r-refresh");
        refreshIcon.setIconSize(16);
        refreshIcon.setIconColor(javafx.scene.paint.Color.web("#64748B"));
        generateBatchNumberBtn.setGraphic(refreshIcon);
        generateBatchNumberBtn.setOnAction(e -> generateBatchNumber());

        batchNumberContainer.getChildren().addAll(batchNumberField, generateBatchNumberBtn);
        batchNumberBox.getChildren().addAll(batchNumberLabel, batchNumberContainer);

        // Quantity
        VBox quantityBox = new VBox(5);
        Label quantityLabel = new Label("Quantité *");
        quantityLabel.getStyleClass().add("field-label");
        quantityLabel.setStyle("-fx-font-weight: bold;");

        quantityField = new TextField();
        quantityField.setPromptText("Ex: 200");
        quantityField.getStyleClass().add("dialog-field");
        quantityBox.getChildren().addAll(quantityLabel, quantityField);

        // Received date
        VBox receivedDateBox = new VBox(5);
        Label receivedDateLabel = new Label("Date de Réception *");
        receivedDateLabel.getStyleClass().add("field-label");
        receivedDateLabel.setStyle("-fx-font-weight: bold;");

        receivedDatePicker = new DatePicker();
        receivedDatePicker.setMaxWidth(Double.MAX_VALUE);
        receivedDatePicker.getStyleClass().add("dialog-field");
        receivedDateBox.getChildren().addAll(receivedDateLabel, receivedDatePicker);

        // Expiration date
        VBox expirationDateBox = new VBox(5);
        Label expirationDateLabel = new Label("Date d'Expiration *");
        expirationDateLabel.getStyleClass().add("field-label");
        expirationDateLabel.setStyle("-fx-font-weight: bold;");

        expirationDatePicker = new DatePicker();
        expirationDatePicker.setMaxWidth(Double.MAX_VALUE);
        expirationDatePicker.getStyleClass().add("dialog-field");
        expirationDateBox.getChildren().addAll(expirationDateLabel, expirationDatePicker);

        // Supplier
        VBox supplierBox = new VBox(5);
        Label supplierLabel = new Label("Fournisseur");
        supplierLabel.getStyleClass().add("field-label");

        supplierComboBox = new ComboBox<>();
        supplierComboBox.setPromptText("Sélectionner un fournisseur (optionnel)");
        supplierComboBox.setMaxWidth(Double.MAX_VALUE);
        supplierComboBox.getStyleClass().add("dialog-field");
        loadSuppliers();

        supplierBox.getChildren().addAll(supplierLabel, supplierComboBox);

        // Purchase price
        VBox priceBox = new VBox(5);
        Label priceLabel = new Label("Prix d'Achat (DH)");
        priceLabel.getStyleClass().add("field-label");

        purchasePriceField = new TextField();
        purchasePriceField.setPromptText("Ex: 45.50");
        purchasePriceField.getStyleClass().add("dialog-field");
        priceBox.getChildren().addAll(priceLabel, purchasePriceField);

        // Status
        VBox statusBox = new VBox(5);
        Label statusLabel = new Label("Statut");
        statusLabel.getStyleClass().add("field-label");

        statusComboBox = new ComboBox<>(FXCollections.observableArrayList(BatchStatus.values()));
        statusComboBox.setMaxWidth(Double.MAX_VALUE);
        statusComboBox.getStyleClass().add("dialog-field");
        statusBox.getChildren().addAll(statusLabel, statusComboBox);

        // Notes
        VBox notesBox = new VBox(5);
        Label notesLabel = new Label("Notes");
        notesLabel.getStyleClass().add("field-label");

        notesArea = new TextArea();
        notesArea.setPromptText("Remarques ou informations supplémentaires...");
        notesArea.setPrefRowCount(3);
        notesArea.setWrapText(true);
        notesArea.getStyleClass().add("dialog-field");
        notesBox.getChildren().addAll(notesLabel, notesArea);

        form.getChildren().addAll(
                productBox,
                batchNumberBox,
                quantityBox,
                receivedDateBox,
                expirationDateBox,
                supplierBox,
                priceBox,
                statusBox,
                notesBox
        );

        return form;
    }

    private HBox createButtons() {
        HBox buttons = new HBox(10);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        buttons.getStyleClass().add("dialog-buttons");

        Button cancelBtn = new Button("Annuler");
        cancelBtn.getStyleClass().add("btn-cancel");
        cancelBtn.setOnAction(e -> dialogStage.close());

        Button saveBtn = new Button(isEditMode ? "Modifier" : "Ajouter");
        saveBtn.getStyleClass().add("btn-save");
        saveBtn.setDefaultButton(true);
        saveBtn.setOnAction(e -> handleSave());

        buttons.getChildren().addAll(cancelBtn, saveBtn);
        return buttons;
    }

    private void loadProducts() {
        try {
            List<Product> products = productService.getActiveProducts();
            productComboBox.setItems(FXCollections.observableArrayList(products));

            // Custom cell factory to display product name
            productComboBox.setCellFactory(param -> new ListCell<Product>() {
                @Override
                protected void updateItem(Product item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                    } else {
                        setText(item.getName());
                    }
                }
            });

            productComboBox.setButtonCell(new ListCell<Product>() {
                @Override
                protected void updateItem(Product item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                    } else {
                        setText(item.getName());
                    }
                }
            });

            // Auto-generate batch number when product is selected
            productComboBox.setOnAction(e -> {
                if (productComboBox.getValue() != null && !isEditMode) {
                    generateBatchNumber();
                }
            });

        } catch (Exception e) {
            log.error("Erreur lors du chargement des produits", e);
            DialogUtils.showError("Erreur", "Impossible de charger la liste des produits");
        }
    }

    private void loadSuppliers() {
        try {
            List<Supplier> suppliers = supplierService.getAllSuppliers();
            supplierComboBox.setItems(FXCollections.observableArrayList(suppliers));

            // Custom cell factory to display supplier name
            supplierComboBox.setCellFactory(param -> new ListCell<Supplier>() {
                @Override
                protected void updateItem(Supplier item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                    } else {
                        setText(item.getName());
                    }
                }
            });

            supplierComboBox.setButtonCell(new ListCell<Supplier>() {
                @Override
                protected void updateItem(Supplier item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                    } else {
                        setText(item.getName());
                    }
                }
            });

        } catch (Exception e) {
            log.error("Erreur lors du chargement des fournisseurs", e);
        }
    }

    private void generateBatchNumber() {
        Product selectedProduct = productComboBox.getValue();
        if (selectedProduct == null) {
            DialogUtils.showWarning("Attention", "Veuillez d'abord sélectionner un produit");
            return;
        }

        try {
            String generatedNumber = batchService.generateBatchNumber(selectedProduct);
            batchNumberField.setText(generatedNumber);
        } catch (Exception e) {
            log.error("Erreur lors de la génération du numéro de lot", e);
            DialogUtils.showError("Erreur", "Impossible de générer le numéro de lot");
        }
    }

    private void loadBatchData() {
        if (batch == null) return;

        productComboBox.setValue(batch.getProduct());
        batchNumberField.setText(batch.getBatchNumber());
        quantityField.setText(String.valueOf(batch.getRemainingQuantity()));
        receivedDatePicker.setValue(batch.getReceivedDate());
        expirationDatePicker.setValue(batch.getExpirationDate());
        supplierComboBox.setValue(batch.getSupplier());

        if (batch.getPurchasePrice() != null) {
            purchasePriceField.setText(String.valueOf(batch.getPurchasePrice()));
        }

        statusComboBox.setValue(batch.getStatus() != null ? batch.getStatus() : BatchStatus.ACTIVE);
        notesArea.setText(batch.getNotes());

        // Disable product and batch number editing in edit mode
        productComboBox.setDisable(true);
        generateBatchNumberBtn.setDisable(true);
    }

    private void handleSave() {
        // Hide previous error
        errorLabel.getParent().setVisible(false);
        errorLabel.getParent().setManaged(false);

        // Validate required fields
        if (productComboBox.getValue() == null) {
            showError("Veuillez sélectionner un produit");
            return;
        }

        if (quantityField.getText().trim().isEmpty()) {
            showError("Veuillez saisir la quantité");
            return;
        }

        if (receivedDatePicker.getValue() == null) {
            showError("Veuillez sélectionner la date de réception");
            return;
        }

        if (expirationDatePicker.getValue() == null) {
            showError("Veuillez sélectionner la date d'expiration");
            return;
        }

        try {
            int quantity = Integer.parseInt(quantityField.getText().trim());
            if (quantity <= 0) {
                showError("La quantité doit être supérieure à 0");
                return;
            }

            // Create or update batch
            if (batch == null) {
                batch = new Batch();
            }

            batch.setProduct(productComboBox.getValue());
            batch.setRemainingQuantity(quantity);
            batch.setInitialQuantity(isEditMode ? batch.getInitialQuantity() : quantity);
            batch.setReceivedDate(receivedDatePicker.getValue());
            batch.setExpirationDate(expirationDatePicker.getValue());
            batch.setSupplier(supplierComboBox.getValue());

            // Parse purchase price
            if (!purchasePriceField.getText().trim().isEmpty()) {
                batch.setPurchasePrice(new java.math.BigDecimal(purchasePriceField.getText().trim()));
            }

            batch.setStatus(statusComboBox.getValue() != null ? statusComboBox.getValue() : BatchStatus.ACTIVE);
            batch.setNotes(notesArea.getText());

            // Generate batch number if not set
            if (batchNumberField.getText().trim().isEmpty()) {
                String generatedNumber = batchService.generateBatchNumber(batch.getProduct());
                batch.setBatchNumber(generatedNumber);
            } else {
                batch.setBatchNumber(batchNumberField.getText().trim());
            }

            // Save to database
            if (isEditMode) {
                batchService.updateBatch(batch);
                DialogUtils.showSuccess("Succès", "Le lot a été modifié avec succès");
            } else {
                batchService.createBatch(batch);
                DialogUtils.showSuccess("Succès", "Le lot a été ajouté avec succès");
            }

            saved = true;
            dialogStage.close();

        } catch (NumberFormatException e) {
            showError("La quantité et le prix doivent être des nombres valides");
        } catch (Exception e) {
            log.error("Erreur lors de la sauvegarde du lot", e);
            showError("Erreur lors de la sauvegarde: " + e.getMessage());
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.getParent().setVisible(true);
        errorLabel.getParent().setManaged(true);
    }

    public boolean showAndWait() {
        dialogStage.showAndWait();
        return saved;
    }

    public Batch getBatch() {
        return batch;
    }
}