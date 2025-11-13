package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Product;
import oussama.pararx.entities.Segment;
import oussama.pararx.entities.Supplier;
import oussama.pararx.enums.ProductStatus;
import oussama.pararx.repositories.ProductRepository;
import oussama.pararx.repositories.SegmentRepository;
import oussama.pararx.repositories.SupplierRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
public class ProductService {

    private final ProductRepository productRepository;
    private final SegmentRepository segmentRepository;
    private final SupplierRepository supplierRepository;

    public ProductService() {
        this.productRepository = new ProductRepository();
        this.segmentRepository = new SegmentRepository();
        this.supplierRepository = new SupplierRepository();
    }

    /**
     * Crée un nouveau produit
     */
    public Product createProduct(String codeBarre, String name, String description,
                               BigDecimal purchasePrice, BigDecimal sellingPrice,
                               BigDecimal vatRate, Integer minStockLevel,
                               UUID segmentId, UUID supplierId, String createdBy) {
        log.info("Création d'un nouveau produit: {}", name);

        // Validations métier
        validateProductData(codeBarre, name, purchasePrice, sellingPrice, vatRate, minStockLevel);

        // Vérifier si le produit existe déjà
        if (productRepository.existsByCodeBarre(codeBarre)) {
            throw new IllegalArgumentException("Un produit avec ce code-barres existe déjà: " + codeBarre);
        }

        // Vérifier que le segment existe
        Segment segment = segmentRepository.findById(segmentId)
            .orElseThrow(() -> new IllegalArgumentException("Segment non trouvé avec l'ID: " + segmentId));

        // Vérifier que le fournisseur existe
        Supplier supplier = supplierRepository.findById(supplierId)
            .orElseThrow(() -> new IllegalArgumentException("Fournisseur non trouvé avec l'ID: " + supplierId));

        // Construction de l'entité Product
        Product product = Product.builder()
                .codeBarre(codeBarre.trim())
                .name(name.trim())
                .description(description != null ? description.trim() : null)
                .purchasePrice(purchasePrice)
                .sellingPrice(sellingPrice)
                .vatRate(vatRate)
                .minStockLevel(minStockLevel)
                .status(ProductStatus.ACTIVE)
                .segment(segment)
                .supplier(supplier)
                .createdBy(createdBy)
                .build();

        // Sauvegarde en base de données
        Product savedProduct = productRepository.save(product);
        log.info("Nouveau produit créé avec succès: {} (ID: {})", savedProduct.getName(), savedProduct.getId());

        return savedProduct;
    }

    /**
     * Met à jour un produit existant
     */
    public Product updateProduct(UUID id, String codeBarre, String name, String description,
                               BigDecimal purchasePrice, BigDecimal sellingPrice,
                               BigDecimal vatRate, Integer minStockLevel,
                               UUID segmentId, UUID supplierId, String updatedBy) {
        log.info("Mise à jour du produit ID: {}", id);

        Optional<Product> productOptional = productRepository.findById(id);
        if (productOptional.isEmpty()) {
            throw new IllegalArgumentException("Produit non trouvé avec l'ID: " + id);
        }

        Product product = productOptional.get();

        // Validations métier
        validateProductData(codeBarre, name, purchasePrice, sellingPrice, vatRate, minStockLevel);

        // Vérifier si le nouveau code-barres n'existe pas déjà (sauf si c'est le même produit)
        if (codeBarre != null && !codeBarre.equals(product.getCodeBarre()) &&
            productRepository.existsByCodeBarreExcludingId(codeBarre, id)) {
            throw new IllegalArgumentException("Un produit avec ce code-barres existe déjà: " + codeBarre);
        }

        // Vérifier que le segment existe si modifié
        if (segmentId != null && !segmentId.equals(product.getSegment().getId())) {
            Segment segment = segmentRepository.findById(segmentId)
                .orElseThrow(() -> new IllegalArgumentException("Segment non trouvé avec l'ID: " + segmentId));
            product.setSegment(segment);
        }

        // Vérifier que le fournisseur existe si modifié
        if (supplierId != null && !supplierId.equals(product.getSupplier().getId())) {
            Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new IllegalArgumentException("Fournisseur non trouvé avec l'ID: " + supplierId));
            product.setSupplier(supplier);
        }

