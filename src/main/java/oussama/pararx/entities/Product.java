package oussama.pararx.entities;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import oussama.pararx.enums.ProductStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "products",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_product_code_barre", columnNames = "codeBarre")
        },
        indexes = {
                @Index(name = "idx_product_name", columnList = "name"),
                @Index(name = "idx_product_code_barre", columnList = "codeBarre")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(unique = true, nullable = false, length = 50)
    private String codeBarre;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal purchasePrice;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal sellingPrice;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ProductStatus status = ProductStatus.ACTIVE;

    @Column(nullable = false)
    private Integer minStockLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "segment_id", nullable = false)
    private Segment segment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @OneToOne(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private Stock stock;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL)
    @Builder.Default
    private List<Movement> movements = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL)
    @Builder.Default
    private List<SaleItem> saleItems = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL)
    @Builder.Default
    private List<InventoryLine> inventoryLines = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL)
    @Builder.Default
    private List<Batch> batches = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(length = 50)
    private String createdBy;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    @Column(length = 50)
    private String updatedBy;

    /**
     * Calcule le prix de vente TTC
     */
    public BigDecimal getSellingPriceWithVat() {
        if (sellingPrice == null || vatRate == null) {
            return sellingPrice;
        }
        BigDecimal vatMultiplier = BigDecimal.ONE.add(vatRate.divide(BigDecimal.valueOf(100)));
        return sellingPrice.multiply(vatMultiplier);
    }

    /**
     * Calcule la marge bénéficiaire
     */
    public BigDecimal getMargin() {
        if (sellingPrice == null || purchasePrice == null) {
            return BigDecimal.ZERO;
        }
        return sellingPrice.subtract(purchasePrice);
    }

    /**
     * Calcule le pourcentage de marge
     */
    public BigDecimal getMarginPercentage() {
        if (purchasePrice == null || purchasePrice.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal margin = getMargin();
        return margin.divide(purchasePrice, 4, BigDecimal.ROUND_HALF_UP)
                    .multiply(BigDecimal.valueOf(100));
    }

    /**
     * Vérifie si le produit est actif
     */
    public Boolean getIsActive() {
        return status == ProductStatus.ACTIVE;
    }

    /**
     * Méthode utilitaire pour définir le statut via un boolean
     */
    public void setIsActive(Boolean isActive) {
        this.status = isActive ? ProductStatus.ACTIVE : ProductStatus.INACTIVE;
    }

    /**
     * Obtient la quantité actuelle en stock
     */
    public Integer getCurrentStock() {
        return stock != null ? stock.getCurrentQuantity() : 0;
    }

    /**
     * Vérifie si le stock est faible
     */
    public Boolean isLowStock() {
        return getCurrentStock() <= minStockLevel;
    }

    @Override
    public String toString() {
        return "Product{" +
                "id=" + id +
                ", codeBarre='" + codeBarre + '\'' +
                ", name='" + name + '\'' +
                ", status=" + status +
                '}';
    }
}
