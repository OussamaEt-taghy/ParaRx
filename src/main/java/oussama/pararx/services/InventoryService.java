package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Inventory;
import oussama.pararx.entities.InventoryLine;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Stock;
import oussama.pararx.enums.InventoryStatus;
import oussama.pararx.repositories.InventoryLineRepository;
import oussama.pararx.repositories.InventoryRepository;
import oussama.pararx.repositories.ProductRepository;
import oussama.pararx.repositories.StockRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Service pour la gestion des inventaires
 */
@Slf4j
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final InventoryLineRepository inventoryLineRepository;
    private final StockRepository stockRepository;
    private final ProductRepository productRepository;

    public InventoryService() {
        this.inventoryRepository = new InventoryRepository();
        this.inventoryLineRepository = new InventoryLineRepository();
        this.stockRepository = new StockRepository();
        this.productRepository = new ProductRepository();
    }

    /**
     * Crée un nouvel inventaire
     */
    public Inventory createInventory(String createdBy) {
        log.info("Création d'un nouvel inventaire");

        String inventoryNumber = inventoryRepository.generateInventoryNumber();

        Inventory inventory = Inventory.builder()
                .inventoryNumber(inventoryNumber)
                .inventoryDate(LocalDateTime.now())
                .status(InventoryStatus.IN_PROGRESS)
                .createdBy(createdBy)
                .build();

        Inventory savedInventory = inventoryRepository.save(inventory);
        log.info("Inventaire créé: {}", inventoryNumber);

        return savedInventory;
    }

    /**
     * Ajoute un produit à l'inventaire
     */
    public InventoryLine addProductToInventory(
            UUID inventoryId,
            UUID productId,
            Integer physicalQuantity,
            String createdBy
    ) {
        log.info("Ajout du produit {} à l'inventaire {}", productId, inventoryId);

        // Récupérer l'inventaire
        Inventory inventory = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new IllegalArgumentException("Inventaire non trouvé"));

        // Vérifier le statut
        if (inventory.getStatus() != InventoryStatus.IN_PROGRESS) {
            throw new IllegalStateException("L'inventaire doit être en cours pour ajouter des produits");
        }

        // Récupérer le produit
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Produit non trouvé"));

        // Récupérer le stock système
        Stock stock = stockRepository.findByProductId(productId)
                .orElseThrow(() -> new IllegalArgumentException("Stock non trouvé pour le produit"));

        Integer systemQuantity = stock.getCurrentQuantity();
        Integer difference = physicalQuantity - systemQuantity;

        // Créer la ligne d'inventaire
        InventoryLine line = InventoryLine.builder()
                .inventory(inventory)
                .product(product)
                .systemQuantity(systemQuantity)
                .physicalQuantity(physicalQuantity)
                .difference(difference)
                .createdBy(createdBy)
                .build();

        InventoryLine savedLine = inventoryLineRepository.save(line);
        log.info("Produit ajouté à l'inventaire: {} (Système: {}, Physique: {}, Écart: {})",
                product.getName(), systemQuantity, physicalQuantity, difference);

        return savedLine;
    }

    /**
     * Met à jour une ligne d'inventaire existante
     */
    public InventoryLine updateInventoryLine(InventoryLine line) {
        log.info("Mise à jour de la ligne d'inventaire pour le produit: {}", line.getProduct().getName());

        // Vérifier que la ligne existe
        if (line.getId() == null) {
            throw new IllegalArgumentException("La ligne d'inventaire doit avoir un ID");
        }

        // Vérifier que l'inventaire est toujours EN COURS
        if (line.getInventory().getStatus() != InventoryStatus.IN_PROGRESS) {
            throw new IllegalStateException("L'inventaire doit être en cours pour modifier les lignes");
        }

        // Recalculer la différence
        Integer systemQuantity = line.getSystemQuantity();
        Integer physicalQuantity = line.getPhysicalQuantity();
        Integer difference = physicalQuantity - systemQuantity;
        line.setDifference(difference);

        // Sauvegarder les modifications
        InventoryLine updatedLine = inventoryLineRepository.save(line);

        log.info("Ligne d'inventaire mise à jour: {} (Système: {}, Physique: {}, Écart: {})",
                line.getProduct().getName(), systemQuantity, physicalQuantity, difference);

        return updatedLine;
    }

    /**
     * Complète un inventaire
     */
    public Inventory completeInventory(UUID inventoryId, String updatedBy) {
        log.info("Finalisation de l'inventaire {}", inventoryId);

        Inventory inventory = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new IllegalArgumentException("Inventaire non trouvé"));

        if (inventory.getStatus() != InventoryStatus.IN_PROGRESS) {
            throw new IllegalStateException("L'inventaire doit être en cours pour être finalisé");
        }

        // Récupérer toutes les lignes
        List<InventoryLine> lines = inventoryLineRepository.findByInventory(inventory);

        if (lines.isEmpty()) {
            throw new IllegalStateException("L'inventaire doit contenir au moins un produit");
        }

        // Calculer les totaux
        int totalItemsCounted = lines.size();
        long totalDiscrepancies = lines.stream()
                .filter(line -> line.getDifference() != 0)
                .count();

        // Mettre à jour l'inventaire
        inventory.setStatus(InventoryStatus.COMPLETED);
        inventory.setUpdatedBy(updatedBy);

        Inventory updatedInventory = inventoryRepository.save(inventory);
        log.info("Inventaire finalisé: {} ({} produits, {} écarts)",
                inventory.getInventoryNumber(), totalItemsCounted, totalDiscrepancies);

        return updatedInventory;
    }

    /**
     * Valide un inventaire et met à jour les stocks
     */
    public Inventory validateInventory(UUID inventoryId, String updatedBy) {
        log.info("Validation de l'inventaire {}", inventoryId);

        Inventory inventory = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new IllegalArgumentException("Inventaire non trouvé"));

        if (inventory.getStatus() != InventoryStatus.COMPLETED) {
            throw new IllegalStateException("L'inventaire doit être finalisé avant d'être validé");
        }

        // Récupérer toutes les lignes
        List<InventoryLine> lines = inventoryLineRepository.findByInventory(inventory);

        // Mettre à jour les stocks selon les quantités physiques comptées
        for (InventoryLine line : lines) {
            if (line.getDifference() != 0) {
                Stock stock = line.getProduct().getStock();
                if (stock != null) {
                    stock.setCurrentQuantity(line.getPhysicalQuantity());
                    stock.setUpdatedBy(updatedBy);
                    stockRepository.save(stock);

                    log.info("Stock ajusté pour {}: {} -> {}",
                            line.getProduct().getName(),
                            line.getSystemQuantity(),
                            line.getPhysicalQuantity());
                }
            }
        }

        // Mettre à jour le statut de l'inventaire
        inventory.setStatus(InventoryStatus.VALIDATED);
        inventory.setUpdatedBy(updatedBy);

        Inventory updatedInventory = inventoryRepository.save(inventory);
        log.info("Inventaire validé: {}", inventory.getInventoryNumber());

        return updatedInventory;
    }

    /**
     * Récupère tous les inventaires
     */
    public List<Inventory> getAllInventories() {
        // Utiliser findAllWithLines() pour charger les lignes d'inventaire et les produits
        return inventoryRepository.findAllWithLines();
    }

    /**
     * Récupère un inventaire par ID
     */
    public Optional<Inventory> getInventoryById(UUID id) {
        return inventoryRepository.findById(id);
    }

    /**
     * Récupère les inventaires par statut
     */
    public List<Inventory> getInventoriesByStatus(InventoryStatus status) {
        return inventoryRepository.findByStatus(status);
    }

    /**
     * Récupère les inventaires par période
     */
    public List<Inventory> getInventoriesByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        return inventoryRepository.findByDateRange(startDate, endDate);
    }

    /**
     * Récupère les lignes d'un inventaire
     */
    public List<InventoryLine> getInventoryLines(UUID inventoryId) {
        Inventory inventory = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new IllegalArgumentException("Inventaire non trouvé"));
        return inventoryLineRepository.findByInventory(inventory);
    }

    /**
     * Supprime un inventaire
     */
    public void deleteInventory(UUID id) {
        log.info("Suppression de l'inventaire {}", id);

        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Inventaire non trouvé"));

        // Vérifier qu'il est supprimable
        if (inventory.getStatus() == InventoryStatus.VALIDATED) {
            throw new IllegalStateException("Impossible de supprimer un inventaire validé");
        }

        inventoryRepository.delete(id);
        log.info("Inventaire supprimé: {}", inventory.getInventoryNumber());
    }

    /**
     * Compte les inventaires par statut
     */
    public long countByStatus(InventoryStatus status) {
        return inventoryRepository.countByStatus(status);
    }

    /**
     * Compte le total d'inventaires
     */
    public long countAll() {
        return inventoryRepository.count();
    }

    /**
     * Supprime une ligne d'inventaire
     */
    public void deleteInventoryLine(UUID lineId) {
        log.info("Suppression de la ligne d'inventaire {}", lineId);

        InventoryLine line = inventoryLineRepository.findById(lineId)
                .orElseThrow(() -> new IllegalArgumentException("Ligne d'inventaire non trouvée"));

        // Vérifier que l'inventaire est toujours EN COURS
        if (line.getInventory().getStatus() != InventoryStatus.IN_PROGRESS) {
            throw new IllegalStateException("Impossible de supprimer une ligne d'un inventaire qui n'est pas en cours");
        }

        inventoryLineRepository.delete(lineId);
        log.info("Ligne d'inventaire supprimée: {}", line.getProduct().getName());
    }
}
