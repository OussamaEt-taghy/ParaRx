package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Batch;
import oussama.pararx.enums.BatchStatus;
import oussama.pararx.utils.DatabaseManager;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository pour la gestion des lots de produits
 */
@Slf4j
public class BatchRepository {

    private final EntityManager entityManager;

    public BatchRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Sauvegarde ou met à jour un lot
     */
    public Batch save(Batch batch) {
        log.info("=== DÉBUT BatchRepository.save() ===");
        log.info("Batch reçu - ID: {}, Numéro: {}, Quantité restante: {}",
            batch.getId(), batch.getBatchNumber(), batch.getRemainingQuantity());

        try {
            log.info("Début de la transaction...");
            entityManager.getTransaction().begin();

            Batch savedBatch;
            if (batch.getId() == null) {
                log.info("Nouveau lot - utilisation de persist()");
                entityManager.persist(batch);
                savedBatch = batch;
            } else {
                log.info("Lot existant - utilisation de merge()");
                savedBatch = entityManager.merge(batch);
            }

            log.info("Commit de la transaction...");
            entityManager.getTransaction().commit();
            log.info("Transaction commitée avec succès");

            log.info("Objet retourné - ID: {}, Numéro: {}, Quantité restante: {}",
                savedBatch.getId(), savedBatch.getBatchNumber(), savedBatch.getRemainingQuantity());

            log.info("=== FIN BatchRepository.save() ===");
            return savedBatch;
        } catch (Exception e) {
            log.error("ERREUR dans BatchRepository.save()", e);
            if (entityManager.getTransaction().isActive()) {
                log.info("Rollback de la transaction...");
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde du lot", e);
        }
    }

    /**
     * Recherche un lot par son ID
     */
    public Optional<Batch> findById(UUID id) {
        try {
            Batch batch = entityManager.find(Batch.class, id);
            return Optional.ofNullable(batch);
        } catch (Exception e) {
            log.error("Erreur lors de la recherche du lot par ID: {}", id, e);
            return Optional.empty();
        }
    }

    /**
     * Recherche un lot par son numéro
     */
    public Optional<Batch> findByBatchNumber(String batchNumber) {
        try {
            TypedQuery<Batch> query = entityManager.createQuery(
                "SELECT b FROM Batch b WHERE b.batchNumber = :batchNumber", Batch.class);
            query.setParameter("batchNumber", batchNumber);
            List<Batch> results = query.getResultList();
            return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
        } catch (Exception e) {
            log.error("Erreur lors de la recherche du lot par numéro: {}", batchNumber, e);
            throw new RuntimeException("Erreur lors de la recherche par numéro de lot", e);
        }
    }

    /**
     * Récupère tous les lots
     */
    public List<Batch> findAll() {
        try {
            TypedQuery<Batch> query = entityManager.createQuery(
                "SELECT b FROM Batch b " +
                "LEFT JOIN FETCH b.product p " +
                "LEFT JOIN FETCH b.supplier " +
                "ORDER BY b.expirationDate ASC", Batch.class);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération de tous les lots", e);
            throw new RuntimeException("Erreur lors de la récupération des lots", e);
        }
    }

    /**
     * Récupère tous les lots actifs (non expirés, non vides)
     */
    public List<Batch> findAllActive() {
        try {
            TypedQuery<Batch> query = entityManager.createQuery(
                "SELECT b FROM Batch b " +
                "LEFT JOIN FETCH b.product p " +
                "LEFT JOIN FETCH b.supplier " +
                "WHERE b.status = :status AND b.remainingQuantity > 0 " +
                "ORDER BY b.expirationDate ASC", Batch.class);
            query.setParameter("status", BatchStatus.ACTIVE);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des lots actifs", e);
            throw new RuntimeException("Erreur lors de la récupération des lots actifs", e);
        }
    }

    /**
     * Récupère les lots par produit
     */
    public List<Batch> findByProduct(UUID productId) {
        try {
            TypedQuery<Batch> query = entityManager.createQuery(
                "SELECT b FROM Batch b " +
                "LEFT JOIN FETCH b.product p " +
                "WHERE p.id = :productId " +
                "ORDER BY b.expirationDate ASC", Batch.class);
            query.setParameter("productId", productId);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des lots par produit: {}", productId, e);
            throw new RuntimeException("Erreur lors de la récupération des lots par produit", e);
        }
    }

    /**
     * Récupère les lots actifs par produit (pour FIFO)
     */
    public List<Batch> findActiveByProduct(UUID productId) {
        try {
            TypedQuery<Batch> query = entityManager.createQuery(
                "SELECT b FROM Batch b " +
                "LEFT JOIN FETCH b.product p " +
                "WHERE p.id = :productId " +
                "AND b.status = :status " +
                "AND b.remainingQuantity > 0 " +
                "ORDER BY b.expirationDate ASC", Batch.class);
            query.setParameter("productId", productId);
            query.setParameter("status", BatchStatus.ACTIVE);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des lots actifs par produit: {}", productId, e);
            throw new RuntimeException("Erreur lors de la récupération des lots actifs par produit", e);
        }
    }

    /**
     * Récupère les lots qui expirent bientôt (dans X jours)
     */
    public List<Batch> findExpiringSoon(int days) {
        try {
            LocalDate now = LocalDate.now();
            LocalDate futureDate = now.plusDays(days);

            TypedQuery<Batch> query = entityManager.createQuery(
                "SELECT b FROM Batch b " +
                "LEFT JOIN FETCH b.product p " +
                "LEFT JOIN FETCH p.segment " +
                "WHERE b.expirationDate BETWEEN :now AND :futureDate " +
                "AND b.status = :status " +
                "AND b.remainingQuantity > 0 " +
                "ORDER BY b.expirationDate ASC", Batch.class);
            query.setParameter("now", now);
            query.setParameter("futureDate", futureDate);
            query.setParameter("status", BatchStatus.ACTIVE);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des lots expirant bientôt", e);
            throw new RuntimeException("Erreur lors de la récupération des lots expirant bientôt", e);
        }
    }

    /**
     * Récupère les lots expirés
     */
    public List<Batch> findExpired() {
        try {
            LocalDate now = LocalDate.now();

            TypedQuery<Batch> query = entityManager.createQuery(
                "SELECT b FROM Batch b " +
                "LEFT JOIN FETCH b.product p " +
                "WHERE b.expirationDate < :now " +
                "AND b.remainingQuantity > 0 " +
                "ORDER BY b.expirationDate DESC", Batch.class);
            query.setParameter("now", now);
            return query.getResultList();
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des lots expirés", e);
            throw new RuntimeException("Erreur lors de la récupération des lots expirés", e);
        }
    }

    /**
     * Compte le nombre de lots qui expirent bientôt
     */
    public long countExpiringSoon(int days) {
        try {
            LocalDate now = LocalDate.now();
            LocalDate futureDate = now.plusDays(days);

            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(b) FROM Batch b " +
                "WHERE b.expirationDate BETWEEN :now AND :futureDate " +
                "AND b.status = :status " +
                "AND b.remainingQuantity > 0", Long.class);
            query.setParameter("now", now);
            query.setParameter("futureDate", futureDate);
            query.setParameter("status", BatchStatus.ACTIVE);
            return query.getSingleResult();
        } catch (Exception e) {
            log.error("Erreur lors du comptage des lots expirant bientôt", e);
            return 0;
        }
    }

