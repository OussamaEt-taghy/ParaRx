package oussama.pararx.dialogs;

import oussama.pararx.entities.Product;
import oussama.pararx.enums.PaymentMethod;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Résultat du processus de checkout
 */
public class CheckoutResult {
    private final PaymentMethod paymentMethod;
    private final Map<Product, Integer> cart;
    private final BigDecimal subtotal;
    private final BigDecimal tax;
    private final BigDecimal total;
    private final BigDecimal amountReceived;
    private final BigDecimal change;

    public CheckoutResult(PaymentMethod paymentMethod,
                         Map<Product, Integer> cart,
                         BigDecimal subtotal,
                         BigDecimal tax,
                         BigDecimal total,
                         BigDecimal amountReceived,
                         BigDecimal change) {
        this.paymentMethod = paymentMethod;
        this.cart = cart;
        this.subtotal = subtotal;
        this.tax = tax;
        this.total = total;
        this.amountReceived = amountReceived;
        this.change = change;
    }

    // Getters
    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public Map<Product, Integer> getCart() {
        return cart;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getTax() {
        return tax;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getAmountReceived() {
        return amountReceived;
    }

    public BigDecimal getChange() {
        return change;
    }

    @Override
    public String toString() {
        return "CheckoutResult{" +
                "paymentMethod=" + paymentMethod +
                ", total=" + total +
                ", amountReceived=" + amountReceived +
                ", change=" + change +
                '}';
    }
}