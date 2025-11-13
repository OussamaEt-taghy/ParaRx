package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Batch;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Stock;
import oussama.pararx.repositories.BatchRepository;
import oussama.pararx.repositories.StockRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Service pour la gestion des lots de produits
 */
@Slf4j
public class BatchService {

    private final BatchRepository batchRepository;
    private final StockRepository stockRepository;

    public BatchService() {
        this.batchRepository = new BatchRepository();
        this.stockRepository = new StockRepository();
    }

    /**
     * Crée un nouveau lot ET met à jour le stock automatiquement
     */
    public Batch createBatch(Batch batch) {
        try {
            log.info("Création d'un nouveau lot: {}", batch.getBatchNumber());

            // Vérifier que la quantité initiale est définie
            if (batch.getInitialQuantity() == null) {
                batch.setInitialQuantity(batch.getRemainingQuantity());
            }

            // Vérifier que la date de réception est définie
            if (batch.getReceivedDate() == null) {
                batch.setReceivedDate(LocalDate.now());
            }

            // Sauvegarder le lot
            Batch savedBatch = batchRepository.save(batch);

            // SYNCHRONISATION AUTOMATIQUE DU STOCK
            synchronizeStockForProduct(batch.getProduct().getId());

            log.info("Lot créé avec succès et stock synchronisé");
            return savedBatch;
        } catch (Exception e) {
            log.error("Erreur lors de la création du lot", e);
            throw new RuntimeException("Erreur lors de la création du lot: " + e.getMessage(), e);
        }
    }

    /**
     * Met à jour un lot existant ET synchronise le stock automatiquement
     */
    public Batch updateBatch(Batch batch) {
        try {
            log.info("Mise à jour du lot: {}", batch.getBatchNumber());

            // Sauvegarder les modifications
            Batch updatedBatch = batchRepository.save(batch);

            // SYNCHRONISATION AUTOMATIQUE DU STOCK après mise à jour
            // Exemple: QUARANTINE → ACTIVE (le stock doit être recalculé)
            synchronizeStockForProduct(batch.getProduct().getId());

            log.info("Lot mis à jour et stock synchronisé");
            return updatedBatch;
        } catch (Exception e) {
            log.error("Erreur lors de la mise à jour du lot", e);
            throw new RuntimeException("Erreur lors de la mise à jour du lot: " + e.getMessage(), e);
        }
    }

    /**
     * Trouve un lot par son ID
     */
    public Optional<Batch> findById(UUID id) {
        return batchRepository.findById(id);
    }

    /**
     * Trouve un lot par son numéro
     */
    public Optional<Batch> findByBatchNumber(String batchNumber) {
        return batchRepository.findByBatchNumber(batchNumber);
    }

    /**
     * Récupère tous les lots
     */
    public List<Batch> findAll() {
        return batchRepository.findAll();
    }

    /**
     * Récupère tous les lots actifs
     */
    public List<Batch> findAllActive() {
        return batchRepository.findAllActive();
    }

    /**
     * Récupère les lots d'un produit spécifique
     */
    public List<Batch> findByProduct(UUID productId) {
        return batchRepository.findByProduct(productId);
    }

    /**
     * Récupère les lots actifs d'un produit (pour FIFO)
     */
    public List<Batch> findActiveByProduct(UUID productId) {
        return batchRepository.findActiveByProduct(productId);
    }

    /**
     * Récupère les lots qui expirent dans X jours
     */
    public List<Batch> findExpiringSoon(int days) {
        return batchRepository.findExpiringSoon(days);
    }

    /**
     * Récupère les lots expirés
     */
    public List<Batch> findExpired() {
        return batchRepository.findExpired();
    }

    /**
     * Compte le nombre de lots expirant bientôt
     */
    public long countExpiringSoon(int days) {
        return batchRepository.countExpiringSoon(days);
    }

    /**
     * Compte le nombre de lots expirés
     */
    public long countExpired() {
        return batchRepository.countExpired();
    }

    /**
     * Met à jour le statut de tous les lots expirés
     */
    public int updateExpiredBatchesStatus() {
        return batchRepository.updateExpiredBatchesStatus();
    }

    /**
     * Réduit la quantité d'un lot (lors d'une vente)
     * Applique la méthode FIFO (First In, First Out)
     */
    public void reduceQuantityFIFO(UUID productId, int quantityToReduce) {
        try {
            log.info("Réduction FIFO de {} unités pour le produit {}", quantityToReduce, productId);

            // Récupérer les lots actifs triés par date d'expiration (FIFO)
            List<Batch> activeBatches = batchRepository.findActiveByProduct(productId);

            if (activeBatches.isEmpty()) {
                throw new RuntimeException("Aucun lot actif disponible pour ce produit");
            }

            int remainingQuantity = quantityToReduce;

            for (Batch batch : activeBatches) {
                if (remainingQuantity <= 0) {
                    break;
                }

                int batchQuantity = batch.getRemainingQuantity();
                if (batchQuantity >= remainingQuantity) {
                    // Ce lot suffit pour couvrir la quantité restante
                    batch.reduceQuantity(remainingQuantity);
                    batchRepository.save(batch);
                    log.info("Lot {} réduit de {} unités", batch.getBatchNumber(), remainingQuantity);
                    remainingQuantity = 0;
                } else {
                    // Ce lot ne suffit pas, on le vide complètement
                    batch.reduceQuantity(batchQuantity);
                    batchRepository.save(batch);
                    log.info("Lot {} vidé complètement ({} unités)", batch.getBatchNumber(), batchQuantity);
                    remainingQuantity -= batchQuantity;
                }
            }

            if (remainingQuantity > 0) {
                throw new RuntimeException(
                    String.format("Quantité insuffisante. Manque encore %d unités", remainingQuantity)
                );
            }

            log.info("Réduction FIFO terminée avec succès");
        } catch (Exception e) {
            log.error("Erreur lors de la réduction FIFO", e);
            throw new RuntimeException("Erreur lors de la réduction de quantité: " + e.getMessage(), e);
        }
    }

