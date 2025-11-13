package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Stock;
import oussama.pararx.utils.DatabaseManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
public class StockRepository {

    private final EntityManager entityManager;

    public StockRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Sauvegarde ou met à jour un stock
     */
    public Stock save(Stock stock) {
        log.info("=== DÉBUT StockRepository.save() ===");
        log.info("Stock reçu - ID: {}, Produit: {}, Quantité: {}",
            stock.getId(),
            stock.getProduct() != null ? stock.getProduct().getName() : "null",
            stock.getCurrentQuantity());

        try {
            log.info("Début de la transaction...");
            entityManager.getTransaction().begin();

            Stock savedStock;
            if (stock.getId() == null) {
                log.info("Nouveau stock - utilisation de persist()");
                entityManager.persist(stock);
                savedStock = stock;
            } else {
                log.info("Stock existant - utilisation de merge()");
                savedStock = entityManager.merge(stock);
            }

            log.info("Commit de la transaction...");
            entityManager.getTransaction().commit();
            log.info("Transaction commitée avec succès");

            log.info("Objet retourné - ID: {}, Quantité: {}",
                savedStock.getId(), savedStock.getCurrentQuantity());

            log.info("=== FIN StockRepository.save() ===");
            return savedStock;
        } catch (Exception e) {
            log.error("ERREUR dans StockRepository.save()", e);
            if (entityManager.getTransaction().isActive()) {
                log.info("Rollback de la transaction...");
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde du stock", e);
        }
    }

    /**
     * Recherche un stock par son ID
     */
    public Optional<Stock> findById(UUID id) {
        try {
            Stock stock = entityManager.find(Stock.class, id);
            return Optional.ofNullable(stock);
        } catch (Exception e) {
            log.error("Erreur lors de la recherche du stock par ID: {}", id, e);
            return Optional.empty();
        }
    }

    /**
     * Recherche un stock par ID de produit
     */
    public Optional<Stock> findByProductId(UUID productId) {
        try {
            TypedQuery<Stock> query = entityManager.createQuery(
                "SELECT s FROM Stock s LEFT JOIN FETCH s.product WHERE s.product.id = :productId", Stock.class);
            query.setParameter("productId", productId);
            return Optional.of(query.getSingleResult());
        } catch (NoResultException e) {
            return Optional.empty();
        } catch (Exception e) {
            log.error("Erreur lors de la recherche du stock par product ID: {}", productId, e);
            throw new RuntimeException("Erreur lors de la recherche par product ID", e);
        }
    }

    /**
     * Récupère tous les stocks
     */
    public List<Stock> findAll() {
        try {
            TypedQuery<Stock> query = entityManager.createQuery(
                "SELECT s FROM Stock s LEFT JOIN FETCH s.product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "ORDER BY p.name", Stock.class);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération de tous les stocks", e);
            throw new RuntimeException("Erreur lors de la récupération des stocks", e);
        }
    }

    /**
     * Récupère les stocks avec quantité faible (inférieure au stock minimum)
     */
    public List<Stock> findLowStocks() {
        try {
            TypedQuery<Stock> query = entityManager.createQuery(
                "SELECT s FROM Stock s LEFT JOIN FETCH s.product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE s.currentQuantity <= p.minStockLevel AND p.status = oussama.pararx.enums.ProductStatus.ACTIVE " +
                "ORDER BY s.currentQuantity ASC, p.name", Stock.class);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des stocks faibles", e);
            throw new RuntimeException("Erreur lors de la récupération des stocks faibles", e);
        }
    }

    /**
     * Récupère les stocks vides (quantité = 0)
     */
    public List<Stock> findEmptyStocks() {
        try {
            TypedQuery<Stock> query = entityManager.createQuery(
                "SELECT s FROM Stock s LEFT JOIN FETCH s.product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE s.currentQuantity = 0 AND p.status = oussama.pararx.enums.ProductStatus.ACTIVE " +
                "ORDER BY p.name", Stock.class);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des stocks vides", e);
            throw new RuntimeException("Erreur lors de la récupération des stocks vides", e);
        }
    }

    /**
     * Recherche des stocks par nom de produit
     */
    public List<Stock> searchByProductName(String searchTerm) {
        try {
            TypedQuery<Stock> query = entityManager.createQuery(
                "SELECT s FROM Stock s LEFT JOIN FETCH s.product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE LOWER(p.name) LIKE LOWER(:searchTerm) " +
                "OR LOWER(p.codeBarre) LIKE LOWER(:searchTerm) " +
                "ORDER BY p.name", Stock.class);
            query.setParameter("searchTerm", "%" + searchTerm + "%");
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la recherche de stocks avec le terme: {}", searchTerm, e);
            throw new RuntimeException("Erreur lors de la recherche de stocks", e);
        }
    }

    /**
     * Récupère les stocks par segment
     */
    public List<Stock> findBySegment(UUID segmentId) {
        try {
            TypedQuery<Stock> query = entityManager.createQuery(
                "SELECT s FROM Stock s LEFT JOIN FETCH s.product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE p.segment.id = :segmentId ORDER BY p.name", Stock.class);
            query.setParameter("segmentId", segmentId);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des stocks par segment: {}", segmentId, e);
            throw new RuntimeException("Erreur lors de la récupération des stocks par segment", e);
        }
    }

    /**
     * Récupère les stocks par fournisseur
     */
    public List<Stock> findBySupplier(UUID supplierId) {
        try {
            TypedQuery<Stock> query = entityManager.createQuery(
                "SELECT s FROM Stock s LEFT JOIN FETCH s.product p LEFT JOIN FETCH p.segment LEFT JOIN FETCH p.supplier " +
                "WHERE p.supplier.id = :supplierId ORDER BY p.name", Stock.class);
            query.setParameter("supplierId", supplierId);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des stocks par fournisseur: {}", supplierId, e);
            throw new RuntimeException("Erreur lors de la récupération des stocks par fournisseur", e);
        }
    }

    /**
     * Met à jour la quantité d'un stock
     */
    public Stock updateQuantity(UUID stockId, Integer newQuantity, String updatedBy) {
        try {
            entityManager.getTransaction().begin();

            Stock stock = entityManager.find(Stock.class, stockId);
            if (stock == null) {
                throw new RuntimeException("Stock non trouvé avec l'ID: " + stockId);
            }

            stock.setCurrentQuantity(newQuantity);
            stock.setUpdatedBy(updatedBy);

            Stock savedStock = entityManager.merge(stock);
            entityManager.getTransaction().commit();

            log.info("Quantité de stock mise à jour - ID: {}, Nouvelle quantité: {}", stockId, newQuantity);
            return savedStock;
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            log.error("Erreur lors de la mise à jour de la quantité du stock: {}", stockId, e);
            throw new RuntimeException("Erreur lors de la mise à jour de la quantité", e);
        }
    }

    /**
     * Supprime un stock par son ID
     */
    public void delete(UUID id) {
        try {
            entityManager.getTransaction().begin();
            Stock stock = entityManager.find(Stock.class, id);
            if (stock != null) {
                entityManager.remove(stock);
            }
            entityManager.getTransaction().commit();
            log.info("Stock supprimé avec ID: {}", id);
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            log.error("Erreur lors de la suppression du stock: {}", id, e);
            throw new RuntimeException("Erreur lors de la suppression du stock", e);
        }
    }

    /**
     * Compte le nombre total de stocks
     */
    public long count() {
        try {
            TypedQuery<Long> query = entityManager.createQuery("SELECT COUNT(s) FROM Stock s", Long.class);
            return query.getSingleResult();
        } catch (Exception e) {
            log.error("Erreur lors du comptage des stocks", e);
            return 0;
        }
    }

    /**
     * Compte le nombre de stocks faibles
     */
    public long countLowStocks() {
        try {
            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(s) FROM Stock s WHERE s.currentQuantity <= s.product.minStockLevel", Long.class);
            return query.getSingleResult();
        } catch (Exception e) {
            log.error("Erreur lors du comptage des stocks faibles", e);
            return 0;
        }
    }

    /**
     * Calcule la valeur totale du stock (quantité × prix d'achat)
     */
    public Double getTotalStockValue() {
        try {
            TypedQuery<Double> query = entityManager.createQuery(
                "SELECT SUM(s.currentQuantity * p.purchasePrice) FROM Stock s JOIN s.product p", Double.class);
            Double result = query.getSingleResult();
            return result != null ? result : 0.0;
        } catch (Exception e) {
            log.error("Erreur lors du calcul de la valeur totale du stock", e);
            return 0.0;
        }
    }
}