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
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Segment;
import oussama.pararx.services.SegmentService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

@Slf4j
public class SegmentController implements Initializable {

    // ===== FXML Components =====
    @FXML private TextField searchField;
    @FXML private Button addButton;

    // Stat Cards Labels
    @FXML private Label totalCategoriesLabel;
    @FXML private Label activeCategoriesLabel;
    @FXML private Label totalProductsLabel;

    @FXML private TableView<Segment> segmentsTable;
    @FXML private TableColumn<Segment, String> nameColumn;
    @FXML private TableColumn<Segment, String> descriptionColumn;
    @FXML private TableColumn<Segment, Integer> productCountColumn;
    @FXML private TableColumn<Segment, String> createdAtColumn;
    @FXML private TableColumn<Segment, String> updatedAtColumn;
    @FXML private TableColumn<Segment, Void> actionsColumn;

    // Footer Labels
    @FXML private Label totalLabel;
    @FXML private Label filteredLabel;
    @FXML private Label statusLabel;

    @FXML private Button prevButton;
    @FXML private Button nextButton;
    @FXML private HBox pageButtonsContainer;

    // ===== Services & Data =====
    private final SegmentService segmentService;
    private final UserSession userSession;
    private ObservableList<Segment> segmentsList;
    private FilteredList<Segment> filteredData;
    private SortedList<Segment> sortedData;

    // ===== Pagination =====
    private int rowsPerPage = 10; // Valeur par défaut, sera calculée dynamiquement
    private static final int MAX_PAGE_BUTTONS = 5;
    private int currentPage = 0;
    private int totalPages = 0;

    // ===== Date Formatter =====
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public SegmentController() {
        this.segmentService = new SegmentService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        System.out.println("=== Initialisation de la page Segments ===");
        log.info("=== Initialisation de la page Segments ===");
        setupTableColumns();
        setupSearchFilter();
        setupTableHeight();
        setupPagination();
        loadSegments();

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
        // Définir la taille des cellules pour un calcul précis
        double rowHeight = 50;
        segmentsTable.setFixedCellSize(rowHeight);

        // NE PAS définir de hauteur fixe - laisser VBox.vgrow="ALWAYS" gérer
        // La table prendra toute la hauteur disponible automatiquement

        System.out.println(">>> setupTableHeight() - Configuration initiale");

        // Listener pour calculer dynamiquement le nombre de lignes selon la hauteur disponible
        segmentsTable.heightProperty().addListener((obs, oldHeight, newHeight) -> {
            System.out.println(">>> Table height changed: " + oldHeight.doubleValue() + " -> " + newHeight.doubleValue());
            if (newHeight.doubleValue() > 100) { // Attendre une hauteur réaliste
                calculateRowsPerPage();
            }
        });
    }

    /**
     * Calcule dynamiquement le nombre de lignes par page selon la hauteur de la table
     */
    private void calculateRowsPerPage() {
        double tableHeight = segmentsTable.getHeight();
        double headerHeight = 40; // Hauteur approximative du header
        double rowHeight = 50;    // Hauteur fixe d'une ligne

        // Calculer la hauteur disponible pour les lignes
        double availableHeight = tableHeight - headerHeight;

        System.out.println(">>> ========================================");
        System.out.println(">>> calculateRowsPerPage() appelée");
        System.out.println(">>> Hauteur totale de la table: " + tableHeight + " px");
        System.out.println(">>> Hauteur du header: " + headerHeight + " px");
        System.out.println(">>> Hauteur disponible pour lignes: " + availableHeight + " px");
        System.out.println(">>> Hauteur d'une ligne: " + rowHeight + " px");
        System.out.println(">>> rowsPerPage actuel: " + rowsPerPage);

        if (availableHeight > 0) {
            // Calculer le nombre de lignes qui peuvent s'afficher
            int calculatedRows = (int) Math.floor(availableHeight / rowHeight);
            System.out.println(">>> Lignes calculées (brut): " + calculatedRows);

            // Minimum 5 lignes, maximum 25 lignes
            int newRowsPerPage = Math.max(5, Math.min(25, calculatedRows));
            System.out.println(">>> Nouveau rowsPerPage (après min/max): " + newRowsPerPage);

            // Mettre à jour seulement si le nombre change
            if (newRowsPerPage != rowsPerPage) {
                int oldValue = rowsPerPage;
                rowsPerPage = newRowsPerPage;
                System.out.println(">>> ✅ MISE À JOUR: rowsPerPage " + oldValue + " -> " + rowsPerPage);
                System.out.println(">>> Appel de updatePagination()...");
                updatePagination();
            } else {
                System.out.println(">>> ℹ️  Pas de changement, rowsPerPage reste à: " + rowsPerPage);
            }
        } else {
            System.out.println(">>> ⚠️  Hauteur disponible négative ou nulle: " + availableHeight + " px");
            System.out.println(">>> ⚠️  Table height: " + tableHeight + ", Header height: " + headerHeight);
        }
        System.out.println(">>> ========================================");
    }

