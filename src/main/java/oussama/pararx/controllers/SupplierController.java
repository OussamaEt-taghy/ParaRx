package oussama.pararx.controllers;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.util.Duration;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Supplier;
import oussama.pararx.services.SupplierService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

@Slf4j
public class SupplierController implements Initializable {

    // ===== FXML Components =====
    @FXML private TextField searchField;
    @FXML private Button addButton;

    // Stat Cards Labels
    @FXML private Label totalSuppliersLabel;
    @FXML private Label activeSuppliersLabel;
    @FXML private Label totalProductsLabel;

    @FXML private TableView<Supplier> suppliersTable;
    @FXML private TableColumn<Supplier, String> nameColumn;
    @FXML private TableColumn<Supplier, String> phoneColumn;
    @FXML private TableColumn<Supplier, String> addressColumn;
    @FXML private TableColumn<Supplier, Integer> productCountColumn;
    @FXML private TableColumn<Supplier, String> statusColumn;
    @FXML private TableColumn<Supplier, String> createdAtColumn;
    @FXML private TableColumn<Supplier, String> updatedAtColumn;
    @FXML private TableColumn<Supplier, Void> actionsColumn;

    // Footer Labels
    @FXML private Label totalLabel;
    @FXML private Label filteredLabel;
    @FXML private Label statusLabel;

    @FXML private Button prevButton;
    @FXML private Button nextButton;
    @FXML private HBox pageButtonsContainer;

    // ===== Services & Data =====
    private final SupplierService supplierService;
    private final UserSession userSession;

    // Data - Utiliser le pattern de SalesHistoryController avec deux listes distinctes
    private final ObservableList<Supplier> suppliers = FXCollections.observableArrayList();
    private ObservableList<Supplier> allSuppliers = FXCollections.observableArrayList();

    // ===== Pagination =====
    private int rowsPerPage = 10;
    private static final int MAX_PAGE_BUTTONS = 5;
    private int currentPage = 0;
    private int totalPages = 0;

    // ===== Date Formatter =====
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public SupplierController() {
        this.supplierService = new SupplierService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== INITIALISATION SUPPLIER CONTROLLER ===");

        setupTableColumns();
        setupSearchFilter();
        setupTableHeight();

        // Initialiser la table avec une liste vide
        suppliersTable.setItems(suppliers);

        // Attendre que la scène soit complètement rendue avant de charger les données
        Platform.runLater(() -> {
            pauseAndLoad();
            // Calculer le nombre de lignes après le rendu
            Platform.runLater(() -> {
                calculateRowsPerPage();
            });
        });

        log.info("Supplier Controller initialisé avec succès");
    }

    /**
     * Pause brièvement pour permettre le rendu complet, puis charge les données
     */
    private void pauseAndLoad() {
        PauseTransition pause = new PauseTransition(Duration.millis(300));
        pause.setOnFinished(event -> loadSuppliers());
        pause.play();
    }

    /**
     * Configuration des colonnes du TableView
     */
    private void setupTableColumns() {
        // Colonne Nom
        nameColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(cellData.getValue().getName())
        );

        // Colonne Téléphone
        phoneColumn.setCellValueFactory(cellData -> {
            String phone = cellData.getValue().getPhone();
            return new SimpleStringProperty(phone != null && !phone.isEmpty() ? phone : "-");
        });

        // Colonne Adresse
        addressColumn.setCellValueFactory(cellData -> {
            String address = cellData.getValue().getAddress();
            return new SimpleStringProperty(address != null && !address.isEmpty() ? address : "-");
        });

        // Colonne Product Count
        productCountColumn.setCellValueFactory(cellData -> {
            int count = cellData.getValue().getProducts() != null
                ? cellData.getValue().getProducts().size()
                : 0;
            return new javafx.beans.property.SimpleIntegerProperty(count).asObject();
        });
        productCountColumn.setStyle("-fx-alignment: CENTER;");

