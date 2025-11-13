package oussama.pararx.dialogs;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Paint;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.entities.Product;
import oussama.pararx.enums.PaymentMethod;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;

/**
 * Dialogue moderne de checkout pour le processus de paiement
 */
public class CheckoutDialog extends Dialog<CheckoutResult> {

    private final Map<Product, Integer> cart;
    private final BigDecimal subtotal;
    private final BigDecimal tax;
    private final BigDecimal total;

    // UI Components
    private ComboBox<PaymentMethod> paymentMethodCombo;
    private VBox cashPaymentSection;
    private TextField cashReceivedField;
    private Label changeLabel;
    private Label changeAmountLabel;
    private Button processPaymentButton;

    // Formatage monétaire
    private static final NumberFormat CURRENCY_FORMATTER;

    static {
        CURRENCY_FORMATTER = NumberFormat.getCurrencyInstance(new Locale("fr", "MA"));
        if (CURRENCY_FORMATTER instanceof java.text.DecimalFormat) {
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setPositiveSuffix(" DH");
            ((java.text.DecimalFormat) CURRENCY_FORMATTER).setNegativeSuffix(" DH");
        }
    }

    public CheckoutDialog(Map<Product, Integer> cart, BigDecimal subtotal, BigDecimal tax, BigDecimal total) {
        this.cart = cart;
        this.subtotal = subtotal;
        this.tax = tax;
        this.total = total;

        System.out.println("[CHECKOUT_DIALOG] Constructor - Subtotal: " + subtotal + ", Tax: " + tax + ", Total: " + total);

        initializeDialog();
        createContent();
        setupEventHandlers();

        // Focus sur le champ de montant reçu par défaut
        Platform.runLater(() -> cashReceivedField.requestFocus());
    }

    private void initializeDialog() {
        setTitle("Processus de Paiement");
        setHeaderText(null);
        setResizable(false);

        // Appliquer le CSS
        try {
            getDialogPane().getStylesheets().add(
                getClass().getResource("/oussama/pararx/css/pos-styles.css").toExternalForm()
            );
        } catch (Exception e) {
            // CSS non trouvé, continuer sans
        }

        // Types de boutons
        getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // Personnaliser les boutons
        Button okButton = (Button) getDialogPane().lookupButton(ButtonType.OK);
        okButton.setText("Finaliser Paiement");
        okButton.getStyleClass().addAll("dialog-btn-primary");
        okButton.setDisable(true); // Désactivé par défaut
        this.processPaymentButton = okButton;

        Button cancelButton = (Button) getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelButton.setText("Annuler");
        cancelButton.getStyleClass().addAll("dialog-btn-secondary");

        // Convertir le résultat
        setResultConverter(dialogButton -> {
            if (dialogButton == ButtonType.OK) {
                return createCheckoutResult();
            }
            return null;
        });
    }

    private void createContent() {
        VBox content = new VBox(20);
        content.setPadding(new Insets(20));
        content.setAlignment(Pos.TOP_LEFT);

        // Header avec icône
        HBox header = createHeader();

        // Résumé de la commande
        VBox orderSummary = createOrderSummary();

        // Section méthode de paiement
        VBox paymentSection = createPaymentSection();

        content.getChildren().addAll(header, orderSummary, new Separator(), paymentSection);
        getDialogPane().setContent(content);
    }

    private HBox createHeader() {
        HBox header = new HBox(15);
        header.setAlignment(Pos.CENTER_LEFT);

        // Icône container
        VBox iconContainer = new VBox();
        iconContainer.setAlignment(Pos.CENTER);
        iconContainer.setStyle("-fx-background-color: rgba(0, 168, 150, 0.12); -fx-background-radius: 50%; " +
                              "-fx-min-width: 56; -fx-min-height: 56; -fx-max-width: 56; -fx-max-height: 56;");

        FontIcon icon = new FontIcon("mdi2c-cash-register");
        icon.setIconSize(28);
        icon.setIconColor(Paint.valueOf("#00A896"));
        iconContainer.getChildren().add(icon);

        // Titre et message
        VBox textContainer = new VBox(5);
        textContainer.setAlignment(Pos.CENTER_LEFT);

        Label titleLabel = new Label("Finaliser la Vente");
        titleLabel.setFont(Font.font("System", FontWeight.BOLD, 18));
        titleLabel.setStyle("-fx-text-fill: #1a202c;");

        Label messageLabel = new Label("Choisissez le mode de paiement et finalisez la transaction");
        messageLabel.setFont(Font.font("System", 13));
        messageLabel.setStyle("-fx-text-fill: #64748B;");
        messageLabel.setWrapText(true);
        messageLabel.setMaxWidth(350);

        textContainer.getChildren().addAll(titleLabel, messageLabel);
        header.getChildren().addAll(iconContainer, textContainer);

        return header;
    }

