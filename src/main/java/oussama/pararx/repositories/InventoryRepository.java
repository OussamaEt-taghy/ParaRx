package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Inventory;
import oussama.pararx.enums.InventoryStatus;
import oussama.pararx.utils.DatabaseManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository pour la gestion des inventaires
 */
@Slf4j
public class InventoryRepository {

    private final EntityManager entityManager;

    public InventoryRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Sauvegarde un inventaire
     */
    public Inventory save(Inventory inventory) {
        try {
            entityManager.getTransaction().begin();
            if (inventory.getId() == null) {
                entityManager.persist(inventory);
            } else {
                inventory = entityManager.merge(inventory);
            }
            entityManager.getTransaction().commit();
            return inventory;
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde de l'inventaire", e);
        }
    }

    /**
     * Trouve un inventaire par ID
     */
    public Optional<Inventory> findById(UUID id) {
        try {
            Inventory inventory = entityManager.find(Inventory.class, id);
            return Optional.ofNullable(inventory);
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche de l'inventaire", e);
        }
    }

    /**
     * Trouve tous les inventaires
     */
    public List<Inventory> findAll() {
        try {
            TypedQuery<Inventory> query = entityManager.createQuery(
                "SELECT i FROM Inventory i ORDER BY i.inventoryDate DESC", Inventory.class);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la récupération des inventaires", e);
        }
    }

    /**
     * Trouve tous les inventaires avec leurs lignes et produits (JOIN FETCH)
     */
    public List<Inventory> findAllWithLines() {
        try {
            // Vider le cache pour forcer le rechargement depuis la base de données
            entityManager.clear();

            TypedQuery<Inventory> query = entityManager.createQuery(
                "SELECT DISTINCT i FROM Inventory i " +
                "LEFT JOIN FETCH i.inventoryLines il " +
                "LEFT JOIN FETCH il.product " +
                "ORDER BY i.inventoryDate DESC",
                Inventory.class);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la récupération des inventaires avec lignes", e);
        }
    }

    /**
     * Trouve les inventaires par statut
     */
    public List<Inventory> findByStatus(InventoryStatus status) {
        try {
            TypedQuery<Inventory> query = entityManager.createQuery(
                "SELECT i FROM Inventory i WHERE i.status = :status ORDER BY i.inventoryDate DESC",
                Inventory.class);
            query.setParameter("status", status);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche des inventaires par statut", e);
        }
    }

    /**
     * Trouve les inventaires par période
     */
    public List<Inventory> findByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        try {
            TypedQuery<Inventory> query = entityManager.createQuery(
                "SELECT i FROM Inventory i WHERE i.inventoryDate BETWEEN :startDate AND :endDate ORDER BY i.inventoryDate DESC",
                Inventory.class);
            query.setParameter("startDate", startDate);
            query.setParameter("endDate", endDate);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche des inventaires par période", e);
        }
    }

    /**
     * Trouve un inventaire par numéro
     */
    public Optional<Inventory> findByInventoryNumber(String inventoryNumber) {
        try {
            TypedQuery<Inventory> query = entityManager.createQuery(
                "SELECT i FROM Inventory i WHERE i.inventoryNumber = :inventoryNumber",
                Inventory.class);
            query.setParameter("inventoryNumber", inventoryNumber);
            List<Inventory> results = query.getResultList();
            return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche de l'inventaire par numéro", e);
        }
    }

    /**
     * Compte le nombre d'inventaires
     */
    public long count() {
        try {
            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(i) FROM Inventory i", Long.class);
            return query.getSingleResult();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors du comptage des inventaires", e);
        }
    }

    /**
     * Compte le nombre d'inventaires par statut
     */
    public long countByStatus(InventoryStatus status) {
        try {
            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(i) FROM Inventory i WHERE i.status = :status", Long.class);
            query.setParameter("status", status);
            return query.getSingleResult();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors du comptage des inventaires par statut", e);
        }
    }

    /**
     * Supprime un inventaire
     */
    public void delete(UUID id) {
        try {
            entityManager.getTransaction().begin();
            Inventory inventory = entityManager.find(Inventory.class, id);
            if (inventory != null) {
                entityManager.remove(inventory);
            }
            entityManager.getTransaction().commit();
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la suppression de l'inventaire", e);
        }
    }

    /**
     * Génère un numéro d'inventaire unique
     */
    public String generateInventoryNumber() {
        try {
            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(i) FROM Inventory i", Long.class);
            long count = query.getSingleResult();
            return String.format("INV-%06d", count + 1);
        } catch (Exception e) {
            log.error("Erreur lors de la génération du numéro d'inventaire", e);
            return "INV-" + System.currentTimeMillis();
        }
    }
}
