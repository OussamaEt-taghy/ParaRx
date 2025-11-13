package oussama.pararx.controllers;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Inventory;
import oussama.pararx.enums.InventoryStatus;
import oussama.pararx.services.InventoryService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.io.IOException;
import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ResourceBundle;

/**
 * Contrôleur pour l'interface de gestion des inventaires
 */
@Slf4j
public class InventoryController implements Initializable {

    // ===== FXML Components =====
    @FXML private TextField searchField;
    @FXML private ComboBox<String> statusFilterComboBox;
    @FXML private Button addButton;

    // Stat Cards Labels
    @FXML private Label totalInventoriesLabel;
    @FXML private Label inProgressLabel;
    @FXML private Label completedLabel;
    @FXML private Label validatedLabel;

    // Table
    @FXML private TableView<Inventory> inventoriesTable;
    @FXML private TableColumn<Inventory, String> inventoryNumberColumn;
    @FXML private TableColumn<Inventory, String> inventoryDateColumn;
    @FXML private TableColumn<Inventory, String> statusColumn;
    @FXML private TableColumn<Inventory, Integer> itemsCountColumn;
    @FXML private TableColumn<Inventory, String> productsListColumn;
    @FXML private TableColumn<Inventory, String> createdAtColumn;
    @FXML private TableColumn<Inventory, String> updatedAtColumn;
    @FXML private TableColumn<Inventory, Void> actionsColumn;

    // Footer Labels
    @FXML private Label totalLabel;
    @FXML private Label filteredLabel;
    @FXML private Label statusLabel;

    // Pagination
    @FXML private Button prevButton;
    @FXML private Button nextButton;
    @FXML private HBox pageButtonsContainer;

    // ===== Services & Data =====
    private final InventoryService inventoryService;
    private final UserSession userSession;

    // Data - Pattern avec deux listes
    private final ObservableList<Inventory> inventories = FXCollections.observableArrayList();
    private ObservableList<Inventory> allInventories = FXCollections.observableArrayList();

    // ===== Pagination =====
    private int rowsPerPage = 10;
    private static final int MAX_PAGE_BUTTONS = 5;
    private int currentPage = 0;
    private int totalPages = 0;

    // ===== Date Formatter =====
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public InventoryController() {
        this.inventoryService = new InventoryService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== INITIALISATION INVENTORY CONTROLLER ===");

        setupTableColumns();
        setupSearchFilter();
        setupTableHeight();

        // Initialiser la table avec une liste vide
        inventoriesTable.setItems(inventories);

        // Initialiser le filtre de statut avec les items
        statusFilterComboBox.getItems().addAll("Tous", "En cours", "Terminés", "Validés");
        statusFilterComboBox.setValue("Tous");

        // Attendre que la scène soit complètement rendue avant de charger les données
        Platform.runLater(() -> {
            pauseAndLoad();
            Platform.runLater(() -> {
                calculateRowsPerPage();
            });
        });

        log.info("Inventory Controller initialisé avec succès");
    }

    /**
     * Pause brièvement pour permettre le rendu complet, puis charge les données
     */
    private void pauseAndLoad() {
        PauseTransition pause = new PauseTransition(Duration.millis(300));
        pause.setOnFinished(event -> loadInventories());
        pause.play();
    }

    /**
     * Configuration des colonnes du TableView
     */
    private void setupTableColumns() {
        // Colonne Numéro d'inventaire
        inventoryNumberColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleStringProperty(cellData.getValue().getInventoryNumber())
        );

        // Colonne Date
        inventoryDateColumn.setCellValueFactory(cellData -> {
            String date = cellData.getValue().getInventoryDate() != null
                ? cellData.getValue().getInventoryDate().format(DATE_FORMATTER)
                : "-";
            return new javafx.beans.property.SimpleStringProperty(date);
        });