    private VBox createOrderSummary() {
        VBox summary = new VBox(10);
        summary.getStyleClass().add("dialog-form");

        Label summaryTitle = new Label("Résumé de la Commande");
        summaryTitle.setFont(Font.font("System", FontWeight.BOLD, 14));
        summaryTitle.setStyle("-fx-text-fill: #374151;");

        // Détails de la commande
        VBox details = new VBox(8);
        details.setStyle("-fx-background-color: #F8F9FA; -fx-background-radius: 8; -fx-padding: 15;");

        // Nombre d'articles
        int totalItems = cart.values().stream().mapToInt(Integer::intValue).sum();
        HBox itemsRow = createSummaryRow("Articles:", totalItems + " article" + (totalItems > 1 ? "s" : ""));

        // Sous-total
        HBox subtotalRow = createSummaryRow("Sous-total:", CURRENCY_FORMATTER.format(subtotal));

        // TVA
        HBox taxRow = createSummaryRow("TVA (%):", CURRENCY_FORMATTER.format(tax));

        // Séparateur
        Separator separator = new Separator();
        separator.setStyle("-fx-background-color: #E9ECEF;");

        // Total
        HBox totalRow = createSummaryRow("TOTAL:", CURRENCY_FORMATTER.format(total));
        totalRow.setStyle("-fx-font-weight: bold; -fx-font-size: 16px;");
        Label totalLabel = (Label) totalRow.getChildren().get(2); // Index 2: Label, Spacer, ValueLabel
        totalLabel.setStyle("-fx-text-fill: #00A896; -fx-font-weight: bold; -fx-font-size: 18px;");

        details.getChildren().addAll(itemsRow, subtotalRow, taxRow, separator, totalRow);
        summary.getChildren().addAll(summaryTitle, details);

        return summary;
    }

