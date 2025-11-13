package oussama.pararx.controllers;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Movement;
import oussama.pararx.enums.MovementType;
import oussama.pararx.services.MovementService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * Contrôleur pour l'historique des mouvements de stock
 */
@Slf4j
public class MovementsHistoryController implements Initializable {

    // Filtres
    @FXML private TextField searchField;
    @FXML private ComboBox<String> movementTypeComboBox;
    @FXML private ComboBox<String> dateRangeComboBox;
    @FXML private HBox customDateBox;
    @FXML private DatePicker startDatePicker;
    @FXML private DatePicker endDatePicker;
    @FXML private Button applyDateFilterButton;
    @FXML private Button exportButton;

    // Statistiques
    @FXML private Label totalMovementsLabel;
    @FXML private Label totalEntriesLabel;
    @FXML private Label totalExitsLabel;
    @FXML private Label totalAdjustmentsLabel;

    // Table des mouvements
    @FXML private TableView<Movement> movementsTable;
    @FXML private TableColumn<Movement, MovementType> movementTypeColumn;
    @FXML private TableColumn<Movement, String> productColumn;
    @FXML private TableColumn<Movement, Integer> quantityColumn;
    @FXML private TableColumn<Movement, String> userColumn;
    @FXML private TableColumn<Movement, LocalDateTime> dateColumn;
    @FXML private TableColumn<Movement, String> createdByColumn;
    @FXML private TableColumn<Movement, Void> actionsColumn;

    // Pagination
    @FXML private HBox paginationBox;
    @FXML private Button prevButton;
    @FXML private HBox pageButtonsContainer;
    @FXML private Button nextButton;

    // Footer labels
    @FXML private Label totalLabel;
    @FXML private Label filteredLabel;
    @FXML private Label selectedPeriodLabel;
    @FXML private Label movementTypeLabel;
    @FXML private Label statusLabel;

    // Services
    private final MovementService movementService;
    private final UserSession userSession;

    // Data - Pattern de SalesHistoryController avec deux listes
    private final ObservableList<Movement> movements = FXCollections.observableArrayList();
    private ObservableList<Movement> allMovements = FXCollections.observableArrayList();

    // Pagination
    private int rowsPerPage = 10;
    private static final int MAX_PAGE_BUTTONS = 5;
    private int currentPage = 0;
    private int totalPages = 0;

    // Formatage
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public MovementsHistoryController() {
        this.movementService = new MovementService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== INITIALISATION MOVEMENTS HISTORY CONTROLLER ===");

        setupFilters();
        setupMovementsTable();
        setupTableHeight();

        // Initialiser la table avec une liste vide
        movementsTable.setItems(movements);

        // Attendre que la scène soit complètement rendue avant de charger les données
        Platform.runLater(() -> {
            pauseAndLoad();
            // Calculer le nombre de lignes après le rendu
            Platform.runLater(() -> {
                calculateRowsPerPage();
            });
        });

        log.info("Movements History Controller initialisé avec succès");
    }

    /**
     * Pause brièvement pour permettre le rendu complet, puis charge les données
     */
    private void pauseAndLoad() {
        PauseTransition pause = new PauseTransition(Duration.millis(300));
        pause.setOnFinished(event -> loadMovements());
        pause.play();
    }

    private void setupFilters() {
        // Initialiser les dates
        endDatePicker.setValue(LocalDate.now());
        startDatePicker.setValue(LocalDate.now().minusMonths(1));

        // Initialiser le filtre de type de mouvement
        movementTypeComboBox.setValue("Tous les mouvements");

        // Initialiser le filtre de période
        dateRangeComboBox.setValue("Ce mois");

        // Ajouter un listener pour le champ de recherche
        searchField.textProperty().addListener((observable, oldValue, newValue) -> handleSearch());
    }

