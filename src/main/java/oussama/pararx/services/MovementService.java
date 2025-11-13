package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Movement;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Stock;
import oussama.pararx.entities.User;
import oussama.pararx.enums.MovementType;
import oussama.pararx.repositories.MovementRepository;
import oussama.pararx.repositories.StockRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service pour la gestion des mouvements de stock
 */
@Slf4j
public class MovementService {

    private final MovementRepository movementRepository;
    private final StockRepository stockRepository;
    private final BatchService batchService;

    public MovementService() {
        this.movementRepository = new MovementRepository();
        this.stockRepository = new StockRepository();
        this.batchService = new BatchService();
    }

    /**
     * Enregistre un mouvement d'entrée (réception de stock)
     */
    public Movement recordEntry(Product product, int quantity, User user, String createdBy) {
        log.info("Enregistrement d'une entrée de stock: {} unités de {}", quantity, product.getName());

        try {
            // Créer le mouvement
            Movement movement = Movement.builder()
                    .type(MovementType.IN)
                    .quantity(quantity)
                    .product(product)
                    .user(user)
                    .createdBy(createdBy)
                    .build();

            // Sauvegarder le mouvement
            Movement savedMovement = movementRepository.save(movement);

            // Mettre à jour le stock
            Stock stock = product.getStock();
            if (stock != null) {
                stock.setCurrentQuantity(stock.getCurrentQuantity() + quantity);
                stockRepository.save(stock);
                log.info("Stock mis à jour: {} -> {}",
                    stock.getCurrentQuantity() - quantity,
                    stock.getCurrentQuantity());
            }

            return savedMovement;
        } catch (Exception e) {
            log.error("Erreur lors de l'enregistrement de l'entrée", e);
            throw new RuntimeException("Erreur lors de l'enregistrement de l'entrée: " + e.getMessage(), e);
        }
    }

    /**
     * Enregistre un mouvement de sortie (vente ou perte)
     */
    public Movement recordExit(Product product, int quantity, User user, String createdBy) {
        log.info("Enregistrement d'une sortie de stock: {} unités de {}", quantity, product.getName());

        try {
            // Vérifier le stock disponible
            Stock stock = product.getStock();
            if (stock == null || stock.getCurrentQuantity() < quantity) {
                throw new IllegalStateException(
                    String.format("Stock insuffisant pour %s. Disponible: %d, Demandé: %d",
                        product.getName(),
                        stock != null ? stock.getCurrentQuantity() : 0,
                        quantity));
            }

            // Créer le mouvement
            Movement movement = Movement.builder()
                    .type(MovementType.OUT)
                    .quantity(quantity)
                    .product(product)
                    .user(user)
                    .createdBy(createdBy)
                    .build();

            // Sauvegarder le mouvement
            Movement savedMovement = movementRepository.save(movement);

            // ✅ FIFO: Réduire les quantités des lots selon FIFO
            System.out.println("[FIFO] Réduction FIFO de " + quantity + " unités pour " + product.getName());
            batchService.reduceQuantityFIFO(product.getId(), quantity);

            // ✅ Resynchroniser le stock après la réduction des lots
            System.out.println("[SYNC] Synchronisation du stock après vente");
            batchService.synchronizeStockForProduct(product.getId());

            return savedMovement;
        } catch (Exception e) {
            log.error("Erreur lors de l'enregistrement de la sortie", e);
            throw new RuntimeException("Erreur lors de l'enregistrement de la sortie: " + e.getMessage(), e);
        }
    }

    /**
     * Enregistre un ajustement de stock
     */
    public Movement recordAdjustment(Product product, int quantity, User user, String createdBy) {
        log.info("Enregistrement d'un ajustement de stock: {} unités de {}", quantity, product.getName());

        try {
            // Créer le mouvement
            Movement movement = Movement.builder()
                    .type(MovementType.ADJUSTMENT)
                    .quantity(Math.abs(quantity))
                    .product(product)
                    .user(user)
                    .createdBy(createdBy)
                    .build();

            // Sauvegarder le mouvement
            Movement savedMovement = movementRepository.save(movement);

            // Mettre à jour le stock
            Stock stock = product.getStock();
            if (stock != null) {
                int oldQuantity = stock.getCurrentQuantity();
                stock.setCurrentQuantity(oldQuantity + quantity);
                stockRepository.save(stock);
                log.info("Stock ajusté: {} -> {}", oldQuantity, stock.getCurrentQuantity());
            }

            return savedMovement;
        } catch (Exception e) {
            log.error("Erreur lors de l'ajustement", e);
            throw new RuntimeException("Erreur lors de l'ajustement: " + e.getMessage(), e);
        }
    }

    /**
     * Récupère tous les mouvements
     */
    public List<Movement> getAllMovements() {
        return movementRepository.findAll();
    }

    /**
     * Récupère les mouvements par produit
     */
    public List<Movement> getMovementsByProduct(Product product) {
        return movementRepository.findByProduct(product);
    }

    /**
     * Récupère les mouvements par type
     */
    public List<Movement> getMovementsByType(MovementType type) {
        return movementRepository.findByType(type);
    }

    /**
     * Récupère les mouvements par période
     */
    public List<Movement> getMovementsByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        return movementRepository.findByDateRange(startDate, endDate);
    }

    /**
     * Récupère les mouvements du jour
     */
    public List<Movement> getTodayMovements() {
        return movementRepository.findTodayMovements();
    }

    /**
     * Supprime un mouvement
     */
    public void deleteMovement(Movement movement) {
        movementRepository.delete(movement);
    }
}
