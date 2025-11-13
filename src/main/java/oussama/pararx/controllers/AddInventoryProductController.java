package oussama.pararx.controllers;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Inventory;
import oussama.pararx.entities.InventoryLine;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Stock;
import oussama.pararx.services.InventoryService;
import oussama.pararx.services.ProductService;
import oussama.pararx.services.StockService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;
import java.net.URL;
import java.util.List;
import java.util.ResourceBundle;


@Slf4j
public class AddInventoryProductController implements Initializable {
    @FXML private Label inventoryNumberLabel;
    @FXML private ComboBox<Product> productComboBox;
    @FXML private Label systemQuantityLabel;
    @FXML private TextField physicalQuantityField;
    @FXML private HBox differenceBox;
    @FXML private Label differenceLabel;
    @FXML private Label differenceTextLabel;
    @FXML private Button cancelButton;
    @FXML private Button addButton;
    private final ProductService productService;
    private final StockService stockService;
    private final InventoryService inventoryService;
    private final UserSession userSession;

    private Inventory inventory;
    @Getter
    private boolean productAdded = false;

    public AddInventoryProductController() {
        this.productService = new ProductService();
        this.stockService = new StockService();
        this.inventoryService = new InventoryService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        setupProductComboBox();
        setupPhysicalQuantityListener();
        addButton.setDisable(true);
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
        inventoryNumberLabel.setText("Inventaire: " + inventory.getInventoryNumber());
        loadProducts();
    }

    private void setupProductComboBox() {
        // Converter pour afficher le nom du produit
        productComboBox.setConverter(new StringConverter<Product>() {
            @Override
            public String toString(Product product) {
                if (product == null) return "";
                return product.getName() + " - " + product.getCodeBarre();
            }

            @Override
            public Product fromString(String string) {
                return null;
            }
        });

        // Listener pour afficher la quantité système quand un produit est sélectionné
        productComboBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                loadSystemQuantity(newVal);
                calculateDifference();
            } else {
                systemQuantityLabel.setText("0");
                addButton.setDisable(true);
            }
        });
    }

    private void loadProducts() {
        try {
            List<Product> products = productService.getAllProducts();
            productComboBox.getItems().clear();
            productComboBox.getItems().addAll(products);
        } catch (Exception e) {
            log.error("Erreur lors du chargement des produits", e);
            DialogUtils.showError("Erreur", "Impossible de charger les produits: " + e.getMessage());
        }
    }

    private void loadSystemQuantity(Product product) {
        try {
            Stock stock = stockService.getStockByProductId(product.getId())
                    .orElse(null);

            if (stock != null) {
                systemQuantityLabel.setText(String.valueOf(stock.getCurrentQuantity()));
            } else {
                systemQuantityLabel.setText("0");
            }
        } catch (Exception e) {
            log.error("Erreur lors du chargement du stock", e);
            systemQuantityLabel.setText("0");
        }
    }

    private void setupPhysicalQuantityListener() {
        physicalQuantityField.textProperty().addListener((obs, oldVal, newVal) -> {
            // Autoriser uniquement les chiffres
            if (!newVal.matches("\\d*")) {
                physicalQuantityField.setText(oldVal);
            } else {
                calculateDifference();
            }
        });
    }

    private void calculateDifference() {
        Product selectedProduct = productComboBox.getValue();
        String physicalText = physicalQuantityField.getText();

        if (selectedProduct == null || physicalText == null || physicalText.trim().isEmpty()) {
            resetDifference();
            addButton.setDisable(true);
            return;
        }

        try {
            int systemQty = Integer.parseInt(systemQuantityLabel.getText());
            int physicalQty = Integer.parseInt(physicalText);
            int difference = physicalQty - systemQty;

            differenceLabel.setText(String.valueOf(difference));

            if (difference > 0) {
                // Surplus (positif)
                differenceLabel.setStyle("-fx-text-fill: #00A896; -fx-font-weight: bold;");
                differenceTextLabel.setText("Surplus");
                differenceTextLabel.setStyle("-fx-text-fill: #00A896;");
                differenceBox.setStyle("-fx-background-color: rgba(0, 168, 150, 0.12); -fx-background-radius: 8; -fx-padding: 10;");
            } else if (difference < 0) {
                // Manquant (négatif)
                differenceLabel.setStyle("-fx-text-fill: #D62828; -fx-font-weight: bold;");
                differenceTextLabel.setText("Manquant");
                differenceTextLabel.setStyle("-fx-text-fill: #D62828;");
                differenceBox.setStyle("-fx-background-color: rgba(214, 40, 40, 0.12); -fx-background-radius: 8; -fx-padding: 10;");
            } else {
                // Aucun écart
                differenceLabel.setStyle("-fx-text-fill: #0077B6; -fx-font-weight: bold;");
                differenceTextLabel.setText("Aucun écart");
                differenceTextLabel.setStyle("-fx-text-fill: #0077B6;");
                differenceBox.setStyle("-fx-background-color: rgba(0, 119, 182, 0.12); -fx-background-radius: 8; -fx-padding: 10;");
            }

            addButton.setDisable(false);
        } catch (NumberFormatException e) {
            resetDifference();
            addButton.setDisable(true);
        }
    }

    private void resetDifference() {
        differenceLabel.setText("0");
        differenceLabel.setStyle("-fx-text-fill: #64748B; -fx-font-weight: bold;");
        differenceTextLabel.setText("");
        differenceBox.setStyle("-fx-background-color: #F1F5F9; -fx-background-radius: 8; -fx-padding: 10;");
    }

    @FXML
    private void handleAdd() {
        Product selectedProduct = productComboBox.getValue();
        String physicalText = physicalQuantityField.getText();

        if (selectedProduct == null) {
            DialogUtils.showWarning("Champ requis", "Veuillez sélectionner un produit.");
            return;
        }

        if (physicalText == null || physicalText.trim().isEmpty()) {
            DialogUtils.showWarning("Champ requis", "Veuillez entrer la quantité physique comptée.");
            return;
        }

        try {
            int physicalQuantity = Integer.parseInt(physicalText);
            String currentUser = userSession.getCurrentUserFullName();

            // Ajouter le produit à l'inventaire
            InventoryLine line = inventoryService.addProductToInventory(
                    inventory.getId(),
                    selectedProduct.getId(),
                    physicalQuantity,
                    currentUser
            );

            log.info("Produit ajouté à l'inventaire: {} - Qté physique: {}, Écart: {}",
                    selectedProduct.getName(), physicalQuantity, line.getDifference());

            productAdded = true;

            DialogUtils.showSuccess("Produit ajouté",
                    String.format("Le produit '%s' a été ajouté à l'inventaire.\n\nÉcart: %d",
                            selectedProduct.getName(), line.getDifference()));

            closeDialog();
        } catch (Exception e) {
            log.error("Erreur lors de l'ajout du produit à l'inventaire", e);
            DialogUtils.showError("Erreur", "Impossible d'ajouter le produit: " + e.getMessage());
        }
    }

    @FXML
    private void handleCancel() {
        closeDialog();
    }

    private void closeDialog() {
        Stage stage = (Stage) cancelButton.getScene().getWindow();
        stage.close();
    }
}
