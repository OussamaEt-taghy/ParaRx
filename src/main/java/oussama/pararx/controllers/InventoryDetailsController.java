package oussama.pararx.controllers;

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
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Inventory;
import oussama.pararx.entities.InventoryLine;
import oussama.pararx.enums.InventoryStatus;
import oussama.pararx.services.InventoryService;
import oussama.pararx.utils.DialogUtils;

import java.io.IOException;
import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ResourceBundle;

@Slf4j
public class InventoryDetailsController implements Initializable {

    @FXML private Label inventoryNumberLabel;
    @FXML private Label statusBadge;
    @FXML private Label inventoryInfoLabel;
    @FXML private Button closeButton;

    // Stats
    @FXML private Label totalProductsLabel;
    @FXML private Label discrepanciesLabel;
    @FXML private Label missingLabel;
    @FXML private Label surplusLabel;

    // Table
    @FXML private TableView<InventoryLine> linesTable;
    @FXML private TableColumn<InventoryLine, String> productNameColumn;
    @FXML private TableColumn<InventoryLine, String> barcodeColumn;
    @FXML private TableColumn<InventoryLine, Integer> systemQuantityColumn;
    @FXML private TableColumn<InventoryLine, Integer> physicalQuantityColumn;
    @FXML private TableColumn<InventoryLine, Integer> differenceColumn;
    @FXML private TableColumn<InventoryLine, String> createdByColumn;
    @FXML private TableColumn<InventoryLine, Void> actionsColumn;

    // Action buttons
    @FXML private HBox actionButtonsBox;
    @FXML private Button addProductButton;

    private final InventoryService inventoryService;
    private final ObservableList<InventoryLine> inventoryLines = FXCollections.observableArrayList();
    private Inventory inventory;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public InventoryDetailsController() {
        this.inventoryService = new InventoryService();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupTableColumns();
        linesTable.setItems(inventoryLines);
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
        inventoryNumberLabel.setText("Inventaire " + inventory.getInventoryNumber());

        // Status badge
        String statusText = getStatusText(inventory.getStatus());
        statusBadge.setText(statusText);
        statusBadge.setStyle(getStatusStyle(inventory.getStatus()));

        // Info
        String dateStr = inventory.getInventoryDate().format(DATE_FORMATTER);
        inventoryInfoLabel.setText(String.format("Créé le %s par %s", dateStr, inventory.getCreatedBy()));

        // Show/hide add button based on status
        if (inventory.getStatus() != InventoryStatus.IN_PROGRESS) {
            actionButtonsBox.setVisible(false);
            actionButtonsBox.setManaged(false);
        }

        loadInventoryLines();
    }

    private String getStatusText(InventoryStatus status) {
        return switch (status) {
            case IN_PROGRESS -> "EN COURS";
            case COMPLETED -> "TERMINÉ";
            case VALIDATED -> "VALIDÉ";
        };
    }

    private String getStatusStyle(InventoryStatus status) {
        return switch (status) {
            case IN_PROGRESS -> "-fx-background-color: #FEF3C7; -fx-text-fill: #D97706; -fx-padding: 4 12; -fx-background-radius: 12;";
            case COMPLETED -> "-fx-background-color: #DBEAFE; -fx-text-fill: #1D4ED8; -fx-padding: 4 12; -fx-background-radius: 12;";
            case VALIDATED -> "-fx-background-color: #D1FAE5; -fx-text-fill: #059669; -fx-padding: 4 12; -fx-background-radius: 12;";
        };
    }