    private HBox createSummaryRow(String label, String value) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER);

        Label labelControl = new Label(label);
        labelControl.setStyle("-fx-text-fill: #475569; -fx-font-weight: 600;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label valueControl = new Label(value);
        valueControl.setStyle("-fx-text-fill: #1a202c; -fx-font-weight: bold;");

        row.getChildren().addAll(labelControl, spacer, valueControl);
        return row;
    }

    private VBox createPaymentSection() {
        VBox section = new VBox(15);
        section.getStyleClass().add("dialog-form");

        Label paymentTitle = new Label("Méthode de Paiement");
        paymentTitle.setFont(Font.font("System", FontWeight.BOLD, 14));
        paymentTitle.setStyle("-fx-text-fill: #374151;");

        // ComboBox des méthodes de paiement
        paymentMethodCombo = new ComboBox<>();
        paymentMethodCombo.getItems().addAll(PaymentMethod.values());
        paymentMethodCombo.setValue(PaymentMethod.CASH); // Par défaut espèces
        paymentMethodCombo.getStyleClass().add("dialog-field");
        paymentMethodCombo.setMaxWidth(Double.MAX_VALUE);

        // Section spécifique au paiement en espèces
        cashPaymentSection = createCashPaymentSection();

        section.getChildren().addAll(paymentTitle, paymentMethodCombo, cashPaymentSection);
        return section;
    }

    private VBox createCashPaymentSection() {
        VBox section = new VBox(12);

        Label cashLabel = new Label("Montant Reçu:");
        cashLabel.getStyleClass().add("dialog-field-label");

        cashReceivedField = new TextField();
        cashReceivedField.setPromptText("Entrez le montant reçu en espèces");
        cashReceivedField.getStyleClass().add("dialog-field");

        // Section du rendu
        VBox changeSection = new VBox(8);
        changeSection.setStyle("-fx-background-color: #E8F5E8; -fx-background-radius: 8; -fx-padding: 15;");
        changeSection.setVisible(false);

        changeLabel = new Label("Rendu à donner:");
        changeLabel.setFont(Font.font("System", FontWeight.BOLD, 14));
        changeLabel.setStyle("-fx-text-fill: #16A085;");

        changeAmountLabel = new Label("0.00 DH");
        changeAmountLabel.setFont(Font.font("System", FontWeight.BOLD, 24));
        changeAmountLabel.setStyle("-fx-text-fill: #00A896;");

        changeSection.getChildren().addAll(changeLabel, changeAmountLabel);

        section.getChildren().addAll(cashLabel, cashReceivedField, changeSection);
        return section;
    }

    private void setupEventHandlers() {
        // Gestion du changement de méthode de paiement
        paymentMethodCombo.setOnAction(e -> {
            PaymentMethod selected = paymentMethodCombo.getValue();
            cashPaymentSection.setVisible(selected == PaymentMethod.CASH);
            updatePaymentButton();
        });

        // Calcul automatique du rendu
        cashReceivedField.textProperty().addListener((obs, oldVal, newVal) -> {
            calculateChange();
            updatePaymentButton();
        });

        // Permettre seulement les nombres dans le champ montant
        cashReceivedField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("\\d*([.]\\d{0,2})?")) {
                cashReceivedField.setText(oldVal);
            }
        });
    }

    private void calculateChange() {
        try {
            String receivedText = cashReceivedField.getText().trim();
            if (!receivedText.isEmpty()) {
                BigDecimal received = new BigDecimal(receivedText);
                BigDecimal change = received.subtract(total);

                VBox changeSection = (VBox) cashPaymentSection.getChildren().get(2);

                if (change.compareTo(BigDecimal.ZERO) >= 0) {
                    // Montant suffisant
                    changeAmountLabel.setText(CURRENCY_FORMATTER.format(change));
                    changeAmountLabel.setStyle("-fx-text-fill: #00A896; -fx-font-weight: bold; -fx-font-size: 24px;");
                    changeSection.setStyle("-fx-background-color: #E8F5E8; -fx-background-radius: 8; -fx-padding: 15;");
                    changeSection.setVisible(true);
                } else {
                    // Montant insuffisant
                    BigDecimal missing = change.abs();
                    changeAmountLabel.setText("Manque: " + CURRENCY_FORMATTER.format(missing));
                    changeAmountLabel.setStyle("-fx-text-fill: #D62828; -fx-font-weight: bold; -fx-font-size: 20px;");
                    changeSection.setStyle("-fx-background-color: #FFEAEA; -fx-background-radius: 8; -fx-padding: 15;");
                    changeSection.setVisible(true);
                }
            } else {
                VBox changeSection = (VBox) cashPaymentSection.getChildren().get(2);
                changeSection.setVisible(false);
            }
        } catch (NumberFormatException e) {
            VBox changeSection = (VBox) cashPaymentSection.getChildren().get(2);
            changeSection.setVisible(false);
        }
    }

    private void updatePaymentButton() {
        PaymentMethod method = paymentMethodCombo.getValue();
        boolean canProcess = false;

        if (method == PaymentMethod.CASH) {
            try {
                String receivedText = cashReceivedField.getText().trim();
                System.out.println("[UPDATE_BUTTON] Texte recu: '" + receivedText + "'");

                if (!receivedText.isEmpty()) {
                    BigDecimal received = new BigDecimal(receivedText);
                    System.out.println("[UPDATE_BUTTON] Received BigDecimal: " + received);
                    System.out.println("[UPDATE_BUTTON] Total BigDecimal: " + total);

                    int comparison = received.compareTo(total);
                    System.out.println("[UPDATE_BUTTON] Comparison result: " + comparison + " (>= 0 means sufficient)");

                    canProcess = comparison >= 0;
                    System.out.println("[UPDATE_BUTTON] Can process: " + canProcess);
                }
            } catch (NumberFormatException e) {
                System.err.println("[UPDATE_BUTTON] NumberFormatException: " + e.getMessage());
                canProcess = false;
            }
        } else {
            // Pour les autres méthodes de paiement (à implémenter plus tard)
            canProcess = false;
        }

        System.out.println("[UPDATE_BUTTON] Final - Button will be " + (canProcess ? "ENABLED" : "DISABLED"));
        processPaymentButton.setDisable(!canProcess);
    }

    private CheckoutResult createCheckoutResult() {
        PaymentMethod method = paymentMethodCombo.getValue();
        BigDecimal amountReceived = BigDecimal.ZERO;
        BigDecimal change = BigDecimal.ZERO;

        if (method == PaymentMethod.CASH) {
            try {
                amountReceived = new BigDecimal(cashReceivedField.getText().trim());
                change = amountReceived.subtract(total);
                if (change.compareTo(BigDecimal.ZERO) < 0) {
                    change = BigDecimal.ZERO;
                }
            } catch (NumberFormatException e) {
                return null;
            }
        }

        return new CheckoutResult(
            method,
            cart,
            subtotal,
            tax,
            total,
            amountReceived,
            change
        );
    }
}