    /**
     * Configuration des colonnes du TableView
     */
    private void setupTableColumns() {
        // Colonne Nom
        nameColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(cellData.getValue().getName())
        );

        // Colonne Description
        descriptionColumn.setCellValueFactory(cellData -> {
            String desc = cellData.getValue().getDescription();
            return new SimpleStringProperty(desc != null && !desc.isEmpty() ? desc : "-");
        });

        // Colonne Product Count
        productCountColumn.setCellValueFactory(cellData -> {
            int count = cellData.getValue().getProducts() != null
                ? cellData.getValue().getProducts().size()
                : 0;
            return new javafx.beans.property.SimpleIntegerProperty(count).asObject();
        });
        productCountColumn.setStyle("-fx-alignment: CENTER;");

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

        // Colonne Actions avec boutons Edit & Delete
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button editButton = createActionButton("mdi2p-pencil", "#0077B6", "Modifier");
            private final Button deleteButton = createActionButton("mdi2d-delete", "#D62828", "Supprimer");
            private final HBox actionBox = new HBox(8, editButton, deleteButton);

            {
                actionBox.setAlignment(Pos.CENTER);

                editButton.setOnAction(event -> {
                    Segment segment = getTableView().getItems().get(getIndex());
                    handleEditSegment(segment);
                });

                deleteButton.setOnAction(event -> {
                    Segment segment = getTableView().getItems().get(getIndex());
                    handleDeleteSegment(segment);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : actionBox);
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
        segmentsList = FXCollections.observableArrayList();
        filteredData = new FilteredList<>(segmentsList, p -> true);

        // Créer la SortedList une seule fois
        sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(segmentsTable.comparatorProperty());

        // Listener sur le champ de recherche
        searchField.textProperty().addListener((observable, oldValue, newValue) -> {
            filteredData.setPredicate(segment -> {
                // Si le champ est vide, afficher tous les segments
                if (newValue == null || newValue.trim().isEmpty()) {
                    return true;
                }

                String lowerCaseFilter = newValue.toLowerCase();

                // Recherche dans le nom
                if (segment.getName().toLowerCase().contains(lowerCaseFilter)) {
                    return true;
                }

                // Recherche dans la description
                if (segment.getDescription() != null &&
                    segment.getDescription().toLowerCase().contains(lowerCaseFilter)) {
                    return true;
                }

                return false; // Ne correspond pas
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

        // Clear existing page buttons
        pageButtonsContainer.getChildren().clear();

        // Calculer la plage de pages à afficher
        int startPage = Math.max(0, currentPage - MAX_PAGE_BUTTONS / 2);
        int endPage = Math.min(totalPages, startPage + MAX_PAGE_BUTTONS);

        // Ajuster startPage si on est vers la fin
        if (endPage - startPage < MAX_PAGE_BUTTONS) {
            startPage = Math.max(0, endPage - MAX_PAGE_BUTTONS);
        }

        // Créer les boutons de page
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

        // Mettre à jour l'état des boutons prev/next
        prevButton.setDisable(currentPage == 0);
        nextButton.setDisable(currentPage >= totalPages - 1);

        // Mettre à jour la table
        updateTableData();
    }

    /**
     * Met à jour les données affichées dans la table
     */
    private void updateTableData() {
        int fromIndex = currentPage * rowsPerPage;
        int toIndex = Math.min(fromIndex + rowsPerPage, sortedData.size());

        if (sortedData.isEmpty()) {
            segmentsTable.setItems(FXCollections.observableArrayList());
        } else {
            // Créer une nouvelle liste observable avec les éléments de la page
            ObservableList<Segment> pageData = FXCollections.observableArrayList();
            for (int i = fromIndex; i < toIndex; i++) {
                pageData.add(sortedData.get(i));
            }

            // Remplacer complètement les items de la table
            segmentsTable.setItems(pageData);
            segmentsTable.refresh();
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
        currentPage = 0; // Retour à la première page
        updatePaginationButtons();
    }

    /**
     * Met à jour la pagination sans changer la page actuelle
     */
    private void refreshPagination() {
        System.out.println(">>> ========== refreshPagination() DEBUT (SEGMENT) ==========");
        System.out.println(">>> Page actuelle AVANT ajustement: " + currentPage);
        System.out.println(">>> Taille sortedData: " + sortedData.size());
        System.out.println(">>> rowsPerPage: " + rowsPerPage);

        // Calculer le nouveau nombre total de pages
        int newTotalPages = (int) Math.ceil((double) sortedData.size() / rowsPerPage);
        if (newTotalPages == 0) newTotalPages = 1;
        System.out.println(">>> Nouveau total pages: " + newTotalPages);

        // Calculer les indices pour la page actuelle
        int startIndex = currentPage * rowsPerPage;
        System.out.println(">>> Start index pour page actuelle: " + startIndex);

        // Si la page actuelle n'a plus d'éléments (après suppression),
        // aller à la page précédente qui contient des éléments
        if (startIndex >= sortedData.size() && sortedData.size() > 0) {
            int oldPage = currentPage;
            currentPage = Math.max(0, (sortedData.size() - 1) / rowsPerPage);
            System.out.println(">>> AJUSTEMENT 1: Page " + oldPage + " -> " + currentPage + " (start index >= data size)");
        }

        // Si la page actuelle dépasse le nouveau total, aller à la dernière page
        if (currentPage >= newTotalPages) {
            int oldPage = currentPage;
            currentPage = Math.max(0, newTotalPages - 1);
            System.out.println(">>> AJUSTEMENT 2: Page " + oldPage + " -> " + currentPage + " (page >= total pages)");
        }

        System.out.println(">>> Page FINALE: " + currentPage);
        System.out.println(">>> ========== refreshPagination() FIN (SEGMENT) ==========");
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
     * Charge les segments depuis la base de données
     */
    private void loadSegments() {
        try {
            statusLabel.setText("Chargement...");
            List<Segment> segments = segmentService.getAllSegments();
            segmentsList.setAll(segments);
            updatePagination();
            updateStats();
            statusLabel.setText("Données chargées");
            log.info("Segments chargés: {}", segments.size());
        } catch (Exception e) {
            log.error("Erreur lors du chargement des segments", e);
            DialogUtils.showError("Erreur de chargement", "Impossible de charger les catégories: " + e.getMessage());
            statusLabel.setText("Erreur de chargement");
        }
    }

    /**
     * Met à jour les statistiques (total, etc.)
     */
    private void updateStats() {
        int total = filteredData.size();
        // Toutes les catégories sont considérées actives (pas de champ status dans Segment)
        int activeCount = total;

        // Compter le nombre total de produits dans toutes les catégories
        int totalProducts = filteredData.stream()
            .mapToInt(s -> s.getProducts() != null ? s.getProducts().size() : 0)
            .sum();

        // Mettre à jour les cartes de statistiques
        totalCategoriesLabel.setText(String.valueOf(total));
        activeCategoriesLabel.setText(String.valueOf(activeCount));
        totalProductsLabel.setText(String.valueOf(totalProducts));

        // Mettre à jour les labels du footer
        totalLabel.setText(String.format("Total: %d catégorie%s", total, total > 1 ? "s" : ""));
        filteredLabel.setText(String.format("Affichées: %d", segmentsTable.getItems().size()));
    }

    /**
     * Gère l'ajout d'un nouveau segment
     */
    @FXML
    private void handleAddSegment() {
        log.info("Ouverture du dialogue d'ajout de segment");

        Dialog<Segment> dialog = createSegmentDialog("Ajouter une Catégorie", null);
        Optional<Segment> result = dialog.showAndWait();

        result.ifPresent(segment -> {
            try {
                String currentUser = userSession.getCurrentUserFullName();

                Segment newSegment = segmentService.createSegment(
                    segment.getName(),
                    segment.getDescription(),
                    currentUser
                );

                segmentsList.add(newSegment);
                refreshPagination(); // Garder la page actuelle
                updateStats();
                DialogUtils.showSuccess("Succès", "La catégorie '" + newSegment.getName() + "' a été créée avec succès !");
                log.info("Segment créé: {}", newSegment.getName());
            } catch (Exception e) {
                log.error("Erreur lors de la création du segment", e);
                DialogUtils.showError("Erreur de création", e.getMessage());
            }
        });
    }

    /**
     * Gère la modification d'un segment
     */
    private void handleEditSegment(Segment segment) {
        log.info("Ouverture du dialogue d'édition pour: {}", segment.getName());

        Dialog<Segment> dialog = createSegmentDialog("Modifier la Catégorie", segment);
        Optional<Segment> result = dialog.showAndWait();

        result.ifPresent(updatedData -> {
            try {
                String currentUser = userSession.getCurrentUserFullName();

                segmentService.updateSegment(
                    segment.getId(),
                    updatedData.getName(),
                    updatedData.getDescription(),
                    currentUser
                );

                // Rafraîchir la table
                loadSegments();
                DialogUtils.showSuccess("Mise à jour réussie", "La catégorie '" + updatedData.getName() + "' a été modifiée avec succès !");
                log.info("Segment modifié: {}", segment.getName());
            } catch (Exception e) {
                log.error("Erreur lors de la modification du segment", e);
                DialogUtils.showError("Erreur de modification", e.getMessage());
            }
        });
    }

    /**
     * Gère la suppression d'un segment
     */
    private void handleDeleteSegment(Segment segment) {
        log.info("Tentative de suppression du segment: {}", segment.getName());

        // Utiliser le dialogue de confirmation moderne
        if (DialogUtils.showDeleteConfirmation(segment.getName())) {
            try {
                System.out.println(">>> ========== SUPPRESSION SEGMENT DEBUT ==========");
                System.out.println(">>> Page actuelle AVANT suppression: " + currentPage);
                System.out.println(">>> Taille segmentsList AVANT suppression: " + segmentsList.size());
                System.out.println(">>> Taille sortedData AVANT suppression: " + sortedData.size());

                segmentService.deleteSegment(segment.getId());

                // Supprimer de la liste locale pour un affichage immédiat
                segmentsList.remove(segment);
                System.out.println(">>> Taille segmentsList APRES suppression: " + segmentsList.size());
                System.out.println(">>> Taille sortedData APRES suppression: " + sortedData.size());

                refreshPagination(); // Garder la page actuelle
                updateStats();
                System.out.println(">>> Page actuelle APRES refreshPagination: " + currentPage);
                System.out.println(">>> ========== SUPPRESSION SEGMENT FIN ==========");
                DialogUtils.showSuccess("Suppression réussie", "La catégorie '" + segment.getName() + "' a été supprimée avec succès.");
                log.info("Segment supprimé: {}", segment.getName());
            } catch (IllegalStateException e) {
                // Erreur spécifique : segment avec produits
                DialogUtils.showWarning("Suppression impossible", e.getMessage());
                log.warn("Impossible de supprimer le segment: {}", e.getMessage());
            } catch (Exception e) {
                log.error("Erreur lors de la suppression du segment", e);
                DialogUtils.showError("Erreur de suppression", "Une erreur est survenue lors de la suppression : " + e.getMessage());
            }
        }
    }

    /**
     * Crée un dialogue pour ajouter/modifier un segment
     */
    private Dialog<Segment> createSegmentDialog(String title, Segment segment) {
        try {
            Dialog<Segment> dialog = new Dialog<>();
            dialog.setTitle(title);

            // Charger le FXML personnalisé
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/segment-dialog.fxml"));
            javafx.scene.Parent dialogContent = loader.load();

            // Récupérer les composants du dialogue
            TextField nameField = (TextField) dialogContent.lookup("#nameField");
            TextArea descField = (TextArea) dialogContent.lookup("#descriptionField");
            Label dialogTitle = (Label) dialogContent.lookup("#dialogTitle");
            Label dialogSubtitle = (Label) dialogContent.lookup("#dialogSubtitle");
            HBox errorContainer = (HBox) dialogContent.lookup("#errorContainer");
            Label errorLabel = (Label) dialogContent.lookup("#errorLabel");
            Button saveButton = (Button) dialogContent.lookup("#saveButton");
            Button cancelButton = (Button) dialogContent.lookup("#cancelButton");

            // Le saveButtonText est à l'intérieur du graphic du saveButton
            Label saveButtonText = (Label) saveButton.getGraphic().lookup("#saveButtonText");

            // Configurer le titre
            if (segment != null) {
                dialogTitle.setText("Modifier la Catégorie");
                dialogSubtitle.setText("Modifiez les informations de la catégorie");
                saveButtonText.setText("Mettre à jour");
                nameField.setText(segment.getName());
                if (segment.getDescription() != null) {
                    descField.setText(segment.getDescription());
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
                    errorLabel.setText("Le nom est obligatoire");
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
                    dialog.setResult(null); // Trigger result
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
            if (segment == null || segment.getName() == null || segment.getName().isEmpty()) {
                saveButton.setDisable(true);
            }

            // Conversion du résultat
            dialog.setResultConverter(dialogButton -> {
                if (resultReady[0]) {
                    Segment result = new Segment();
                    if (segment != null) {
                        result.setId(segment.getId());
                    }
                    result.setName(nameField.getText().trim());
                    result.setDescription(descField.getText().trim());
                    return result;
                }
                return null;
            });

            return dialog;
        } catch (Exception e) {
            log.error("Erreur lors de la création du dialogue", e);
            e.printStackTrace();
            // Fallback vers dialogue simple
            return createSimpleDialog(title, segment);
        }
    }

    /**
     * Dialogue simple en cas d'erreur de chargement du FXML
     */
    private Dialog<Segment> createSimpleDialog(String title, Segment segment) {
        Dialog<Segment> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.setHeaderText(segment == null ? "Nouvelle catégorie" : "Modifier la catégorie");

        ButtonType okButtonType = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(okButtonType, ButtonType.CANCEL);

        TextField nameField = new TextField();
        nameField.setPromptText("Nom de la catégorie");
        if (segment != null) nameField.setText(segment.getName());

        TextArea descField = new TextArea();
        descField.setPromptText("Description (optionnel)");
        descField.setPrefRowCount(3);
        if (segment != null && segment.getDescription() != null) {
            descField.setText(segment.getDescription());
        }

        javafx.scene.layout.GridPane grid = new javafx.scene.layout.GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new javafx.geometry.Insets(20, 150, 10, 10));

        grid.add(new Label("Nom:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Description:"), 0, 1);
        grid.add(descField, 1, 1);

        dialog.getDialogPane().setContent(grid);
        Platform.runLater(nameField::requestFocus);

        javafx.scene.Node okButton = dialog.getDialogPane().lookupButton(okButtonType);
        okButton.setDisable(true);

        nameField.textProperty().addListener((observable, oldValue, newValue) -> {
            okButton.setDisable(newValue.trim().isEmpty());
        });

        dialog.setResultConverter(dialogButton -> {
            if (dialogButton == okButtonType) {
                Segment result = new Segment();
                if (segment != null) {
                    result.setId(segment.getId());
                }
                result.setName(nameField.getText().trim());
                result.setDescription(descField.getText().trim());
                return result;
            }
            return null;
        });

        return dialog;
    }

}