        // Colonne Status
        statusColumn.setCellValueFactory(cellData -> {
            String status = cellData.getValue().getIsActive() ? "Actif" : "Inactif";
            return new SimpleStringProperty(status);
        });
        statusColumn.setCellFactory(column -> new TableCell<Supplier, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if (item.equals("Actif")) {
                        setStyle("-fx-text-fill: #00A896; -fx-alignment: CENTER; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-text-fill: #94A3B8; -fx-alignment: CENTER; -fx-font-weight: bold;");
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

        // Colonne Date Mise à Jour
        updatedAtColumn.setCellValueFactory(cellData -> {
            String date = cellData.getValue().getUpdatedAt() != null
                ? cellData.getValue().getUpdatedAt().format(DATE_FORMATTER)
                : "-";
            return new SimpleStringProperty(date);
        });

        // Colonne Actions avec boutons Edit, Toggle Status & Delete
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button editButton = createActionButton("mdi2p-pencil", "#0077B6", "Modifier");
            private final Button toggleButton = createActionButton("mdi2p-power", "#F59E0B", "Activer/Désactiver");
            private final Button deleteButton = createActionButton("mdi2d-delete", "#D62828", "Supprimer");
            private final HBox actionBox = new HBox(6, editButton, toggleButton, deleteButton);

            {
                actionBox.setAlignment(Pos.CENTER);

                editButton.setOnAction(event -> {
                    Supplier supplier = getTableView().getItems().get(getIndex());
                    handleEditSupplier(supplier);
                });

                toggleButton.setOnAction(event -> {
                    Supplier supplier = getTableView().getItems().get(getIndex());
                    handleToggleSupplierStatus(supplier);
                });

                deleteButton.setOnAction(event -> {
                    Supplier supplier = getTableView().getItems().get(getIndex());
                    handleDeleteSupplier(supplier);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    // Mettre à jour l'icône du bouton toggle selon le statut
                    Supplier supplier = getTableView().getItems().get(getIndex());
                    FontIcon toggleIcon = (FontIcon) toggleButton.getGraphic();
                    if (supplier.getIsActive()) {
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
        // Listener sur le champ de recherche
        searchField.textProperty().addListener((observable, oldValue, newValue) -> {
            handleSearch();
        });
    }

    /**
     * Gestion de la recherche
     */
    @FXML
    private void handleSearch() {
        String searchText = searchField.getText();

        if (searchText == null || searchText.trim().isEmpty()) {
            // Pas de filtre, afficher tous les fournisseurs
            allSuppliers.setAll(getAllSuppliersFromService());
        } else {
            // Filtrer les fournisseurs
            String searchLower = searchText.toLowerCase().trim();
            List<Supplier> allFromService = getAllSuppliersFromService();
            List<Supplier> filtered = allFromService.stream()
                .filter(supplier ->
                    supplier.getName().toLowerCase().contains(searchLower) ||
                    (supplier.getPhone() != null && supplier.getPhone().toLowerCase().contains(searchLower)) ||
                    (supplier.getAddress() != null && supplier.getAddress().toLowerCase().contains(searchLower))
                )
                .toList();
            allSuppliers.setAll(filtered);
        }

        updatePagination();
        updateStats();
    }

    /**
     * Cache pour éviter de recharger depuis la base à chaque recherche
     */
    private List<Supplier> cachedSuppliers = null;

    private List<Supplier> getAllSuppliersFromService() {
        if (cachedSuppliers == null) {
            cachedSuppliers = supplierService.getAllSuppliers();
        }
        return cachedSuppliers;
    }

    /**
     * Configure la hauteur responsive de la table
     */
    private void setupTableHeight() {
        double rowHeight = 50;
        suppliersTable.setFixedCellSize(rowHeight);

        suppliersTable.heightProperty().addListener((obs, oldHeight, newHeight) -> {
            if (newHeight.doubleValue() > 100) {
                calculateRowsPerPage();
            }
        });
    }

    /**
     * Calcule dynamiquement le nombre de lignes par page selon la hauteur de la table
     */
    private void calculateRowsPerPage() {
        double tableHeight = suppliersTable.getHeight();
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
        totalPages = (int) Math.ceil((double) allSuppliers.size() / rowsPerPage);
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
        int toIndex = Math.min(fromIndex + rowsPerPage, allSuppliers.size());

        if (allSuppliers.isEmpty()) {
            suppliers.clear();
        } else {
            suppliers.clear();
            for (int i = fromIndex; i < toIndex; i++) {
                suppliers.add(allSuppliers.get(i));
            }
        }

        suppliersTable.setItems(suppliers);
        suppliersTable.refresh();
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
        int newTotalPages = (int) Math.ceil((double) allSuppliers.size() / rowsPerPage);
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
     * Charge les fournisseurs depuis la base de données
     */
    private void loadSuppliers() {
        try {
            statusLabel.setText("Chargement...");

            List<Supplier> suppliersList = supplierService.getAllSuppliers();
            cachedSuppliers = suppliersList; // Mettre en cache
            allSuppliers.clear();
            allSuppliers.addAll(suppliersList);

            updatePagination();
            updateStats();

            statusLabel.setText("Prêt - " + allSuppliers.size() + " fournisseur(s) chargé(s)");
            log.info("Fournisseurs chargés: {}", suppliersList.size());
        } catch (Exception e) {
            log.error("Erreur lors du chargement des fournisseurs", e);
            DialogUtils.showError("Erreur de chargement", "Impossible de charger les fournisseurs: " + e.getMessage());
            statusLabel.setText("Erreur de chargement");
        }
    }

    /**
     * Met à jour les statistiques (total, actifs, inactifs)
     */
    private void updateStats() {
        int total = allSuppliers.size();
        long activeCount = allSuppliers.stream().mapToLong(s -> s.getIsActive() ? 1 : 0).sum();

        // Compter le nombre total de produits fournis par tous les fournisseurs
        int totalProducts = allSuppliers.stream()
            .mapToInt(s -> s.getProducts() != null ? s.getProducts().size() : 0)
            .sum();

        // Mettre à jour les cartes de statistiques
        totalSuppliersLabel.setText(String.valueOf(total));
        activeSuppliersLabel.setText(String.valueOf(activeCount));
        totalProductsLabel.setText(String.valueOf(totalProducts));

        // Mettre à jour les labels du footer
        totalLabel.setText(String.format("Total: %d fournisseur%s", total, total > 1 ? "s" : ""));
        filteredLabel.setText(String.format("Affichés: %d", suppliers.size()));
    }

    /**
     * Gère l'ajout d'un nouveau fournisseur
     */
    @FXML
    private void handleAddSupplier() {
        log.info("Ouverture du dialogue d'ajout de fournisseur");

        Dialog<Supplier> dialog = createSupplierDialog("Ajouter un Fournisseur", null);
        Optional<Supplier> result = dialog.showAndWait();

        result.ifPresent(supplier -> {
            try {
                String currentUser = userSession.getCurrentUserFullName();

                Supplier newSupplier = supplierService.createSupplier(
                    supplier.getName(),
                    supplier.getPhone(),
                    supplier.getAddress(),
                    currentUser
                );

                // Ajouter à la liste cachée et recharger
                cachedSuppliers = null; // Invalider le cache
                loadSuppliers();

                DialogUtils.showSuccess("Succès", "Le fournisseur '" + newSupplier.getName() + "' a été créé avec succès !");
                log.info("Fournisseur créé: {}", newSupplier.getName());
            } catch (Exception e) {
                log.error("Erreur lors de la création du fournisseur", e);
                DialogUtils.showError("Erreur de création", e.getMessage());
            }
        });
    }

    /**
     * Gère la modification d'un fournisseur
     */
    private void handleEditSupplier(Supplier supplier) {
        log.info("Ouverture du dialogue d'édition pour: {}", supplier.getName());

        Dialog<Supplier> dialog = createSupplierDialog("Modifier le Fournisseur", supplier);
        Optional<Supplier> result = dialog.showAndWait();

        result.ifPresent(updatedData -> {
            try {
                String currentUser = userSession.getCurrentUserFullName();

                Supplier updatedSupplier = supplierService.updateSupplier(
                    supplier.getId(),
                    updatedData.getName(),
                    updatedData.getPhone(),
                    updatedData.getAddress(),
                    currentUser
                );

                // Mettre à jour l'objet local dans les deux listes
                supplier.setName(updatedSupplier.getName());
                supplier.setPhone(updatedSupplier.getPhone());
                supplier.setAddress(updatedSupplier.getAddress());
                supplier.setUpdatedAt(updatedSupplier.getUpdatedAt());
                supplier.setUpdatedBy(updatedSupplier.getUpdatedBy());

                // Trouver et mettre à jour dans allSuppliers aussi
                for (Supplier s : allSuppliers) {
                    if (s.getId().equals(supplier.getId())) {
                        s.setName(updatedSupplier.getName());
                        s.setPhone(updatedSupplier.getPhone());
                        s.setAddress(updatedSupplier.getAddress());
                        s.setUpdatedAt(updatedSupplier.getUpdatedAt());
                        s.setUpdatedBy(updatedSupplier.getUpdatedBy());
                        break;
                    }
                }

                // Mettre à jour le cache
                if (cachedSuppliers != null) {
                    for (Supplier s : cachedSuppliers) {
                        if (s.getId().equals(supplier.getId())) {
                            s.setName(updatedSupplier.getName());
                            s.setPhone(updatedSupplier.getPhone());
                            s.setAddress(updatedSupplier.getAddress());
                            s.setUpdatedAt(updatedSupplier.getUpdatedAt());
                            s.setUpdatedBy(updatedSupplier.getUpdatedBy());
                            break;
                        }
                    }
                }

                suppliersTable.refresh();
                updateStats();

                DialogUtils.showSuccess("Mise à jour réussie", "Le fournisseur '" + updatedData.getName() + "' a été modifié avec succès !");
                log.info("Fournisseur modifié: {}", supplier.getName());
            } catch (Exception e) {
                log.error("Erreur lors de la modification du fournisseur", e);
                DialogUtils.showError("Erreur de modification", e.getMessage());
            }
        });
    }

    /**
     * Gère l'activation/désactivation d'un fournisseur
     */
    private void handleToggleSupplierStatus(Supplier supplier) {
        log.info("Toggle status pour: {}", supplier.getName());

        String action = supplier.getIsActive() ? "désactiver" : "activer";
        String message = String.format("Êtes-vous sûr de vouloir %s le fournisseur '%s' ?", action, supplier.getName());

        if (DialogUtils.showConfirmation("Confirmation", message)) {
            try {
                String currentUser = userSession.getCurrentUserFullName();
                Supplier updatedSupplier = supplierService.toggleSupplierStatus(supplier.getId(), currentUser);

                // Mettre à jour l'objet local dans les deux listes
                supplier.setIsActive(updatedSupplier.getIsActive());
                supplier.setUpdatedAt(updatedSupplier.getUpdatedAt());
                supplier.setUpdatedBy(updatedSupplier.getUpdatedBy());

                // Trouver et mettre à jour dans allSuppliers aussi
                for (Supplier s : allSuppliers) {
                    if (s.getId().equals(supplier.getId())) {
                        s.setIsActive(updatedSupplier.getIsActive());
                        s.setUpdatedAt(updatedSupplier.getUpdatedAt());
                        s.setUpdatedBy(updatedSupplier.getUpdatedBy());
                        break;
                    }
                }

                // Mettre à jour le cache
                if (cachedSuppliers != null) {
                    for (Supplier s : cachedSuppliers) {
                        if (s.getId().equals(supplier.getId())) {
                            s.setIsActive(updatedSupplier.getIsActive());
                            s.setUpdatedAt(updatedSupplier.getUpdatedAt());
                            s.setUpdatedBy(updatedSupplier.getUpdatedBy());
                            break;
                        }
                    }
                }

                suppliersTable.refresh();
                updateStats();

                String statusText = updatedSupplier.getIsActive() ? "activé" : "désactivé";
                DialogUtils.showSuccess("Statut modifié", "Le fournisseur '" + supplier.getName() + "' a été " + statusText + " avec succès !");
                log.info("Statut du fournisseur modifié: {} -> {}", supplier.getName(), updatedSupplier.getIsActive());
            } catch (Exception e) {
                log.error("Erreur lors de la modification du statut du fournisseur", e);
                DialogUtils.showError("Erreur", "Une erreur est survenue lors de la modification du statut : " + e.getMessage());
            }
        }
    }

    /**
     * Gère la suppression d'un fournisseur
     */
    private void handleDeleteSupplier(Supplier supplier) {
        log.info("Tentative de suppression du fournisseur: {}", supplier.getName());

        // Vérifier si le fournisseur peut être supprimé
        if (!supplierService.canDeleteSupplier(supplier.getId())) {
            DialogUtils.showWarning("Suppression impossible",
                "Ce fournisseur ne peut pas être supprimé car il a des produits associés. " +
                "Vous pouvez le désactiver à la place.");
            return;
        }

        if (DialogUtils.showDeleteConfirmation(supplier.getName())) {
            try {
                supplierService.deleteSupplier(supplier.getId());

                // Supprimer de toutes les listes
                allSuppliers.remove(supplier);
                suppliers.remove(supplier);
                if (cachedSuppliers != null) {
                    cachedSuppliers.remove(supplier);
                }

                refreshPagination();
                updateStats();

                DialogUtils.showSuccess("Suppression réussie", "Le fournisseur '" + supplier.getName() + "' a été supprimé avec succès.");
                log.info("Fournisseur supprimé: {}", supplier.getName());
            } catch (IllegalStateException e) {
                DialogUtils.showWarning("Suppression impossible", e.getMessage());
                log.warn("Impossible de supprimer le fournisseur: {}", e.getMessage());
            } catch (Exception e) {
                log.error("Erreur lors de la suppression du fournisseur", e);
                DialogUtils.showError("Erreur de suppression", "Une erreur est survenue lors de la suppression : " + e.getMessage());
            }
        }
    }

    /**
     * Crée un dialogue pour ajouter/modifier un fournisseur
     */
    private Dialog<Supplier> createSupplierDialog(String title, Supplier supplier) {
        try {
            Dialog<Supplier> dialog = new Dialog<>();
            dialog.setTitle(title);

            // Charger le FXML personnalisé
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/supplier-dialog.fxml"));
            javafx.scene.Parent dialogContent = loader.load();

            // Récupérer les composants du dialogue
            TextField nameField = (TextField) dialogContent.lookup("#nameField");
            TextField phoneField = (TextField) dialogContent.lookup("#phoneField");
            TextArea addressField = (TextArea) dialogContent.lookup("#addressField");
            Label dialogTitle = (Label) dialogContent.lookup("#dialogTitle");
            Label dialogSubtitle = (Label) dialogContent.lookup("#dialogSubtitle");
            HBox errorContainer = (HBox) dialogContent.lookup("#errorContainer");
            Label errorLabel = (Label) dialogContent.lookup("#errorLabel");
            Button saveButton = (Button) dialogContent.lookup("#saveButton");
            Button cancelButton = (Button) dialogContent.lookup("#cancelButton");

            // Le saveButtonText est à l'intérieur du graphic du saveButton
            Label saveButtonText = (Label) saveButton.getGraphic().lookup("#saveButtonText");

            // Configurer le titre
            if (supplier != null) {
                dialogTitle.setText("Modifier le Fournisseur");
                dialogSubtitle.setText("Modifiez les informations du fournisseur");
                saveButtonText.setText("Mettre à jour");
                nameField.setText(supplier.getName());
                if (supplier.getPhone() != null) {
                    phoneField.setText(supplier.getPhone());
                }
                if (supplier.getAddress() != null) {
                    addressField.setText(supplier.getAddress());
                }
            }

            // Ajouter le contenu au dialogue
            dialog.getDialogPane().setContent(dialogContent);

            // Appliquer le CSS
            dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/oussama/pararx/css/admin-styles.css").toExternalForm()
            );

            // Boutons
            ButtonType saveButtonType = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
            ButtonType cancelButtonType = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
            dialog.getDialogPane().getButtonTypes().addAll(saveButtonType, cancelButtonType);

            // Cacher les boutons par défaut et utiliser les nôtres
            dialog.getDialogPane().lookupButton(saveButtonType).setVisible(false);
            dialog.getDialogPane().lookupButton(cancelButtonType).setVisible(false);

            // Validation en temps réel
            nameField.textProperty().addListener((observable, oldValue, newValue) -> {
                if (newValue.trim().isEmpty()) {
                    errorContainer.setManaged(true);
                    errorContainer.setVisible(true);
                    errorLabel.setText("Le nom du fournisseur est obligatoire");
                    saveButton.setDisable(true);
                } else {
                    errorContainer.setManaged(false);
                    errorContainer.setVisible(false);
                    saveButton.setDisable(false);
                }
            });

            // Actions des boutons
            final boolean[] resultReady = {false};
            saveButton.setOnAction(e -> {
                if (!nameField.getText().trim().isEmpty()) {
                    resultReady[0] = true;
                    dialog.setResult(null);
                    dialog.close();
                }
            });

            cancelButton.setOnAction(e -> {
                dialog.setResult(null);
                dialog.close();
            });

            // Focus sur le champ nom
            Platform.runLater(nameField::requestFocus);

            // Initial validation
            if (supplier == null || supplier.getName() == null || supplier.getName().isEmpty()) {
                saveButton.setDisable(true);
            }

            // Conversion du résultat
            dialog.setResultConverter(dialogButton -> {
                if (resultReady[0]) {
                    Supplier result = new Supplier();
                    if (supplier != null) {
                        result.setId(supplier.getId());
                    }
                    result.setName(nameField.getText().trim());
                    result.setPhone(phoneField.getText().trim().isEmpty() ? null : phoneField.getText().trim());
                    result.setAddress(addressField.getText().trim().isEmpty() ? null : addressField.getText().trim());
                    return result;
                }
                return null;
            });

            return dialog;
        } catch (Exception e) {
            log.error("Erreur lors de la création du dialogue", e);
            e.printStackTrace();
            return createSimpleSupplierDialog(title, supplier);
        }
    }

    /**
     * Dialogue simple en cas d'erreur de chargement du FXML
     */
    private Dialog<Supplier> createSimpleSupplierDialog(String title, Supplier supplier) {
        Dialog<Supplier> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(supplier == null ? "Nouveau fournisseur" : "Modifier le fournisseur");

        ButtonType okButtonType = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(okButtonType, ButtonType.CANCEL);

        TextField nameField = new TextField();
        nameField.setPromptText("Nom du fournisseur");
        if (supplier != null) nameField.setText(supplier.getName());

        TextField phoneField = new TextField();
        phoneField.setPromptText("Téléphone (optionnel)");
        if (supplier != null && supplier.getPhone() != null) {
            phoneField.setText(supplier.getPhone());
        }

        TextField addressField = new TextField();
        addressField.setPromptText("Adresse (optionnel)");
        if (supplier != null && supplier.getAddress() != null) {
            addressField.setText(supplier.getAddress());
        }

        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new javafx.geometry.Insets(20, 150, 10, 10));

        grid.add(new Label("Nom:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Téléphone:"), 0, 1);
        grid.add(phoneField, 1, 1);
        grid.add(new Label("Adresse:"), 0, 2);
        grid.add(addressField, 1, 2);

        dialog.getDialogPane().setContent(grid);
        Platform.runLater(nameField::requestFocus);

        javafx.scene.Node okButton = dialog.getDialogPane().lookupButton(okButtonType);
        okButton.setDisable(true);

        nameField.textProperty().addListener((observable, oldValue, newValue) -> {
            okButton.setDisable(newValue.trim().isEmpty());
        });

        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == okButtonType) {
                Supplier result = new Supplier();
                if (supplier != null) {
                    result.setId(supplier.getId());
                }
                result.setName(nameField.getText().trim());
                result.setPhone(phoneField.getText().trim().isEmpty() ? null : phoneField.getText().trim());
                result.setAddress(addressField.getText().trim().isEmpty() ? null : addressField.getText().trim());
                return result;
            }
            return null;
        });

        return dialog;
    }
}
