package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;
import oussama.pararx.entities.Segment;
import oussama.pararx.utils.DatabaseManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class SegmentRepository {

    private final EntityManager entityManager;

    public SegmentRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Trouve un segment par son nom
     */
    public Optional<Segment> findByName(String name) {
        try {
            TypedQuery<Segment> query = entityManager.createQuery(
                "SELECT s FROM Segment s WHERE s.name = :name",
                Segment.class
            );
            query.setParameter("name", name);
            Segment segment = query.getSingleResult();
            return Optional.of(segment);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Trouve un segment par son ID
     */
    public Optional<Segment> findById(UUID id) {
        Segment segment = entityManager.find(Segment.class, id);
        return Optional.ofNullable(segment);
    }

    /**
     * Sauvegarde ou met à jour un segment
     */
    public Segment save(Segment segment) {
        try {
            entityManager.getTransaction().begin();

            if (segment.getId() == null) {
                entityManager.persist(segment);
            } else {
                segment = entityManager.merge(segment);
            }

            entityManager.getTransaction().commit();
            return segment;
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde du segment", e);
        }
    }

    /**
     * Récupère tous les segments
     */
    public List<Segment> findAll() {
        TypedQuery<Segment> query = entityManager.createQuery(
            "SELECT s FROM Segment s ORDER BY s.name",
            Segment.class
        );
        return query.getResultList();
    }

    /**
     * Recherche des segments par nom (pour la barre de recherche)
     */
    public List<Segment> searchByName(String searchTerm) {
        TypedQuery<Segment> query = entityManager.createQuery(
            "SELECT s FROM Segment s WHERE LOWER(s.name) LIKE LOWER(:searchTerm) OR LOWER(s.description) LIKE LOWER(:searchTerm) ORDER BY s.name",
            Segment.class
        );
        query.setParameter("searchTerm", "%" + searchTerm + "%");
        return query.getResultList();
    }

    /**
     * Supprime un segment
     */
    public void delete(UUID id) {
        try {
            entityManager.getTransaction().begin();
            Segment segment = entityManager.find(Segment.class, id);
            if (segment != null) {
                entityManager.remove(segment);
            }
            entityManager.getTransaction().commit();
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la suppression du segment", e);
        }
    }

    /**
     * Vérifie si un segment existe par son nom
     */
    public boolean existsByName(String name) {
        TypedQuery<Long> query = entityManager.createQuery(
            "SELECT COUNT(s) FROM Segment s WHERE s.name = :name",
            Long.class
        );
        query.setParameter("name", name);
        return query.getSingleResult() > 0;
    }

    /**
     * Compte le nombre total de segments
     */
    public long count() {
        TypedQuery<Long> query = entityManager.createQuery(
            "SELECT COUNT(s) FROM Segment s",
            Long.class
        );
        return query.getSingleResult();
    }
}
