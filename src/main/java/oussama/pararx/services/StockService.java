package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Stock;
import oussama.pararx.entities.User;
import oussama.pararx.repositories.ProductRepository;
import oussama.pararx.repositories.StockRepository;
import oussama.pararx.repositories.UserRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
public class StockService {

    private final StockRepository stockRepository;
    private final ProductRepository productRepository;
    private final MovementService movementService;
    private final UserRepository userRepository;

    public StockService() {
        this.stockRepository = new StockRepository();
        this.productRepository = new ProductRepository();
        this.movementService = new MovementService();
        this.userRepository = new UserRepository();
    }

    /**
     * Crée un nouveau stock pour un produit
     */
    public Stock createStock(UUID productId, Integer initialQuantity, String createdBy) {
        log.info("Création d'un nouveau stock pour le produit ID: {}", productId);

        // Validations
        if (productId == null) {
            throw new IllegalArgumentException("L'ID du produit est obligatoire");
        }

        if (initialQuantity == null || initialQuantity < 0) {
            throw new IllegalArgumentException("La quantité initiale doit être positive ou nulle");
        }

        // Vérifier que le produit existe
        Product product = productRepository.findById(productId)
            .orElseThrow(() -> new IllegalArgumentException("Produit non trouvé avec l'ID: " + productId));

        // Vérifier qu'un stock n'existe pas déjà pour ce produit
        Optional<Stock> existingStock = stockRepository.findByProductId(productId);
        if (existingStock.isPresent()) {
            throw new IllegalArgumentException("Un stock existe déjà pour ce produit: " + product.getName());
        }

        // Construction de l'entité Stock
        Stock stock = Stock.builder()
                .product(product)
                .currentQuantity(initialQuantity)
                .createdBy(createdBy)
                .build();

        // Sauvegarde en base de données
        Stock savedStock = stockRepository.save(stock);
        log.info("Nouveau stock créé avec succès pour le produit: {} (Quantité: {})",
            product.getName(), savedStock.getCurrentQuantity());

        return savedStock;
    }

    /**
     * Met à jour la quantité d'un stock et enregistre un mouvement d'ajustement
     */
    public Stock updateStockQuantity(UUID stockId, Integer newQuantity, String updatedBy) {
        log.info("Mise à jour de la quantité du stock ID: {} vers {}", stockId, newQuantity);

        if (stockId == null) {
            throw new IllegalArgumentException("L'ID du stock est obligatoire");
        }

        if (newQuantity == null || newQuantity < 0) {
            throw new IllegalArgumentException("La nouvelle quantité doit être positive ou nulle");
        }

        // Vérifier que le stock existe
        Stock stock = stockRepository.findById(stockId)
            .orElseThrow(() -> new IllegalArgumentException("Stock non trouvé avec l'ID: " + stockId));

        Integer oldQuantity = stock.getCurrentQuantity();
        Integer adjustment = newQuantity - oldQuantity;

        // Mettre à jour le stock en base de données
        Stock updatedStock = stockRepository.updateQuantity(stockId, newQuantity, updatedBy);

        log.info("Quantité du stock mise à jour pour le produit: {} ({} -> {})",
            stock.getProduct().getName(), oldQuantity, newQuantity);

        // Enregistrer un mouvement d'ajustement si la quantité a changé
        if (adjustment != 0) {
            try {
                // Récupérer l'utilisateur qui fait l'ajustement
                User user = userRepository.findByUsername(updatedBy)
                    .or(() -> userRepository.findAll().stream().findFirst())
                    .orElse(null);

                if (user != null) {
                    movementService.recordAdjustment(
                        stock.getProduct(),
                        adjustment, // Peut être positif ou négatif
                        user,
                        updatedBy
                    );
                    log.info("Mouvement d'ajustement enregistré pour {} (ajustement: {})",
                        stock.getProduct().getName(), adjustment);
                } else {
                    log.warn("Impossible de trouver l'utilisateur pour enregistrer le mouvement: {}", updatedBy);
                }
            } catch (Exception e) {
                log.error("Erreur lors de l'enregistrement du mouvement d'ajustement pour {}",
                    stock.getProduct().getName(), e);
                // Ne pas bloquer la mise à jour du stock si l'enregistrement du mouvement échoue
            }
        }

        return updatedStock;
    }

    /**
     * Met à jour la quantité d'un stock par ID de produit
     */
    public Stock updateStockQuantityByProduct(UUID productId, Integer newQuantity, String updatedBy) {
        log.info("Mise à jour de la quantité du stock du produit ID: {} vers {}", productId, newQuantity);

        if (productId == null) {
            throw new IllegalArgumentException("L'ID du produit est obligatoire");
        }

        // Trouver le stock du produit
        Stock stock = stockRepository.findByProductId(productId)
            .orElseThrow(() -> new IllegalArgumentException("Aucun stock trouvé pour le produit ID: " + productId));

        return updateStockQuantity(stock.getId(), newQuantity, updatedBy);
    }

