package oussama.pararx.controllers;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Batch;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Supplier;
import oussama.pararx.enums.BatchStatus;
import oussama.pararx.services.BatchService;
import oussama.pararx.services.ProductService;
import oussama.pararx.services.SupplierService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.net.URL;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ResourceBundle;
import java.util.UUID;

@Slf4j
public class BatchController implements Initializable {

    // ===== TABLE =====
    @FXML private TableView<Batch> batchesTable;
    @FXML private TableColumn<Batch, String> batchNumberColumn;
    @FXML private TableColumn<Batch, String> productColumn;
    @FXML private TableColumn<Batch, Integer> quantityColumn;
    @FXML private TableColumn<Batch, LocalDate> expirationColumn;
    @FXML private TableColumn<Batch, String> statusColumn;
    @FXML private TableColumn<Batch, Long> daysUntilExpirationColumn;
    @FXML private TableColumn<Batch, Void> actionsColumn;

    // ===== BOUTONS =====
    @FXML private Button addButton;

    // ===== RECHERCHE =====
    @FXML private TextField searchField;
    @FXML private ComboBox<String> filterComboBox;

    // ===== STATISTIQUES =====
    @FXML private Label totalBatchesLabel;
    @FXML private Label activeBatchesLabel;
    @FXML private Label expiringSoonLabel;
    @FXML private Label expiredLabel;

    // ===== TABLE FOOTER =====
    @FXML private Label tableStatsLabel;
    @FXML private Label tableStatusLabel;

    // ===== SERVICES =====
    private final BatchService batchService;
    private final ProductService productService;
    private final SupplierService supplierService;
    private final UserSession userSession;

    // ===== DONNÉES =====
    private final ObservableList<Batch> batchesList = FXCollections.observableArrayList();
    private Batch selectedBatch = null;

    public BatchController() {
        this.batchService = new BatchService();
        this.productService = new ProductService();
        this.supplierService = new SupplierService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== Initialisation du contrôleur Batches ===");

        setupTable();
        setupActionsColumn();
        setupFilters();
        loadBatches();
        setupSearchFilter();
    }

    /**
     * Configuration de la table
     */
    private void setupTable() {
        batchNumberColumn.setCellValueFactory(new PropertyValueFactory<>("batchNumber"));

        productColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleStringProperty(
                cellData.getValue().getProduct() != null ?
                cellData.getValue().getProduct().getName() : "N/A"
            )
        );

        quantityColumn.setCellValueFactory(new PropertyValueFactory<>("remainingQuantity"));
        expirationColumn.setCellValueFactory(new PropertyValueFactory<>("expirationDate"));

