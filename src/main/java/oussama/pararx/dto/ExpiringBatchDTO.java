package oussama.pararx.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.UUID;

/**
 * DTO pour afficher les informations des lots proches de la péremption
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExpiringBatchDTO {

    private UUID batchId;
    private String batchNumber;
    private UUID productId;
    private String productName;
    private String productCode;
    private Integer quantity;
    private LocalDate expirationDate;
    private long daysUntilExpiration;
    private String urgencyLevel; // "CRITICAL", "WARNING", "INFO"

    /**
     * Détermine le niveau d'urgence en fonction des jours restants
     */
    public static String determineUrgencyLevel(long daysUntilExpiration) {
        if (daysUntilExpiration <= 7) {
            return "CRITICAL";
        } else if (daysUntilExpiration <= 30) {
            return "WARNING";
        } else {
            return "INFO";
        }
    }
}