    private void setupTableColumns() {
        // Product name
        productNameColumn.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getProduct().getName())
        );

        // Barcode
        barcodeColumn.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getProduct().getCodeBarre())
        );

        // System quantity
        systemQuantityColumn.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleIntegerProperty(cellData.getValue().getSystemQuantity()).asObject()
        );
        systemQuantityColumn.setCellFactory(column -> new TableCell<InventoryLine, Integer>() {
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

        // Physical quantity
        physicalQuantityColumn.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleIntegerProperty(cellData.getValue().getPhysicalQuantity()).asObject()
        );
        physicalQuantityColumn.setCellFactory(column -> new TableCell<InventoryLine, Integer>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(String.valueOf(item));
                    setStyle("-fx-alignment: CENTER; -fx-font-weight: bold;");
                }
            }
        });

        // Difference with colors
        differenceColumn.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleIntegerProperty(cellData.getValue().getDifference()).asObject()
        );
        differenceColumn.setCellFactory(column -> new TableCell<InventoryLine, Integer>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item > 0 ? "+" + item : String.valueOf(item));
                    setStyle("-fx-alignment: CENTER; -fx-font-weight: bold;");

                    if (item > 0) {
                        setStyle("-fx-text-fill: #00A896; -fx-alignment: CENTER; -fx-font-weight: bold;");
                    } else if (item < 0) {
                        setStyle("-fx-text-fill: #D62828; -fx-alignment: CENTER; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-text-fill: #0077B6; -fx-alignment: CENTER; -fx-font-weight: bold;");
                    }
                }
            }
        });

        // Created by
        createdByColumn.setCellValueFactory(cellData ->
                new javafx.beans.property.SimpleStringProperty(cellData.getValue().getCreatedBy())
        );

        // Actions (edit + delete buttons - only for IN_PROGRESS)
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button editButton = createEditButton();
            private final Button deleteButton = createDeleteButton();
            private final HBox actionBox = new HBox(6, editButton, deleteButton);

            {
                actionBox.setAlignment(Pos.CENTER);

                editButton.setOnAction(event -> {
                    InventoryLine line = getTableView().getItems().get(getIndex());
                    handleEditLine(line);
                });

                deleteButton.setOnAction(event -> {
                    InventoryLine line = getTableView().getItems().get(getIndex());
                    handleDeleteLine(line);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || inventory.getStatus() != InventoryStatus.IN_PROGRESS) {
                    setGraphic(null);
                } else {
                    setGraphic(actionBox);
                }
            }
        });
    }

    private Button createEditButton() {
        Button button = new Button();
        FontIcon icon = new FontIcon("mdi2p-pencil");
        icon.setIconSize(16);
        icon.setIconColor(javafx.scene.paint.Paint.valueOf("#0077B6"));
        button.setGraphic(icon);
        button.setTooltip(new Tooltip("Modifier"));
        button.getStyleClass().add("action-button");
        return button;
    }

    private Button createDeleteButton() {
        Button button = new Button();
        FontIcon icon = new FontIcon("mdi2d-delete");
        icon.setIconSize(16);
        icon.setIconColor(javafx.scene.paint.Paint.valueOf("#D62828"));
        button.setGraphic(icon);
        button.setTooltip(new Tooltip("Supprimer"));
        button.getStyleClass().add("action-button");
        return button;
    }

    private void loadInventoryLines() {
        try {
            List<InventoryLine> lines = inventoryService.getInventoryLines(inventory.getId());
            inventoryLines.clear();
            inventoryLines.addAll(lines);
            updateStats();
        } catch (Exception e) {
            log.error("Erreur lors du chargement des lignes d'inventaire", e);
            DialogUtils.showError("Erreur", "Impossible de charger les lignes: " + e.getMessage());
        }
    }

    private void updateStats() {
        int totalProducts = inventoryLines.size();
        long discrepancies = inventoryLines.stream().filter(line -> line.getDifference() != 0).count();
        long missing = inventoryLines.stream().filter(line -> line.getDifference() < 0).count();
        long surplus = inventoryLines.stream().filter(line -> line.getDifference() > 0).count();

        totalProductsLabel.setText(String.valueOf(totalProducts));
        discrepanciesLabel.setText(String.valueOf(discrepancies));
        missingLabel.setText(String.valueOf(missing));
        surplusLabel.setText(String.valueOf(surplus));
    }

    @FXML
    private void handleAddProduct() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/add-inventory-product-dialog.fxml"));
            Parent root = loader.load();

            AddInventoryProductController controller = loader.getController();
            controller.setInventory(inventory);

            Stage dialogStage = new Stage();
            dialogStage.setTitle("Ajouter un produit");
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setScene(new Scene(root));

            dialogStage.showAndWait();

            // Toujours recharger après fermeture pour garantir la synchronisation
            if (controller.isProductAdded()) {
                loadInventoryLines();
            }
        } catch (IOException e) {
            log.error("Erreur lors de l'ouverture du dialog d'ajout de produit", e);
            DialogUtils.showError("Erreur", "Impossible d'ouvrir le dialog: " + e.getMessage());
        }
    }

    private void handleEditLine(InventoryLine line) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/edit-inventory-line-dialog.fxml"));
            Parent root = loader.load();

            EditInventoryLineController controller = loader.getController();
            controller.setInventoryLine(line);

            Stage dialogStage = new Stage();
            dialogStage.setTitle("Modifier le comptage");
            dialogStage.initModality(Modality.APPLICATION_MODAL);
            dialogStage.setScene(new Scene(root));

            dialogStage.showAndWait();

            // Toujours recharger après fermeture pour garantir la synchronisation
            if (controller.isSaved()) {
                loadInventoryLines();
            }
        } catch (IOException e) {
            log.error("Erreur lors de l'ouverture du dialog de modification", e);
            DialogUtils.showError("Erreur", "Impossible d'ouvrir le dialog: " + e.getMessage());
        }
    }

    private void handleDeleteLine(InventoryLine line) {
        if (DialogUtils.showConfirmation("Supprimer le produit",
                String.format("Voulez-vous supprimer '%s' de cet inventaire ?", line.getProduct().getName()))) {
            try {
                // Supprimer de la base de données
                inventoryService.deleteInventoryLine(line.getId());

                // Recharger la liste depuis la base
                loadInventoryLines();

                DialogUtils.showSuccess("Suppression réussie", "Le produit a été retiré de l'inventaire.");
            } catch (Exception e) {
                log.error("Erreur lors de la suppression de la ligne", e);
                DialogUtils.showError("Erreur", "Impossible de supprimer: " + e.getMessage());
            }
        }
    }

    @FXML
    private void handleClose() {
        Stage stage = (Stage) closeButton.getScene().getWindow();
        stage.close();
    }
}
