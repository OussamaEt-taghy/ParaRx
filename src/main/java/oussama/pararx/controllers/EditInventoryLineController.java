package oussama.pararx.controllers;

import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.InventoryLine;
import oussama.pararx.services.InventoryService;
import oussama.pararx.utils.DialogUtils;

import java.net.URL;
import java.util.ResourceBundle;

@Slf4j
public class EditInventoryLineController implements Initializable {

    @FXML private Label productNameLabel;
    @FXML private Label productBarcodeLabel;
    @FXML private Label systemQuantityLabel;
    @FXML private TextField physicalQuantityField;
    @FXML private FontIcon differenceIcon;
    @FXML private Label differenceLabel;
    @FXML private TextArea notesField;
    @FXML private Button cancelButton;
    @FXML private Button saveButton;

    private final InventoryService inventoryService;
    private InventoryLine inventoryLine;
    private boolean saved = false;

    public EditInventoryLineController() {
        this.inventoryService = new InventoryService();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        // Listener pour calculer l'écart en temps réel
        physicalQuantityField.textProperty().addListener((obs, oldValue, newValue) -> {
            updateDifferencePreview();
        });

        // Validation: accepter seulement les chiffres
        physicalQuantityField.textProperty().addListener((observable, oldValue, newValue) -> {
            if (!newValue.matches("\\d*")) {
                physicalQuantityField.setText(oldValue);
            }
        });
    }

    public void setInventoryLine(InventoryLine line) {
        this.inventoryLine = line;

        // Afficher les informations du produit
        productNameLabel.setText(line.getProduct().getName());
        productBarcodeLabel.setText("Code-barres: " + line.getProduct().getCodeBarre());

        // Quantités
        systemQuantityLabel.setText(String.valueOf(line.getSystemQuantity()));
        physicalQuantityField.setText(String.valueOf(line.getPhysicalQuantity()));

        // Notes (si disponible)
        if (line.getNotes() != null) {
            notesField.setText(line.getNotes());
        }

        // Calculer l'écart initial
        updateDifferencePreview();
    }

    private void updateDifferencePreview() {
        try {
            String physicalText = physicalQuantityField.getText().trim();
            if (physicalText.isEmpty()) {
                differenceLabel.setText("Aucun écart");
                differenceIcon.setIconLiteral("mdi2a-alert-circle");
                differenceIcon.setIconColor(javafx.scene.paint.Paint.valueOf("#F59E0B"));
                return;
            }

            int physicalQty = Integer.parseInt(physicalText);
            int systemQty = inventoryLine.getSystemQuantity();
            int difference = physicalQty - systemQty;

            if (difference > 0) {
                // Surplus
                differenceLabel.setText("Surplus de +" + difference);
                differenceLabel.setStyle("-fx-text-fill: #00A896;");
                differenceIcon.setIconLiteral("mdi2p-plus-circle");
                differenceIcon.setIconColor(javafx.scene.paint.Paint.valueOf("#00A896"));
            } else if (difference < 0) {
                // Manquant
                differenceLabel.setText("Manquant de " + difference);
                differenceLabel.setStyle("-fx-text-fill: #D62828;");
                differenceIcon.setIconLiteral("mdi2m-minus-circle");
                differenceIcon.setIconColor(javafx.scene.paint.Paint.valueOf("#D62828"));
            } else {
                // Aucun écart
                differenceLabel.setText("Aucun écart");
                differenceLabel.setStyle("-fx-text-fill: #0077B6;");
                differenceIcon.setIconLiteral("mdi2c-check-circle");
                differenceIcon.setIconColor(javafx.scene.paint.Paint.valueOf("#0077B6"));
            }

        } catch (NumberFormatException e) {
            differenceLabel.setText("Aucun écart");
            differenceIcon.setIconLiteral("mdi2a-alert-circle");
            differenceIcon.setIconColor(javafx.scene.paint.Paint.valueOf("#F59E0B"));
        }
    }

    @FXML
    private void handleSave() {
        // Validation
        String physicalText = physicalQuantityField.getText().trim();
        if (physicalText.isEmpty()) {
            DialogUtils.showWarning("Champ requis", "Veuillez entrer la quantité physique comptée.");
            physicalQuantityField.requestFocus();
            return;
        }

        try {
            int physicalQuantity = Integer.parseInt(physicalText);

            if (physicalQuantity < 0) {
                DialogUtils.showWarning("Quantité invalide", "La quantité doit être un nombre positif.");
                physicalQuantityField.requestFocus();
                return;
            }

            // Mettre à jour la ligne d'inventaire
            inventoryLine.setPhysicalQuantity(physicalQuantity);

            // Mettre à jour les notes si renseignées
            String notes = notesField.getText().trim();
            if (!notes.isEmpty()) {
                inventoryLine.setNotes(notes);
            }

            // Sauvegarder dans la base de données
            inventoryService.updateInventoryLine(inventoryLine);

            saved = true;
            DialogUtils.showSuccess("Modification réussie",
                "La quantité physique a été modifiée avec succès.");

            // Fermer le dialogue
            Stage stage = (Stage) saveButton.getScene().getWindow();
            stage.close();

        } catch (NumberFormatException e) {
            DialogUtils.showWarning("Quantité invalide", "Veuillez entrer un nombre valide.");
            physicalQuantityField.requestFocus();
        } catch (Exception e) {
            log.error("Erreur lors de la modification de la ligne d'inventaire", e);
            DialogUtils.showError("Erreur", "Impossible de modifier la ligne: " + e.getMessage());
        }
    }

    @FXML
    private void handleCancel() {
        Stage stage = (Stage) cancelButton.getScene().getWindow();
        stage.close();
    }

    public boolean isSaved() {
        return saved;
    }
}