        // Mise à jour des champs
        if (codeBarre != null && !codeBarre.trim().isEmpty()) {
            product.setCodeBarre(codeBarre.trim());
        }
        if (name != null && !name.trim().isEmpty()) {
            product.setName(name.trim());
        }
        if (description != null) {
            product.setDescription(description.trim().isEmpty() ? null : description.trim());
        }
        if (purchasePrice != null) {
            product.setPurchasePrice(purchasePrice);
        }
        if (sellingPrice != null) {
            product.setSellingPrice(sellingPrice);
        }
        if (vatRate != null) {
            product.setVatRate(vatRate);
        }
        if (minStockLevel != null) {
            product.setMinStockLevel(minStockLevel);
        }
        if (updatedBy != null) {
            product.setUpdatedBy(updatedBy);
        }

        Product updatedProduct = productRepository.save(product);
        log.info("Produit mis à jour: {} (ID: {})", updatedProduct.getName(), updatedProduct.getId());

        return updatedProduct;
    }

    /**
     * Active ou désactive un produit
     */
    public Product toggleProductStatus(UUID id, String updatedBy) {
        log.info("=== DÉBUT toggleProductStatus ===");
        System.out.println("=== DÉBUT toggleProductStatus ===");
        log.info("Changement du statut du produit ID: {}", id);
        System.out.println("Changement du statut du produit ID: " + id);

        Optional<Product> productOptional = productRepository.findById(id);
        if (productOptional.isEmpty()) {
            log.error("ERREUR: Produit non trouvé avec l'ID: {}", id);
            throw new IllegalArgumentException("Produit non trouvé avec l'ID: " + id);
        }

        Product product = productOptional.get();
        ProductStatus oldStatus = product.getStatus();
        ProductStatus newStatus = oldStatus == ProductStatus.ACTIVE ? ProductStatus.INACTIVE : ProductStatus.ACTIVE;

        log.info("Produit trouvé: {} (ID: {})", product.getName(), product.getId());
        System.out.println("Produit trouvé: " + product.getName() + " (ID: " + product.getId() + ")");
        log.info("Statut AVANT modification: {}", oldStatus);
        System.out.println("Statut AVANT modification: " + oldStatus);
        log.info("Statut APRÈS modification (calculé): {}", newStatus);
        System.out.println("Statut APRÈS modification (calculé): " + newStatus);

        product.setStatus(newStatus);
        product.setUpdatedBy(updatedBy);

        log.info("Appel de productRepository.save()...");
        System.out.println("Appel de productRepository.save()...");
        Product updatedProduct = productRepository.save(product);

        log.info("Retour de productRepository.save():");
        System.out.println("Retour de productRepository.save():");
        log.info("  - ID: {}", updatedProduct.getId());
        System.out.println("  - ID: " + updatedProduct.getId());
        log.info("  - Nom: {}", updatedProduct.getName());
        System.out.println("  - Nom: " + updatedProduct.getName());
        log.info("  - Statut dans l'objet retourné: {}", updatedProduct.getStatus());
        System.out.println("  - Statut dans l'objet retourné: " + updatedProduct.getStatus());

        log.info("Statut du produit modifié: {} -> {} (ID: {})",
                updatedProduct.getName(),
                updatedProduct.getStatus(),
                updatedProduct.getId());
        log.info("=== FIN toggleProductStatus ===");

        return updatedProduct;
    }

    /**
     * Supprime un produit
     */
    public boolean deleteProduct(UUID id) {
        log.info("Suppression du produit ID: {}", id);

        try {
            Optional<Product> productOptional = productRepository.findById(id);
            if (productOptional.isEmpty()) {
                log.warn("Produit non trouvé pour suppression: {}", id);
                return false;
            }

            Product product = productOptional.get();

            // Vérifier si le produit peut être supprimé
            if (!productRepository.canDelete(id)) {
                throw new IllegalStateException("Impossible de supprimer ce produit car il a des ventes ou mouvements associés. " +
                        "Veuillez d'abord désactiver le produit.");
            }

            productRepository.delete(id);
            log.info("Produit supprimé: {} (ID: {})", product.getName(), id);
            return true;
        } catch (Exception e) {
            log.error("Erreur lors de la suppression du produit: {}", id, e);
            throw e;
        }
    }

    /**
     * Récupère tous les produits
     */
    public List<Product> getAllProducts() {
        log.debug("Récupération de tous les produits");
        return productRepository.findAll();
    }

    /**
     * Récupère uniquement les produits actifs
     */
    public List<Product> getActiveProducts() {
        log.debug("Récupération des produits actifs");
        return productRepository.findAllActive();
    }

    /**
     * Recherche des produits par terme de recherche
     */
    public List<Product> searchProducts(String searchTerm) {
        log.debug("Recherche produits avec: {}", searchTerm);
        if (searchTerm == null || searchTerm.trim().isEmpty()) {
            return getAllProducts();
        }
        return productRepository.search(searchTerm.trim());
    }

    /**
     * Recherche un produit par son ID
     */
    public Optional<Product> getProductById(UUID id) {
        log.debug("Recherche produit par ID: {}", id);
        return productRepository.findById(id);
    }

    /**
     * Recherche un produit par son code-barres
     */
    public Optional<Product> getProductByCodeBarre(String codeBarre) {
        log.debug("Recherche produit par code-barres: {}", codeBarre);
        if (codeBarre == null || codeBarre.trim().isEmpty()) {
            return Optional.empty();
        }
        return productRepository.findByCodeBarre(codeBarre.trim());
    }

    /**
     * Récupère les produits par segment
     */
    public List<Product> getProductsBySegment(UUID segmentId) {
        log.debug("Récupération des produits par segment: {}", segmentId);
        return productRepository.findBySegment(segmentId);
    }

    /**
     * Récupère les produits par fournisseur
     */
    public List<Product> getProductsBySupplier(UUID supplierId) {
        log.debug("Récupération des produits par fournisseur: {}", supplierId);
        return productRepository.findBySupplier(supplierId);
    }

    /**
     * Récupère les produits avec stock faible
     */
    public List<Product> getLowStockProducts() {
        log.debug("Récupération des produits avec stock faible");
        return productRepository.findLowStockProducts();
    }

    /**
     * Récupère les produits dans une fourchette de prix
     */
    public List<Product> getProductsByPriceRange(BigDecimal minPrice, BigDecimal maxPrice) {
        log.debug("Récupération des produits par fourchette de prix: {} - {}", minPrice, maxPrice);
        return productRepository.findByPriceRange(minPrice, maxPrice);
    }

    /**
     * Vérifie si un produit existe par son code-barres
     */
    public boolean productExistsByCodeBarre(String codeBarre) {
        if (codeBarre == null || codeBarre.trim().isEmpty()) {
            return false;
        }
        return productRepository.existsByCodeBarre(codeBarre.trim());
    }

    /**
     * Vérifie si un produit existe par son code-barres (alias pour productExistsByCodeBarre)
     */
    public boolean existsByCodeBarre(String codeBarre) {
        return productExistsByCodeBarre(codeBarre);
    }

    /**
     * Compte le nombre total de produits
     */
    public long countProducts() {
        return productRepository.count();
    }

    /**
     * Compte le nombre de produits actifs
     */
    public long countActiveProducts() {
        return productRepository.countActive();
    }

    /**
     * Vérifie si un produit peut être supprimé
     */
    public boolean canDeleteProduct(UUID id) {
        return productRepository.canDelete(id);
    }

    /**
     * Validation des données du produit
     */
    private void validateProductData(String codeBarre, String name, BigDecimal purchasePrice,
                                   BigDecimal sellingPrice, BigDecimal vatRate, Integer minStockLevel) {
        if (codeBarre == null || codeBarre.trim().isEmpty()) {
            throw new IllegalArgumentException("Le code-barres du produit est obligatoire");
        }

        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Le nom du produit est obligatoire");
        }

        if (purchasePrice == null || purchasePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Le prix d'achat doit être positif");
        }

        if (sellingPrice == null || sellingPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Le prix de vente doit être positif");
        }

        if (sellingPrice.compareTo(purchasePrice) < 0) {
            throw new IllegalArgumentException("Le prix de vente ne peut pas être inférieur au prix d'achat");
        }

        if (vatRate == null || vatRate.compareTo(BigDecimal.ZERO) < 0 || vatRate.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("Le taux de TVA doit être entre 0% et 100%");
        }

        if (minStockLevel == null || minStockLevel < 0) {
            throw new IllegalArgumentException("Le niveau de stock minimum doit être positif ou nul");
        }
    }
}