        // Style conditionnel pour le statut avec badge coloré
        statusColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleStringProperty(
                cellData.getValue().getStatus().toString()
            )
        );

        statusColumn.setCellFactory(column -> new TableCell<Batch, String>() {
            @Override
            protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    Label badge = new Label(status);
                    badge.setStyle("-fx-padding: 4 12; -fx-background-radius: 12; -fx-font-size: 11px; -fx-font-weight: bold;");

                    switch (status) {
                        case "ACTIVE" -> {
                            badge.setText("Actif");
                            badge.setStyle(badge.getStyle() + "-fx-background-color: #E8F5E9; -fx-text-fill: #2E7D32;");
                        }
                        case "EXPIRED" -> {
                            badge.setText("Expiré");
                            badge.setStyle(badge.getStyle() + "-fx-background-color: #FFEBEE; -fx-text-fill: #C62828;");
                        }
                        case "DEPLETED" -> {
                            badge.setText("Épuisé");
                            badge.setStyle(badge.getStyle() + "-fx-background-color: #FFF3E0; -fx-text-fill: #EF6C00;");
                        }
                        default -> {
                            badge.setStyle(badge.getStyle() + "-fx-background-color: #F5F5F5; -fx-text-fill: #616161;");
                        }
                    }

                    setText(null);
                    setGraphic(badge);
                }
            }
        });

        daysUntilExpirationColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleLongProperty(
                cellData.getValue().getDaysUntilExpiration()
            ).asObject()
        );

        // Style conditionnel pour les jours restants
        daysUntilExpirationColumn.setCellFactory(column -> new TableCell<Batch, Long>() {
            @Override
            protected void updateItem(Long days, boolean empty) {
                super.updateItem(days, empty);
                if (empty || days == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(days + " jours");
                    if (days <= 7) {
                        setStyle("-fx-text-fill: #D32F2F; -fx-font-weight: bold;"); // Rouge
                    } else if (days <= 30) {
                        setStyle("-fx-text-fill: #F57C00;"); // Orange
                    } else {
                        setStyle("-fx-text-fill: #388E3C;"); // Vert
                    }
                }
            }
        });

        // Formater la date d'expiration
        expirationColumn.setCellFactory(column -> new TableCell<Batch, LocalDate>() {
            @Override
            protected void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                if (empty || date == null) {
                    setText(null);
                } else {
                    setText(date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                }
            }
        });

        batchesTable.setItems(batchesList);
    }

    /**
     * Configure la colonne d'actions avec les icônes Edit et Delete
     */
    private void setupActionsColumn() {
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button editButton = createActionButton("mdi2p-pencil", "#0077B6", "Modifier");
            private final Button deleteButton = createActionButton("mdi2d-delete", "#D62828", "Supprimer");
            private final javafx.scene.layout.HBox actionBox = new javafx.scene.layout.HBox(6, editButton, deleteButton);

            {
                actionBox.setAlignment(javafx.geometry.Pos.CENTER);

                editButton.setOnAction(event -> {
                    Batch batch = getTableView().getItems().get(getIndex());
                    handleEdit(batch);
                });

                deleteButton.setOnAction(event -> {
                    Batch batch = getTableView().getItems().get(getIndex());
                    handleDelete(batch);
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
        org.kordamp.ikonli.javafx.FontIcon icon = new org.kordamp.ikonli.javafx.FontIcon(iconLiteral);
        icon.setIconSize(16);
        icon.setIconColor(javafx.scene.paint.Paint.valueOf(iconColor));
        button.setGraphic(icon);
        button.setTooltip(new Tooltip(tooltip));
        button.getStyleClass().add("action-button");
        return button;
    }

    /**
     * Configure les filtres
     */
    private void setupFilters() {
        filterComboBox.setItems(FXCollections.observableArrayList(
            "Tous", "Actifs", "Expire bientôt (30j)", "Expire bientôt (7j)", "Expirés"
        ));
        filterComboBox.setValue("Tous");
    }

    /**
     * Charge tous les lots
     */
    private void loadBatches() {
        try {
            List<Batch> batches = batchService.findAll();
            batchesList.clear();
            batchesList.addAll(batches);
            log.info("{} lots chargés", batches.size());

            // Charger les statistiques
            loadStatistics();
            updateTableFooter();
        } catch (Exception e) {
            log.error("Erreur lors du chargement des lots", e);
            DialogUtils.showError("Erreur", "Impossible de charger les lots");
        }
    }

    /**
     * Charge les statistiques des lots
     */
    private void loadStatistics() {
        try {
            // Total des lots
            long totalBatches = batchService.findAll().size();
            totalBatchesLabel.setText(String.valueOf(totalBatches));

            // Lots actifs
            long activeBatches = batchService.findAllActive().size();
            activeBatchesLabel.setText(String.valueOf(activeBatches));

            // Lots expirant bientôt (30 jours)
            long expiringSoon = batchService.countExpiringSoon(30);
            expiringSoonLabel.setText(String.valueOf(expiringSoon));

            // Lots expirés
            long expired = batchService.countExpired();
            expiredLabel.setText(String.valueOf(expired));

            log.info("Statistiques chargées - Total: {}, Actifs: {}, Expire bientôt: {}, Expirés: {}",
                     totalBatches, activeBatches, expiringSoon, expired);
        } catch (Exception e) {
            log.error("Erreur lors du chargement des statistiques", e);
            // Valeurs par défaut en cas d'erreur
            totalBatchesLabel.setText("0");
            activeBatchesLabel.setText("0");
            expiringSoonLabel.setText("0");
            expiredLabel.setText("0");
        }
    }

    /**
     * Ouvre le dialogue pour ajouter un nouveau lot
     */
    @FXML
    private void handleAdd() {
        try {
            log.info("Ouverture du dialogue d'ajout de lot");
            BatchDialog dialog = new BatchDialog(null, batchService, productService, supplierService);
            dialog.showAndWait();

            // Recharger les données si le dialogue a été sauvegardé
            loadBatches();
            updateTableFooter();
        } catch (Exception e) {
            log.error("Erreur lors de l'ouverture du dialogue d'ajout", e);
            DialogUtils.showError("Erreur", "Impossible d'ouvrir le dialogue d'ajout: " + e.getMessage());
        }
    }

    /**
     * Ouvre le dialogue pour éditer un lot existant
     */
    private void handleEdit(Batch batch) {
        try {
            log.info("Ouverture du dialogue d'édition pour le lot: {}", batch.getBatchNumber());
            BatchDialog dialog = new BatchDialog(batch, batchService, productService, supplierService);
            dialog.showAndWait();

            // Recharger les données si le dialogue a été sauvegardé
            loadBatches();
            updateTableFooter();
        } catch (Exception e) {
            log.error("Erreur lors de l'ouverture du dialogue d'édition", e);
            DialogUtils.showError("Erreur", "Impossible d'ouvrir le dialogue d'édition: " + e.getMessage());
        }
    }

    /**
     * Supprime un lot après confirmation
     */
    private void handleDelete(Batch batch) {
        boolean confirmed = DialogUtils.showConfirmation(
            "Confirmation de suppression",
            "Êtes-vous sûr de vouloir supprimer le lot suivant ?\\n\\n" +
            "Numéro: " + batch.getBatchNumber() + "\\n" +
            "Produit: " + batch.getProduct().getName() + "\\n" +
            "Quantité restante: " + batch.getRemainingQuantity()
        );

        if (confirmed) {
            try {
                UUID productId = batch.getProduct().getId();
                batchService.deleteBatch(batch.getId());

                // Synchroniser le stock après suppression
                batchService.synchronizeStockForProduct(productId);

                batchesList.remove(batch);
                loadStatistics();
                updateTableFooter();

                DialogUtils.showSuccess("Succès", "Le lot a été supprimé avec succès !");
                log.info("Lot supprimé: {}", batch.getBatchNumber());
            } catch (Exception e) {
                log.error("Erreur lors de la suppression du lot", e);
                DialogUtils.showError("Erreur", "Impossible de supprimer le lot: " + e.getMessage());
            }
        }
    }

    /**
     * Met à jour le pied de tableau avec les statistiques
     */
    private void updateTableFooter() {
        int totalLots = batchesList.size();
        tableStatsLabel.setText("Total: " + totalLots + (totalLots > 1 ? " lots" : " lot"));

        String filterValue = filterComboBox.getValue();
        tableStatusLabel.setText(filterValue != null ? filterValue : "Tous les lots");
    }

    /**
     * Configure la recherche et le filtre
     */
    private void setupSearchFilter() {
        searchField.textProperty().addListener((obs, oldValue, newValue) -> applyFilter());
        filterComboBox.valueProperty().addListener((obs, oldValue, newValue) -> applyFilter());
    }

    /**
     * Applique le filtre de recherche
     */
    private void applyFilter() {
        String searchText = searchField.getText().toLowerCase();
        String filter = filterComboBox.getValue();

        try {
            List<Batch> allBatches = batchService.findAll();

            // Appliquer le filtre
            List<Batch> filteredBatches = allBatches.stream()
                .filter(batch -> {
                    // Filtre par texte
                    boolean matchesSearch = searchText.isEmpty() ||
                        batch.getBatchNumber().toLowerCase().contains(searchText) ||
                        (batch.getProduct() != null && batch.getProduct().getName().toLowerCase().contains(searchText));

                    // Filtre par catégorie
                    boolean matchesCategory = switch (filter) {
                        case "Actifs" -> batch.getStatus() == BatchStatus.ACTIVE && batch.getRemainingQuantity() > 0;
                        case "Expire bientôt (30j)" -> batch.isExpiringSoon(30) && batch.getStatus() == BatchStatus.ACTIVE;
                        case "Expire bientôt (7j)" -> batch.isExpiringSoon(7) && batch.getStatus() == BatchStatus.ACTIVE;
                        case "Expirés" -> batch.isExpired();
                        default -> true; // "Tous"
                    };

                    return matchesSearch && matchesCategory;
                })
                .toList();

            batchesList.clear();
            batchesList.addAll(filteredBatches);
            updateTableFooter();
        } catch (Exception e) {
            log.error("Erreur lors de l'application du filtre", e);
        }
    }
}