        // Colonne Statut
        statusColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleStringProperty(getStatusLabel(cellData.getValue().getStatus()))
        );
        statusColumn.setCellFactory(column -> new TableCell<Inventory, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    setStyle("-fx-alignment: CENTER; -fx-font-weight: bold;");
                    // Colorer selon le statut
                    if (item.equals("En cours")) {
                        setStyle("-fx-text-fill: #F77F00; -fx-alignment: CENTER; -fx-font-weight: bold;");
                    } else if (item.equals("Terminé")) {
                        setStyle("-fx-text-fill: #0077B6; -fx-alignment: CENTER; -fx-font-weight: bold;");
                    } else if (item.equals("Validé")) {
                        setStyle("-fx-text-fill: #00A896; -fx-alignment: CENTER; -fx-font-weight: bold;");
                    }
                }
            }
        });

        // Colonne Nombre de produits
        itemsCountColumn.setCellValueFactory(cellData -> {
            int count = cellData.getValue().getInventoryLines() != null
                ? cellData.getValue().getInventoryLines().size()
                : 0;
            return new javafx.beans.property.SimpleIntegerProperty(count).asObject();
        });
        itemsCountColumn.setCellFactory(column -> new TableCell<Inventory, Integer>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(String.valueOf(item));
                    setStyle("-fx-alignment: CENTER;");
                }
            }
        });

        // Colonne Liste des produits
        productsListColumn.setCellValueFactory(cellData -> {
            Inventory inventory = cellData.getValue();
            if (inventory.getInventoryLines() == null || inventory.getInventoryLines().isEmpty()) {
                return new javafx.beans.property.SimpleStringProperty("-");
            }

            // Récupérer les noms des produits et les joindre
            String productNames = inventory.getInventoryLines().stream()
                .map(line -> line.getProduct() != null ? line.getProduct().getName() : "?")
                .limit(5) // Limiter à 5 produits maximum
                .collect(java.util.stream.Collectors.joining(", "));

            // Si plus de 5 produits, ajouter "..."
            if (inventory.getInventoryLines().size() > 5) {
                productNames += "...";
            }

            return new javafx.beans.property.SimpleStringProperty(productNames);
        });
        productsListColumn.setCellFactory(column -> new TableCell<Inventory, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setTooltip(null);
                } else {
                    setText(item);
                    setStyle("-fx-text-fill: #475569;");

                    // Créer un tooltip avec le texte complet
                    Tooltip tooltip = new Tooltip(item);
                    tooltip.setWrapText(true);
                    tooltip.setMaxWidth(400);
                    setTooltip(tooltip);
                }
            }
        });

        // Colonne Créé le
        createdAtColumn.setCellValueFactory(cellData -> {
            String date = cellData.getValue().getCreatedAt() != null
                ? cellData.getValue().getCreatedAt().format(DATE_FORMATTER)
                : "-";
            return new javafx.beans.property.SimpleStringProperty(date);
        });

        // Colonne Dernière MAJ
        updatedAtColumn.setCellValueFactory(cellData -> {
            String date = cellData.getValue().getUpdatedAt() != null
                ? cellData.getValue().getUpdatedAt().format(DATE_FORMATTER)
                : (cellData.getValue().getCreatedAt() != null
                    ? cellData.getValue().getCreatedAt().format(DATE_FORMATTER)
                    : "-");
            return new javafx.beans.property.SimpleStringProperty(date);
        });

        // Colonne Actions avec boutons
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button viewButton = createActionButton("mdi2e-eye", "#0077B6", "Voir");
            private final Button completeButton = createActionButton("mdi2c-check", "#00A896", "Terminer");
            private final Button validateButton = createActionButton("mdi2c-check-decagram", "#02C39A", "Valider");
            private final Button deleteButton = createActionButton("mdi2d-delete", "#D62828", "Supprimer");
            private final HBox actionBox = new HBox(6);

            {
                actionBox.setAlignment(Pos.CENTER);

                viewButton.setOnAction(event -> {
                    Inventory inventory = getTableView().getItems().get(getIndex());
                    handleViewInventory(inventory);
                });

                completeButton.setOnAction(event -> {
                    Inventory inventory = getTableView().getItems().get(getIndex());
                    handleCompleteInventory(inventory);
                });

                validateButton.setOnAction(event -> {
                    Inventory inventory = getTableView().getItems().get(getIndex());
                    handleValidateInventory(inventory);
                });

                deleteButton.setOnAction(event -> {
                    Inventory inventory = getTableView().getItems().get(getIndex());
                    handleDeleteInventory(inventory);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    Inventory inventory = getTableView().getItems().get(getIndex());
                    actionBox.getChildren().clear();

                    // Toujours afficher le bouton View
                    actionBox.getChildren().add(viewButton);

                    // Afficher Complete si en cours
                    if (inventory.getStatus() == InventoryStatus.IN_PROGRESS) {
                        actionBox.getChildren().add(completeButton);
                    }

                    // Afficher Validate si terminé
                    if (inventory.getStatus() == InventoryStatus.COMPLETED) {
                        actionBox.getChildren().add(validateButton);
                    }

                    // Afficher Delete si pas validé
                    if (inventory.getStatus() != InventoryStatus.VALIDATED) {
                        actionBox.getChildren().add(deleteButton);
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

    private String getStatusLabel(InventoryStatus status) {
        return switch (status) {
            case IN_PROGRESS -> "En cours";
            case COMPLETED -> "Terminé";
            case VALIDATED -> "Validé";
        };
    }

    /**
     * Configuration du filtre de recherche
     */
    private void setupSearchFilter() {
        searchField.textProperty().addListener((observable, oldValue, newValue) -> {
            handleSearch();
        });
    }

    /**
     * Gestion de la recherche et filtres
     */
    @FXML
    private void handleSearch() {
        applyFiltersAndReload();
    }

    @FXML
    private void handleStatusFilterChange() {
        applyFiltersAndReload();
    }

    /**
     * Applique les filtres et recharge les données
     */
    private void applyFiltersAndReload() {
        try {
            statusLabel.setText("Chargement...");

            List<Inventory> inventoryList = inventoryService.getAllInventories();

            // Filtrer par statut
            String statusFilter = statusFilterComboBox.getValue();
            if (statusFilter != null && !statusFilter.equals("Tous")) {
                inventoryList = inventoryList.stream()
                    .filter(inventory -> matchesStatusFilter(inventory.getStatus(), statusFilter))
                    .toList();
            }

            // Filtrer par recherche (numéro d'inventaire uniquement)
            String searchText = searchField.getText();
            if (searchText != null && !searchText.trim().isEmpty()) {
                String searchLower = searchText.toLowerCase().trim();
                inventoryList = inventoryList.stream()
                    .filter(inventory ->
                        inventory.getInventoryNumber().toLowerCase().contains(searchLower)
                    )
                    .toList();
            }

            allInventories.clear();
            allInventories.addAll(inventoryList);

            updatePagination();
            updateStats();

            statusLabel.setText("Prêt - " + allInventories.size() + " inventaire(s) chargé(s)");
            log.info("Chargement de {} inventaires", allInventories.size());
        } catch (Exception e) {
            log.error("Erreur lors du chargement des inventaires", e);
            DialogUtils.showError("Erreur", "Impossible de charger les inventaires: " + e.getMessage());
            statusLabel.setText("Erreur de chargement");
        }
    }

    private boolean matchesStatusFilter(InventoryStatus status, String filter) {
        return switch (filter) {
            case "En cours" -> status == InventoryStatus.IN_PROGRESS;
            case "Terminés" -> status == InventoryStatus.COMPLETED;
            case "Validés" -> status == InventoryStatus.VALIDATED;
            default -> true;
        };
    }

    /**
     * Configure la hauteur responsive de la table
     */
    private void setupTableHeight() {
        double rowHeight = 50;
        inventoriesTable.setFixedCellSize(rowHeight);

        inventoriesTable.heightProperty().addListener((obs, oldHeight, newHeight) -> {
            if (newHeight.doubleValue() > 100) {
                calculateRowsPerPage();
            }
        });
    }

    /**
     * Calcule dynamiquement le nombre de lignes par page
     */
    private void calculateRowsPerPage() {
        double tableHeight = inventoriesTable.getHeight();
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
        totalPages = (int) Math.ceil((double) allInventories.size() / rowsPerPage);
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
        int toIndex = Math.min(fromIndex + rowsPerPage, allInventories.size());

        if (allInventories.isEmpty()) {
            inventories.clear();
        } else {
            inventories.clear();
            for (int i = fromIndex; i < toIndex; i++) {
                inventories.add(allInventories.get(i));
            }
        }

        inventoriesTable.setItems(inventories);
        inventoriesTable.refresh();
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
     * Met à jour la pagination
     */
    private void updatePagination() {
        currentPage = 0;
        updatePaginationButtons();
    }

    @FXML
    private void handlePreviousPage() {
        if (currentPage > 0) {
            goToPage(currentPage - 1);
        }
    }

    @FXML
    private void handleNextPage() {
        if (currentPage < totalPages - 1) {
            goToPage(currentPage + 1);
        }
    }

    /**
     * Charge les inventaires
     */
    private void loadInventories() {
        applyFiltersAndReload();
    }

    /**
     * Met à jour les statistiques
     */
    private void updateStats() {
        int total = allInventories.size();
        long inProgress = allInventories.stream()
            .filter(i -> i.getStatus() == InventoryStatus.IN_PROGRESS)
            .count();
        long completed = allInventories.stream()
            .filter(i -> i.getStatus() == InventoryStatus.COMPLETED)
            .count();
        long validated = allInventories.stream()
            .filter(i -> i.getStatus() == InventoryStatus.VALIDATED)
            .count();

        totalInventoriesLabel.setText(String.valueOf(total));
        inProgressLabel.setText(String.valueOf(inProgress));
        completedLabel.setText(String.valueOf(completed));
        validatedLabel.setText(String.valueOf(validated));

        totalLabel.setText(String.format("Total: %d inventaire%s", total, total > 1 ? "s" : ""));
        filteredLabel.setText(String.format("Affichés: %d", inventories.size()));
    }

    /**
     * Gère la création d'un nouvel inventaire
     */
    @FXML
    private void handleCreateInventory() {
        log.info("Création d'un nouvel inventaire");

        if (DialogUtils.showConfirmation("Nouvel Inventaire",
            "Voulez-vous créer un nouvel inventaire ? \n\nVous pourrez ensuite ajouter des produits et comptabiliser les quantités.")) {

            try {
                String currentUser = userSession.getCurrentUserFullName();
                Inventory newInventory = inventoryService.createInventory(currentUser);

                loadInventories();

                DialogUtils.showSuccess("Inventaire créé",
                    String.format("L'inventaire %s a été créé avec succès !\n\nVous pouvez maintenant ajouter des produits.",
                        newInventory.getInventoryNumber()));
                log.info("Inventaire créé: {}", newInventory.getInventoryNumber());
            } catch (Exception e) {
                log.error("Erreur lors de la création de l'inventaire", e);
                DialogUtils.showError("Erreur de création", e.getMessage());
            }
        }
    }

    /**
     * Gère l'affichage d'un inventaire
     */
    private void handleViewInventory(Inventory inventory) {
        log.info("Affichage de l'inventaire: {}", inventory.getInventoryNumber());

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/inventory-details-dialog.fxml"));
            Parent root = loader.load();

            InventoryDetailsController controller = loader.getController();
            controller.setInventory(inventory);

            Stage dialogStage = new Stage();
            dialogStage.setTitle("Détails de l'inventaire - " + inventory.getInventoryNumber());
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setScene(new Scene(root));

            // Recharger après fermeture (si des produits ont été ajoutés)
            dialogStage.setOnHidden(e -> loadInventories());

            dialogStage.showAndWait();
        } catch (IOException e) {
            log.error("Erreur lors de l'ouverture des détails de l'inventaire", e);
            DialogUtils.showError("Erreur", "Impossible d'ouvrir les détails: " + e.getMessage());
        }
    }

    /**
     * Gère la finalisation d'un inventaire
     */
    private void handleCompleteInventory(Inventory inventory) {
        log.info("Finalisation de l'inventaire: {}", inventory.getInventoryNumber());

        if (inventory.getStatus() != InventoryStatus.IN_PROGRESS) {
            DialogUtils.showWarning("Action impossible",
                "Seuls les inventaires en cours peuvent être finalisés.");
            return;
        }

        if (DialogUtils.showConfirmation("Terminer l'inventaire",
            String.format("Voulez-vous terminer l'inventaire %s ?\n\nVous ne pourrez plus ajouter de produits.",
                inventory.getInventoryNumber()))) {

            try {
                String currentUser = userSession.getCurrentUserFullName();
                inventoryService.completeInventory(inventory.getId(), currentUser);

                loadInventories();

                DialogUtils.showSuccess("Inventaire terminé",
                    "L'inventaire a été finalisé avec succès !");
                log.info("Inventaire finalisé: {}", inventory.getInventoryNumber());
            } catch (Exception e) {
                log.error("Erreur lors de la finalisation de l'inventaire", e);
                DialogUtils.showError("Erreur", e.getMessage());
            }
        }
    }

    /**
     * Gère la validation d'un inventaire
     */
    private void handleValidateInventory(Inventory inventory) {
        log.info("Validation de l'inventaire: {}", inventory.getInventoryNumber());

        if (inventory.getStatus() != InventoryStatus.COMPLETED) {
            DialogUtils.showWarning("Action impossible",
                "Seuls les inventaires terminés peuvent être validés.");
            return;
        }

        if (DialogUtils.showConfirmation("Valider l'inventaire",
            String.format("Voulez-vous valider l'inventaire %s ?\n\n" +
                "ATTENTION : Cette action va mettre à jour tous les stocks selon les quantités comptées.\n" +
                "Cette opération est IRRÉVERSIBLE.",
                inventory.getInventoryNumber()))) {

            try {
                String currentUser = userSession.getCurrentUserFullName();
                inventoryService.validateInventory(inventory.getId(), currentUser);

                loadInventories();

                DialogUtils.showSuccess("Inventaire validé",
                    "L'inventaire a été validé et les stocks ont été mis à jour !");
                log.info("Inventaire validé: {}", inventory.getInventoryNumber());
            } catch (Exception e) {
                log.error("Erreur lors de la validation de l'inventaire", e);
                DialogUtils.showError("Erreur", e.getMessage());
            }
        }
    }

    /**
     * Gère la suppression d'un inventaire
     */
    private void handleDeleteInventory(Inventory inventory) {
        log.info("Suppression de l'inventaire: {}", inventory.getInventoryNumber());

        if (inventory.getStatus() == InventoryStatus.VALIDATED) {
            DialogUtils.showWarning("Suppression impossible",
                "Impossible de supprimer un inventaire validé.");
            return;
        }

        if (DialogUtils.showDeleteConfirmation(inventory.getInventoryNumber())) {
            try {
                inventoryService.deleteInventory(inventory.getId());

                allInventories.remove(inventory);
                inventories.remove(inventory);

                updatePagination();
                updateStats();

                DialogUtils.showSuccess("Suppression réussie",
                    "L'inventaire a été supprimé avec succès.");
                log.info("Inventaire supprimé: {}", inventory.getInventoryNumber());
            } catch (Exception e) {
                log.error("Erreur lors de la suppression de l'inventaire", e);
                DialogUtils.showError("Erreur de suppression", e.getMessage());
            }
        }
    }
}
