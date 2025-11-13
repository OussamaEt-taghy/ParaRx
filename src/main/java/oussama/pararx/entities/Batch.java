package oussama.pararx.entities;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import oussama.pararx.enums.BatchStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Entité représentant un lot de produits avec date d'expiration
 * Permet la gestion FIFO et la traçabilité des produits pharmaceutiques
 */
@Entity
@Table(name = "batches",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_batch_number", columnNames = "batchNumber")
        },
        indexes = {
                @Index(name = "idx_batch_number", columnList = "batchNumber"),
                @Index(name = "idx_batch_product", columnList = "product_id"),
                @Index(name = "idx_batch_expiration", columnList = "expirationDate"),
                @Index(name = "idx_batch_status", columnList = "status")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Batch {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    /**
     * Numéro unique du lot (ex: LOT-DOL-2025-001)
     */
    @Column(unique = true, nullable = false, length = 50)
    private String batchNumber;

    /**
     * Produit associé à ce lot
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    /**
     * Quantité initiale lors de la réception du lot
     */
    @Column(nullable = false)
    private Integer initialQuantity;

    /**
     * Quantité restante disponible dans ce lot
     * (Colonne 'quantity' en BDD pour compatibilité)
     */
    @Column(name = "quantity", nullable = false)
    @Builder.Default
    private Integer remainingQuantity = 0;

    /**
     * Date d'expiration du lot
     */
    @Column(nullable = false)
    private LocalDate expirationDate;

    /**
     * Date de réception du lot
     */
    @Column(nullable = false)
    private LocalDate receivedDate;

    /**
     * Statut du lot (ACTIVE, EXPIRED, RECALLED, SOLD_OUT, QUARANTINE)
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private BatchStatus status = BatchStatus.ACTIVE;

    /**
     * Fournisseur du lot (peut être différent du fournisseur par défaut du produit)
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    /**
     * Notes ou remarques sur le lot
     */
    @Column(length = 500)
    private String notes;

    /**
     * Prix d'achat spécifique pour ce lot (peut varier selon les périodes)
     */
    @Column(precision = 10, scale = 2)
    private java.math.BigDecimal purchasePrice;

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
     * Calcule le nombre de jours avant expiration
     * @return nombre de jours (négatif si déjà expiré)
     */
    public long getDaysUntilExpiration() {
        return ChronoUnit.DAYS.between(LocalDate.now(), expirationDate);
    }

    /**
     * Vérifie si le lot est expiré
     * @return true si la date d'expiration est dépassée
     */
    public boolean isExpired() {
        return LocalDate.now().isAfter(expirationDate);
    }

    /**
     * Vérifie si le lot expire bientôt (dans les X jours)
     * @param days nombre de jours
     * @return true si expire dans moins de X jours
     */
    public boolean isExpiringSoon(int days) {
        long daysUntilExpiration = getDaysUntilExpiration();
        return daysUntilExpiration >= 0 && daysUntilExpiration <= days;
    }

    /**
     * Vérifie si le lot est vide (quantité restante = 0)
     * @return true si la quantité restante est 0
     */
    public boolean isSoldOut() {
        return remainingQuantity == 0;
    }

    /**
     * Calcule le pourcentage de stock restant
     * @return pourcentage (0-100)
     */
    public double getStockPercentage() {
        if (initialQuantity == null || initialQuantity == 0) {
            return 0.0;
        }
        return (remainingQuantity.doubleValue() / initialQuantity.doubleValue()) * 100;
    }

    /**
     * Réduit la quantité restante du lot (lors d'une vente)
     * @param amount quantité à retirer
     * @throws IllegalArgumentException si la quantité est insuffisante
     */
    public void reduceQuantity(Integer amount) {
        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("La quantité doit être positive");
        }
        if (remainingQuantity < amount) {
            throw new IllegalArgumentException(
                String.format("Quantité insuffisante dans le lot %s. Disponible: %d, Demandé: %d",
                    batchNumber, remainingQuantity, amount)
            );
        }
        this.remainingQuantity -= amount;

        // Mettre à jour le statut si le lot est vide
        if (this.remainingQuantity == 0) {
            this.status = BatchStatus.SOLD_OUT;
        }
    }

    /**
     * Augmente la quantité restante du lot (lors d'un retour ou correction)
     * @param amount quantité à ajouter
     */
    public void increaseQuantity(Integer amount) {
        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("La quantité doit être positive");
        }
        this.remainingQuantity += amount;

        // Réactiver le lot s'il était vide
        if (this.status == BatchStatus.SOLD_OUT && this.remainingQuantity > 0) {
            this.status = BatchStatus.ACTIVE;
        }
    }

    /**
     * Met à jour le statut du lot en fonction de sa date d'expiration
     */
    public void updateStatusBasedOnExpiration() {
        if (isExpired() && this.status == BatchStatus.ACTIVE) {
            this.status = BatchStatus.EXPIRED;
        }
    }

    /**
     * Génère un numéro de lot automatique
     * Format: LOT-{CODE_PRODUIT}-{ANNEE}{MOIS}{JOUR}-{SEQUENCE}
     */
    public static String generateBatchNumber(String productCode, int sequence) {
        LocalDate now = LocalDate.now();
        return String.format("LOT-%s-%04d%02d%02d-%03d",
            productCode,
            now.getYear(),
            now.getMonthValue(),
            now.getDayOfMonth(),
            sequence
        );
    }

    @Override
    public String toString() {
        return "Batch{" +
                "id=" + id +
                ", batchNumber='" + batchNumber + '\'' +
                ", remainingQuantity=" + remainingQuantity +
                ", expirationDate=" + expirationDate +
                ", status=" + status +
                '}';
    }
}