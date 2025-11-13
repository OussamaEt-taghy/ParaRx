package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Movement;
import oussama.pararx.entities.Product;
import oussama.pararx.enums.MovementType;
import oussama.pararx.utils.DatabaseManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository pour la gestion des mouvements de stock
 */
@Slf4j
public class MovementRepository {

    private final EntityManager entityManager;

    public MovementRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Sauvegarde un mouvement
     */
    public Movement save(Movement movement) {
        try {
            entityManager.getTransaction().begin();
            if (movement.getId() == null) {
                entityManager.persist(movement);
            } else {
                movement = entityManager.merge(movement);
            }
            entityManager.getTransaction().commit();
            return movement;
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde du mouvement", e);
        }
    }

    /**
     * Trouve un mouvement par ID
     */
    public Optional<Movement> findById(UUID id) {
        try {
            Movement movement = entityManager.find(Movement.class, id);
            return Optional.ofNullable(movement);
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche du mouvement", e);
        }
    }

    /**
     * Trouve tous les mouvements
     */
    public List<Movement> findAll() {
        try {
            TypedQuery<Movement> query = entityManager.createQuery(
                "SELECT m FROM Movement m ORDER BY m.createdAt DESC", Movement.class);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la récupération des mouvements", e);
        }
    }

    /**
     * Trouve les mouvements par produit
     */
    public List<Movement> findByProduct(Product product) {
        try {
            TypedQuery<Movement> query = entityManager.createQuery(
                "SELECT m FROM Movement m WHERE m.product = :product ORDER BY m.createdAt DESC",
                Movement.class);
            query.setParameter("product", product);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche des mouvements par produit", e);
        }
    }

    /**
     * Trouve les mouvements par type
     */
    public List<Movement> findByType(MovementType type) {
        try {
            TypedQuery<Movement> query = entityManager.createQuery(
                "SELECT m FROM Movement m WHERE m.type = :type ORDER BY m.createdAt DESC",
                Movement.class);
            query.setParameter("type", type);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche des mouvements par type", e);
        }
    }

    /**
     * Trouve les mouvements par période
     */
    public List<Movement> findByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        try {
            TypedQuery<Movement> query = entityManager.createQuery(
                "SELECT m FROM Movement m WHERE m.createdAt BETWEEN :startDate AND :endDate ORDER BY m.createdAt DESC",
                Movement.class);
            query.setParameter("startDate", startDate);
            query.setParameter("endDate", endDate);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche des mouvements par période", e);
        }
    }

    /**
     * Trouve les mouvements du jour en cours
     */
    public List<Movement> findTodayMovements() {
        try {
            LocalDateTime startOfDay = LocalDateTime.now().toLocalDate().atStartOfDay();
            LocalDateTime endOfDay = startOfDay.plusDays(1).minusSeconds(1);

            TypedQuery<Movement> query = entityManager.createQuery(
                "SELECT m FROM Movement m WHERE m.createdAt BETWEEN :startOfDay AND :endOfDay ORDER BY m.createdAt DESC",
                Movement.class);
            query.setParameter("startOfDay", startOfDay);
            query.setParameter("endOfDay", endOfDay);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la récupération des mouvements du jour", e);
        }
    }

    /**
     * Supprime un mouvement
     */
    public void delete(Movement movement) {
        try {
            entityManager.getTransaction().begin();
            Movement managedMovement = entityManager.merge(movement);
            entityManager.remove(managedMovement);
            entityManager.getTransaction().commit();
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la suppression du mouvement", e);
        }
    }
}