    private void setupMovementsTable() {
        // Configuration des colonnes
        movementTypeColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleObjectProperty<>(cellData.getValue().getType())
        );
        movementTypeColumn.setCellFactory(column -> new TableCell<Movement, MovementType>() {
            @Override
            protected void updateItem(MovementType item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(getMovementTypeLabel(item));
                    setStyle("-fx-alignment: CENTER;");
                    // Colorer selon le type
                    switch (item) {
                        case IN:
                            setStyle("-fx-text-fill: #00A896; -fx-font-weight: bold; -fx-alignment: CENTER;");
                            break;
                        case OUT:
                            setStyle("-fx-text-fill: #D62828; -fx-font-weight: bold; -fx-alignment: CENTER;");
                            break;
                        case ADJUSTMENT:
                            setStyle("-fx-text-fill: #0077B6; -fx-font-weight: bold; -fx-alignment: CENTER;");
                            break;
                    }
                }
            }
        });

        productColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleStringProperty(
                cellData.getValue().getProduct() != null ?
                    cellData.getValue().getProduct().getName() : "N/A"
            )
        );

        quantityColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleIntegerProperty(cellData.getValue().getQuantity()).asObject()
        );
        quantityColumn.setCellFactory(column -> new TableCell<Movement, Integer>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(String.valueOf(item));
                    setStyle("-fx-alignment: CENTER;");
                }
            }
        });

        userColumn.setCellValueFactory(cellData -> {
            Movement movement = cellData.getValue();
            if (movement.getUser() != null) {
                String userName = movement.getUser().getFirstName() + " " +
                                movement.getUser().getLastName();
                return new javafx.beans.property.SimpleStringProperty(userName);
            }
            return new javafx.beans.property.SimpleStringProperty("N/A");
        });

        dateColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleObjectProperty<>(cellData.getValue().getCreatedAt())
        );
        dateColumn.setCellFactory(column -> new TableCell<Movement, LocalDateTime>() {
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

        createdByColumn.setCellValueFactory(cellData ->
            new javafx.beans.property.SimpleStringProperty(cellData.getValue().getCreatedBy())
        );

        // Configuration de la colonne Actions avec bouton View
        actionsColumn.setCellFactory(column -> new TableCell<Movement, Void>() {
            private final Button viewButton = new Button();
            private final HBox actionBox = new HBox(8);

            {
                // Configuration du bouton Consulter
                viewButton.getStyleClass().add("action-button");
                FontIcon viewIcon = new FontIcon("mdi2e-eye");
                viewIcon.setIconSize(18);
                viewIcon.setIconColor(javafx.scene.paint.Color.web("#0077B6"));
                viewButton.setGraphic(viewIcon);
                viewButton.setTooltip(new Tooltip("Consulter les détails"));

                viewButton.setOnAction(event -> {
                    Movement movement = getTableView().getItems().get(getIndex());
                    handleViewMovement(movement);
                });

                actionBox.setAlignment(Pos.CENTER);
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
    }

    private void handleViewMovement(Movement movement) {
        if (movement == null) {
            log.warn("Tentative d'affichage d'un mouvement null");
            return;
        }

        // Afficher un dialog avec les détails du mouvement
        StringBuilder details = new StringBuilder();
        details.append("Type: ").append(getMovementTypeLabel(movement.getType())).append("\n\n");

        if (movement.getProduct() != null) {
            details.append("Produit: ").append(movement.getProduct().getName()).append("\n");
        }

        details.append("Quantité: ").append(movement.getQuantity()).append("\n\n");

        if (movement.getUser() != null) {
            details.append("Utilisateur: ")
                   .append(movement.getUser().getFirstName())
                   .append(" ")
                   .append(movement.getUser().getLastName())
                   .append("\n");
        }

        details.append("Date: ").append(movement.getCreatedAt().format(DATE_FORMATTER)).append("\n");
        details.append("Créé par: ").append(movement.getCreatedBy() != null ? movement.getCreatedBy() : "N/A");

        DialogUtils.showInfo("Détails du mouvement", details.toString());
    }

    private String getMovementTypeLabel(MovementType type) {
        return switch (type) {
            case IN -> "Entrée";
            case OUT -> "Sortie";
            case ADJUSTMENT -> "Ajustement";
        };
    }

    /**
     * Configure la hauteur responsive de la table
     */
    private void setupTableHeight() {
        double rowHeight = 50;
        movementsTable.setFixedCellSize(rowHeight);

        movementsTable.heightProperty().addListener((obs, oldHeight, newHeight) -> {
            if (newHeight.doubleValue() > 100) {
                calculateRowsPerPage();
            }
        });
    }

    /**
     * Calcule dynamiquement le nombre de lignes par page selon la hauteur de la table
     */
    private void calculateRowsPerPage() {
        double tableHeight = movementsTable.getHeight();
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

    @FXML
    private void handleSearch() {
        applyFiltersAndReload();
    }

    @FXML
    private void handleMovementTypeChange() {
        applyFiltersAndReload();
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
                startDate = today.with(java.time.DayOfWeek.MONDAY);
                break;

            case "Ce mois":
                startDate = today.withDayOfMonth(1);
                break;

            case "Cette année":
                startDate = today.withDayOfYear(1);
                break;

            case "Personnalisée":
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

        // Recharger les mouvements avec les nouvelles dates
        applyFiltersAndReload();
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

        // Recharger les mouvements avec les dates personnalisées
        applyFiltersAndReload();
    }

    @FXML
    private void handleExport() {
        log.info("Export clicked");

        // Vérifier qu'il y a des données à exporter
        if (allMovements == null || allMovements.isEmpty()) {
            DialogUtils.showWarning("Aucune donnée",
                "Aucun mouvement à exporter. Veuillez ajuster vos filtres.");
            return;
        }

        // Créer un FileChooser pour sélectionner l'emplacement du fichier
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Exporter les mouvements");
        fileChooser.setInitialFileName("mouvements_" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + ".csv");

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
     * Exporte les mouvements dans un fichier CSV
     */
    private void exportToCSV(File file) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            log.info("Début de l'export vers: {}", file.getAbsolutePath());

            // Écrire l'en-tête du CSV avec BOM UTF-8 pour Excel
            writer.write("\ufeff"); // BOM UTF-8
            writer.write("Type;Produit;Quantité;Utilisateur;Date;Créé par");
            writer.newLine();

            // Écrire les données
            for (Movement movement : allMovements) {
                StringBuilder line = new StringBuilder();

                // Type
                line.append(escapeCsvValue(getMovementTypeLabel(movement.getType()))).append(";");

                // Produit
                String productName = movement.getProduct() != null ? movement.getProduct().getName() : "N/A";
                line.append(escapeCsvValue(productName)).append(";");

                // Quantité
                line.append(movement.getQuantity()).append(";");

                // Utilisateur
                String userName = "N/A";
                if (movement.getUser() != null) {
                    userName = movement.getUser().getFirstName() + " " + movement.getUser().getLastName();
                }
                line.append(escapeCsvValue(userName)).append(";");

                // Date
                line.append(movement.getCreatedAt().format(DATE_FORMATTER)).append(";");

                // Créé par
                line.append(escapeCsvValue(movement.getCreatedBy() != null ? movement.getCreatedBy() : "N/A"));

                writer.write(line.toString());
                writer.newLine();
            }

            writer.flush();
            log.info("Export terminé avec succès: {} mouvements exportés", allMovements.size());

            // Afficher un message de succès
            DialogUtils.showSuccess("Export réussi",
                String.format("%d mouvement(s) exporté(s) avec succès vers:\n%s",
                    allMovements.size(), file.getAbsolutePath()));

        } catch (IOException e) {
            log.error("Erreur lors de l'export CSV", e);
            DialogUtils.showError("Erreur d'export",
                "Impossible d'exporter les mouvements: " + e.getMessage());
        }
    }

    /**
     * Échappe les valeurs pour le format CSV
     */
    private String escapeCsvValue(String value) {
        if (value == null) {
            return "";
        }

        if (value.contains("\"") || value.contains(";") || value.contains("\n") || value.contains("\r")) {
            value = value.replace("\"", "\"\"");
            return "\"" + value + "\"";
        }

        return value;
    }

    /**
     * Met à jour les boutons de pagination
     */
    private void updatePaginationButtons() {
        totalPages = (int) Math.ceil((double) allMovements.size() / rowsPerPage);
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
        int toIndex = Math.min(fromIndex + rowsPerPage, allMovements.size());

        if (allMovements.isEmpty()) {
            movements.clear();
        } else {
            movements.clear();
            for (int i = fromIndex; i < toIndex; i++) {
                movements.add(allMovements.get(i));
            }
        }

        movementsTable.setItems(movements);
        movementsTable.refresh();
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
     * Applique les filtres et recharge les données
     */
    private void applyFiltersAndReload() {
        try {
            statusLabel.setText("Chargement...");

            LocalDateTime startDate = startDatePicker.getValue().atStartOfDay();
            LocalDateTime endDate = endDatePicker.getValue().atTime(23, 59, 59);

            List<Movement> movementList = movementService.getMovementsByDateRange(startDate, endDate);

            // Filtrer par type de mouvement
            String typeFilter = movementTypeComboBox.getValue();
            if (typeFilter != null && !typeFilter.equals("Tous les mouvements")) {
                movementList = movementList.stream()
                    .filter(movement -> matchesTypeFilter(movement.getType(), typeFilter))
                    .toList();
            }

            // Filtrer par recherche
            String searchText = searchField.getText();
            if (searchText != null && !searchText.trim().isEmpty()) {
                String searchLower = searchText.toLowerCase().trim();
                movementList = movementList.stream()
                    .filter(movement ->
                        (movement.getProduct() != null &&
                         movement.getProduct().getName().toLowerCase().contains(searchLower)) ||
                        (movement.getUser() != null &&
                         (movement.getUser().getFirstName().toLowerCase().contains(searchLower) ||
                          movement.getUser().getLastName().toLowerCase().contains(searchLower)))
                    )
                    .toList();
            }

            allMovements.clear();
            allMovements.addAll(movementList);

            updatePagination();
            updateStatistics();
            updateFooterLabels();

            statusLabel.setText("Prêt - " + allMovements.size() + " mouvement(s) chargé(s)");
            log.info("Chargement de {} mouvements", allMovements.size());
        } catch (Exception e) {
            log.error("Erreur lors du chargement des mouvements", e);
            DialogUtils.showError("Erreur", "Impossible de charger les mouvements: " + e.getMessage());
            statusLabel.setText("Erreur de chargement");
        }
    }

    private void loadMovements() {
        applyFiltersAndReload();
    }

    private boolean matchesTypeFilter(MovementType type, String filter) {
        return switch (filter) {
            case "Entrées" -> type == MovementType.IN;
            case "Sorties" -> type == MovementType.OUT;
            case "Ajustements" -> type == MovementType.ADJUSTMENT;
            default -> true;
        };
    }

    private void updateStatistics() {
        int totalEntries = (int) allMovements.stream()
            .filter(m -> m.getType() == MovementType.IN)
            .count();

        int totalExits = (int) allMovements.stream()
            .filter(m -> m.getType() == MovementType.OUT)
            .count();

        int totalAdjustments = (int) allMovements.stream()
            .filter(m -> m.getType() == MovementType.ADJUSTMENT)
            .count();

        int totalMovs = allMovements.size();

        totalMovementsLabel.setText(String.valueOf(totalMovs));
        totalEntriesLabel.setText(String.valueOf(totalEntries));
        totalExitsLabel.setText(String.valueOf(totalExits));
        totalAdjustmentsLabel.setText(String.valueOf(totalAdjustments));
    }

    private void updateFooterLabels() {
        totalLabel.setText("Total: " + allMovements.size() + " mouvements");
        filteredLabel.setText("Affichés: " + movements.size());

        // Mettre à jour le label de période
        String period = dateRangeComboBox.getValue();
        selectedPeriodLabel.setText("Période: " + (period != null ? period : "Toutes"));

        // Mettre à jour le label de type
        String type = movementTypeComboBox.getValue();
        movementTypeLabel.setText("Type: " + (type != null ? type : "Tous"));

        // Mettre à jour le statut
        statusLabel.setText("Prêt");
    }
}