    /**
     * Ajuste la quantité d'un stock (ajout ou soustraction)
     */
    public Stock adjustStockQuantity(UUID stockId, Integer adjustment, String updatedBy) {
        log.info("Ajustement de la quantité du stock ID: {} de {}", stockId, adjustment);

        if (stockId == null) {
            throw new IllegalArgumentException("L'ID du stock est obligatoire");
        }

        if (adjustment == null || adjustment == 0) {
            throw new IllegalArgumentException("L'ajustement doit être différent de zéro");
        }

        // Récupérer le stock actuel
        Stock stock = stockRepository.findById(stockId)
            .orElseThrow(() -> new IllegalArgumentException("Stock non trouvé avec l'ID: " + stockId));

        Integer currentQuantity = stock.getCurrentQuantity();
        Integer newQuantity = currentQuantity + adjustment;

        if (newQuantity < 0) {
            throw new IllegalArgumentException("La quantité résultante ne peut pas être négative (actuelle: " +
                currentQuantity + ", ajustement: " + adjustment + ")");
        }

        return updateStockQuantity(stockId, newQuantity, updatedBy);
    }

    /**
     * Récupère tous les stocks
     */
    public List<Stock> getAllStocks() {
        log.debug("Récupération de tous les stocks");
        return stockRepository.findAll();
    }

    /**
     * Récupère les stocks avec quantité faible
     */
    public List<Stock> getLowStocks() {
        log.debug("Récupération des stocks faibles");
        return stockRepository.findLowStocks();
    }

    /**
     * Récupère les stocks vides
     */
    public List<Stock> getEmptyStocks() {
        log.debug("Récupération des stocks vides");
        return stockRepository.findEmptyStocks();
    }

    /**
     * Recherche des stocks par nom de produit
     */
    public List<Stock> searchStocks(String searchTerm) {
        log.debug("Recherche stocks avec: {}", searchTerm);
        if (searchTerm == null || searchTerm.trim().isEmpty()) {
            return getAllStocks();
        }
        return stockRepository.searchByProductName(searchTerm.trim());
    }

    /**
     * Récupère les stocks par segment
     */
    public List<Stock> getStocksBySegment(UUID segmentId) {
        log.debug("Récupération des stocks par segment: {}", segmentId);
        return stockRepository.findBySegment(segmentId);
    }

    /**
     * Récupère les stocks par fournisseur
     */
    public List<Stock> getStocksBySupplier(UUID supplierId) {
        log.debug("Récupération des stocks par fournisseur: {}", supplierId);
        return stockRepository.findBySupplier(supplierId);
    }

    /**
     * Recherche un stock par son ID
     */
    public Optional<Stock> getStockById(UUID id) {
        log.debug("Recherche stock par ID: {}", id);
        return stockRepository.findById(id);
    }

    /**
     * Recherche un stock par ID de produit
     */
    public Optional<Stock> getStockByProductId(UUID productId) {
        log.debug("Recherche stock par product ID: {}", productId);
        return stockRepository.findByProductId(productId);
    }

    /**
     * Supprime un stock
     */
    public boolean deleteStock(UUID id) {
        log.info("Suppression du stock ID: {}", id);

        try {
            Optional<Stock> stockOptional = stockRepository.findById(id);
            if (stockOptional.isEmpty()) {
                log.warn("Stock non trouvé pour suppression: {}", id);
                return false;
            }

            Stock stock = stockOptional.get();

            stockRepository.delete(id);
            log.info("Stock supprimé pour le produit: {} (ID: {})",
                stock.getProduct().getName(), id);
            return true;
        } catch (Exception e) {
            log.error("Erreur lors de la suppression du stock: {}", id, e);
            throw e;
        }
    }

    /**
     * Compte le nombre total de stocks
     */
    public long countStocks() {
        return stockRepository.count();
    }

    /**
     * Compte le nombre de stocks faibles
     */
    public long countLowStocks() {
        return stockRepository.countLowStocks();
    }

    /**
     * Calcule la valeur totale du stock
     */
    public double getTotalStockValue() {
        return stockRepository.getTotalStockValue();
    }

    /**
     * Vérifie si un stock est faible pour un produit donné
     */
    public boolean isStockLow(UUID productId) {
        Optional<Stock> stockOpt = stockRepository.findByProductId(productId);
        if (stockOpt.isEmpty()) {
            return true; // Pas de stock = stock faible
        }

        Stock stock = stockOpt.get();
        Product product = stock.getProduct();

        return stock.getCurrentQuantity() <= product.getMinStockLevel();
    }

    /**
     * Récupère la quantité actuelle en stock pour un produit
     */
    public Integer getCurrentQuantity(UUID productId) {
        Optional<Stock> stockOpt = stockRepository.findByProductId(productId);
        return stockOpt.map(Stock::getCurrentQuantity).orElse(0);
    }

    /**
     * Initialise les stocks pour les produits qui n'en ont pas
     */
    public int initializeMissingStocks(String createdBy) {
        log.info("Initialisation des stocks manquants");

        List<Product> allProducts = productRepository.findAll();
        int initialized = 0;

        for (Product product : allProducts) {
            Optional<Stock> existingStock = stockRepository.findByProductId(product.getId());
            if (existingStock.isEmpty()) {
                try {
                    createStock(product.getId(), 0, createdBy);
                    initialized++;
                    log.debug("Stock initialisé pour le produit: {}", product.getName());
                } catch (Exception e) {
                    log.warn("Erreur lors de l'initialisation du stock pour {}: {}",
                        product.getName(), e.getMessage());
                }
            }
        }

        log.info("Stocks initialisés: {} sur {} produits", initialized, allProducts.size());
        return initialized;
    }
}