package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Product;
import oussama.pararx.enums.ProductStatus;
import oussama.pararx.utils.DatabaseManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
public class ProductRepository {

    private final EntityManager entityManager;

    public ProductRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Sauvegarde ou met à jour un produit
     */
    public Product save(Product product) {
        log.info("=== DÉBUT ProductRepository.save() ===");
        log.info("Product reçu - ID: {}, Nom: {}, Code-barres: {}",
            product.getId(), product.getName(), product.getCodeBarre());

        try {
            log.info("Début de la transaction...");
            entityManager.getTransaction().begin();

            Product savedProduct;
            if (product.getId() == null) {
                log.info("Nouveau produit - utilisation de persist()");
                entityManager.persist(product);
                savedProduct = product;
            } else {
                log.info("Produit existant - utilisation de merge()");
                savedProduct = entityManager.merge(product);
            }

            log.info("Commit de la transaction...");
            entityManager.getTransaction().commit();
            log.info("Transaction commitée avec succès");

            log.info("Objet retourné - ID: {}, Nom: {}, Statut: {}",
                savedProduct.getId(), savedProduct.getName(), savedProduct.getStatus());

            log.info("=== FIN ProductRepository.save() ===");
            return savedProduct;
        } catch (Exception e) {
            log.error("ERREUR dans ProductRepository.save()", e);
            if (entityManager.getTransaction().isActive()) {
                log.info("Rollback de la transaction...");
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde du produit", e);
        }
    }

    /**
     * Recherche un produit par son ID
     */
    public Optional<Product> findById(UUID id) {
        try {
            Product product = entityManager.find(Product.class, id);
            return Optional.ofNullable(product);
        } catch (Exception e) {
            log.error("Erreur lors de la recherche du produit par ID: {}", id, e);
            return Optional.empty();
        }
    }

    /**
     * Recherche un produit par son code-barres
     */
    public Optional<Product> findByCodeBarre(String codeBarre) {
        try {
            TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p WHERE p.codeBarre = :codeBarre", Product.class);
            query.setParameter("codeBarre", codeBarre);
            return Optional.of(query.getSingleResult());
        } catch (NoResultException e) {
            return Optional.empty();
        } catch (Exception e) {
            log.error("Erreur lors de la recherche du produit par code-barres: {}", codeBarre, e);
            throw new RuntimeException("Erreur lors de la recherche par code-barres", e);
        }
    }

    /**
     * Vérifie si un produit existe avec ce code-barres
     */
    public boolean existsByCodeBarre(String codeBarre) {
        try {
            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(p) FROM Product p WHERE p.codeBarre = :codeBarre", Long.class);
            query.setParameter("codeBarre", codeBarre);
            return query.getSingleResult() > 0;
        } catch (Exception e) {
            log.error("Erreur lors de la vérification d'existence par code-barres: {}", codeBarre, e);
            return false;
        }
    }

    /**
     * Vérifie si un produit existe avec ce code-barres (en excluant un ID spécifique)
     */
    public boolean existsByCodeBarreExcludingId(String codeBarre, UUID excludeId) {
        try {
            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(p) FROM Product p WHERE p.codeBarre = :codeBarre AND p.id != :excludeId", Long.class);
            query.setParameter("codeBarre", codeBarre);
            query.setParameter("excludeId", excludeId);
            return query.getSingleResult() > 0;
        } catch (Exception e) {
            log.error("Erreur lors de la vérification d'existence par code-barres excluant ID: {}", codeBarre, e);
            return false;
        }
    }

    /**
     * Récupère tous les produits
     */
    public List<Product> findAll() {
        try {
            TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier ORDER BY p.name", Product.class);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération de tous les produits", e);
            throw new RuntimeException("Erreur lors de la récupération des produits", e);
        }
    }

    /**
     * Récupère uniquement les produits actifs
     */
    public List<Product> findAllActive() {
        try {
            TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE p.status = :status ORDER BY p.name", Product.class);
            query.setParameter("status", ProductStatus.ACTIVE);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des produits actifs", e);
            throw new RuntimeException("Erreur lors de la récupération des produits actifs", e);
        }
    }