    /**
     * Augmente la quantité d'un lot spécifique (retour ou correction)
     */
    public void increaseQuantity(UUID batchId, int quantity) {
        try {
            Optional<Batch> optionalBatch = batchRepository.findById(batchId);
            if (optionalBatch.isEmpty()) {
                throw new RuntimeException("Lot introuvable avec l'ID: " + batchId);
            }

            Batch batch = optionalBatch.get();
            batch.increaseQuantity(quantity);
            batchRepository.save(batch);

            log.info("Quantité du lot {} augmentée de {} unités", batch.getBatchNumber(), quantity);
        } catch (Exception e) {
            log.error("Erreur lors de l'augmentation de quantité", e);
            throw new RuntimeException("Erreur lors de l'augmentation de quantité: " + e.getMessage(), e);
        }
    }

    /**
     * Supprime un lot
     */
    public void deleteBatch(UUID id) {
        try {
            Optional<Batch> batch = batchRepository.findById(id);
            if (batch.isEmpty()) {
                throw new RuntimeException("Lot introuvable avec l'ID: " + id);
            }

            batchRepository.delete(id);
            log.info("Lot supprimé avec succès: {}", id);
        } catch (Exception e) {
            log.error("Erreur lors de la suppression du lot", e);
            throw new RuntimeException("Erreur lors de la suppression du lot: " + e.getMessage(), e);
        }
    }

    /**
     * Génère un numéro de lot unique
     */
    public String generateBatchNumber(Product product) {
        try {
            String productCode = product.getCodeBarre().substring(0, Math.min(6, product.getCodeBarre().length()));

            // Compter les lots existants pour ce produit aujourd'hui
            List<Batch> todayBatches = batchRepository.findByProduct(product.getId()).stream()
                .filter(b -> b.getReceivedDate() != null && b.getReceivedDate().equals(LocalDate.now()))
                .toList();

            int sequence = todayBatches.size() + 1;

            return Batch.generateBatchNumber(productCode, sequence);
        } catch (Exception e) {
            log.error("Erreur lors de la génération du numéro de lot", e);
            throw new RuntimeException("Erreur lors de la génération du numéro de lot: " + e.getMessage(), e);
        }
    }

    /**
     * Calcule la quantité totale disponible pour un produit (tous lots confondus)
     */
    public int getTotalQuantityForProduct(UUID productId) {
        try {
            List<Batch> batches = batchRepository.findActiveByProduct(productId);
            return batches.stream()
                .mapToInt(Batch::getRemainingQuantity)
                .sum();
        } catch (Exception e) {
            log.error("Erreur lors du calcul de la quantité totale", e);
            return 0;
        }
    }

    /**
     * ⚙️ SYNCHRONISATION AUTOMATIQUE DU STOCK
     * Recalcule le stock total d'un produit en fonction de tous ses lots actifs
     * Cette méthode est appelée automatiquement après chaque modification de lot
     */
    public void synchronizeStockForProduct(UUID productId) {
        try {
            log.info("🔄 Synchronisation du stock pour le produit: {}", productId);

            // Calculer la quantité totale depuis tous les lots actifs
            int totalQuantity = getTotalQuantityForProduct(productId);

            // Récupérer ou créer le stock pour ce produit
            Optional<Stock> optionalStock = stockRepository.findByProductId(productId);

            Stock stock;
            if (optionalStock.isPresent()) {
                // Stock existant - mise à jour
                stock = optionalStock.get();
                int oldQuantity = stock.getCurrentQuantity();
                stock.setCurrentQuantity(totalQuantity);
                stockRepository.save(stock);
                log.info("✅ Stock mis à jour: {} → {} unités", oldQuantity, totalQuantity);
            } else {
                // Aucun stock existant - création automatique
                log.warn("⚠️ Aucun stock trouvé pour ce produit, création automatique...");
                // Note: La création automatique nécessiterait d'avoir le Product
                // Pour l'instant, on log juste l'avertissement
                log.info("Stock total calculé: {} unités (stock non créé car Product non chargé)", totalQuantity);
            }

        } catch (Exception e) {
            log.error("❌ Erreur lors de la synchronisation du stock", e);
            // Ne pas propager l'erreur pour ne pas bloquer la création du lot
        }
    }
}