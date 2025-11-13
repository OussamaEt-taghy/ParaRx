package oussama.pararx.enums;

/**
 * Énumération des méthodes de paiement supportées
 */
public enum PaymentMethod {
    CASH("Espèces", "mdi2c-cash", "#00A896"),
    CARD("Carte bancaire", "mdi2c-credit-card", "#0077B6");

    private final String displayName;
    private final String icon;
    private final String color;

    PaymentMethod(String displayName, String icon, String color) {
        this.displayName = displayName;
        this.icon = icon;
        this.color = color;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getIcon() {
        return icon;
    }

    public String getColor() {
        return color;
    }

    @Override
    public String toString() {
        return displayName;
    }
}