    /**
     * Recherche des produits par nom, description ou code-barres
     */
    public List<Product> search(String searchTerm) {
        try {
            TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE LOWER(p.name) LIKE LOWER(:searchTerm) " +
                "OR LOWER(p.description) LIKE LOWER(:searchTerm) " +
                "OR LOWER(p.codeBarre) LIKE LOWER(:searchTerm) " +
                "ORDER BY p.name", Product.class);
            query.setParameter("searchTerm", "%" + searchTerm + "%");
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la recherche de produits avec le terme: {}", searchTerm, e);
            throw new RuntimeException("Erreur lors de la recherche de produits", e);
        }
    }

    /**
     * Récupère les produits par segment
     */
    public List<Product> findBySegment(UUID segmentId) {
        try {
            TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE p.segment.id = :segmentId ORDER BY p.name", Product.class);
            query.setParameter("segmentId", segmentId);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des produits par segment: {}", segmentId, e);
            throw new RuntimeException("Erreur lors de la récupération des produits par segment", e);
        }
    }

    /**
     * Récupère les produits par fournisseur
     */
    public List<Product> findBySupplier(UUID supplierId) {
        try {
            TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE p.supplier.id = :supplierId ORDER BY p.name", Product.class);
            query.setParameter("supplierId", supplierId);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des produits par fournisseur: {}", supplierId, e);
            throw new RuntimeException("Erreur lors de la récupération des produits par fournisseur", e);
        }
    }

    /**
     * Récupère les produits avec stock faible
     */
    public List<Product> findLowStockProducts() {
        try {
            TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier LEFT JOIN FETCH p.stock s " +
                "WHERE s.currentQuantity <= p.minStockLevel ORDER BY p.name", Product.class);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des produits avec stock faible", e);
            throw new RuntimeException("Erreur lors de la récupération des produits avec stock faible", e);
        }
    }

    /**
     * Récupère les produits dans une fourchette de prix
     */
    public List<Product> findByPriceRange(BigDecimal minPrice, BigDecimal maxPrice) {
        try {
            TypedQuery<Product> query = entityManager.createQuery(
                "SELECT p FROM Product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE p.sellingPrice BETWEEN :minPrice AND :maxPrice ORDER BY p.sellingPrice", Product.class);
            query.setParameter("minPrice", minPrice);
            query.setParameter("maxPrice", maxPrice);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des produits par fourchette de prix", e);
            throw new RuntimeException("Erreur lors de la récupération des produits par fourchette de prix", e);
        }
    }

    /**
     * Supprime un produit par son ID
     */
    public void delete(UUID id) {
        try {
            entityManager.getTransaction().begin();
            Product product = entityManager.find(Product.class, id);
            if (product != null) {
                entityManager.remove(product);
            }
            entityManager.getTransaction().commit();
            log.info("Produit supprimé avec ID: {}", id);
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            log.error("Erreur lors de la suppression du produit: {}", id, e);
            throw new RuntimeException("Erreur lors de la suppression du produit", e);
        }
    }

    /**
     * Compte le nombre total de produits
     */
    public long count() {
        try {
            TypedQuery<Long> query = entityManager.createQuery("SELECT COUNT(p) FROM Product p", Long.class);
            return query.getSingleResult();
        } catch (Exception e) {
            log.error("Erreur lors du comptage des produits", e);
            return 0;
        }
    }

    /**
     * Compte le nombre de produits actifs
     */
    public long countActive() {
        try {
            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(p) FROM Product p WHERE p.status = :status", Long.class);
            query.setParameter("status", ProductStatus.ACTIVE);
            return query.getSingleResult();
        } catch (Exception e) {
            log.error("Erreur lors du comptage des produits actifs", e);
            return 0;
        }
    }

    /**
     * Vérifie si un produit peut être supprimé (pas de ventes ou mouvements associés)
     */
    public boolean canDelete(UUID id) {
        try {
            // Vérifier les ventes
            TypedQuery<Long> salesQuery = entityManager.createQuery(
                "SELECT COUNT(si) FROM SaleItem si WHERE si.product.id = :productId", Long.class);
            salesQuery.setParameter("productId", id);
            long salesCount = salesQuery.getSingleResult();

            // Vérifier les mouvements
            TypedQuery<Long> movementsQuery = entityManager.createQuery(
                "SELECT COUNT(m) FROM Movement m WHERE m.product.id = :productId", Long.class);
            movementsQuery.setParameter("productId", id);
            long movementsCount = movementsQuery.getSingleResult();

            return salesCount == 0 && movementsCount == 0;
        } catch (Exception e) {
            log.error("Erreur lors de la vérification de suppression pour le produit: {}", id, e);
            return false;
        }
    }
}