    /**
     * Compte le nombre de lots expirés
     */
    public long countExpired() {
        try {
            LocalDate now = LocalDate.now();

            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(b) FROM Batch b " +
                "WHERE b.expirationDate < :now " +
                "AND b.remainingQuantity > 0", Long.class);
            query.setParameter("now", now);
            return query.getSingleResult();
        } catch (Exception e) {
            log.error("Erreur lors du comptage des lots expirés", e);
            return 0;
        }
    }

    /**
     * Supprime un lot par son ID
     */
    public void delete(UUID id) {
        try {
            entityManager.getTransaction().begin();
            Batch batch = entityManager.find(Batch.class, id);
            if (batch != null) {
                entityManager.remove(batch);
            }
            entityManager.getTransaction().commit();
            log.info("Lot supprimé avec ID: {}", id);
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            log.error("Erreur lors de la suppression du lot: {}", id, e);
            throw new RuntimeException("Erreur lors de la suppression du lot", e);
        }
    }

    /**
     * Met à jour le statut de tous les lots expirés
     */
    public int updateExpiredBatchesStatus() {
        try {
            entityManager.getTransaction().begin();

            LocalDate now = LocalDate.now();

            TypedQuery<Batch> query = entityManager.createQuery(
                "SELECT b FROM Batch b " +
                "WHERE b.expirationDate < :now " +
                "AND b.status = :activeStatus", Batch.class);
            query.setParameter("now", now);
            query.setParameter("activeStatus", BatchStatus.ACTIVE);

            List<Batch> expiredBatches = query.getResultList();

            for (Batch batch : expiredBatches) {
                batch.setStatus(BatchStatus.EXPIRED);
                entityManager.merge(batch);
            }

            entityManager.getTransaction().commit();
            log.info("{} lots marqués comme expirés", expiredBatches.size());
            return expiredBatches.size();
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            log.error("Erreur lors de la mise à jour des lots expirés", e);
            return 0;
        }
    }

    /**
     * Compte le nombre total de lots
     */
    public long count() {
        try {
            TypedQuery<Long> query = entityManager.createQuery("SELECT COUNT(b) FROM Batch b", Long.class);
            return query.getSingleResult();
        } catch (Exception e) {
            log.error("Erreur lors du comptage des lots", e);
            return 0;
        }
    }
}