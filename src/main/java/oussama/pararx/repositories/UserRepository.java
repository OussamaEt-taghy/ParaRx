package oussama.pararx.repositories;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;
import oussama.pararx.entities.User;
import oussama.pararx.utils.DatabaseManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class UserRepository {

    // EntityManager : interface JPA pour interagir avec la base de données
    private final EntityManager entityManager;

    /**
     * Utilise le pattern Singleton de DatabaseManager pour obtenir l'EntityManager
     */
    public UserRepository() {
        // Récupère l'instance unique de DatabaseManager et son EntityManager
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }
    public Optional<User> findByUsername(String username) {
        try {
            // Création d'une requête JPQL (Java Persistence Query Language)
            TypedQuery<User> query = entityManager.createQuery(
                "SELECT u FROM User u WHERE u.username = :username AND u.isActive = true",
                User.class  // Type de retour attendu
            );
            // Définition de la valeur du paramètre :username
            query.setParameter("username", username);
            // Exécution de la requête - getSingleResult() attend exactement 1 résultat
            User user = query.getSingleResult();
            return Optional.of(user);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    public Optional<User> findById(UUID id) {
        User user = entityManager.find(User.class, id);
        return Optional.ofNullable(user);
    }

    public User save(User user) {
        try {
            entityManager.getTransaction().begin();

            if (user.getId() == null) {
                entityManager.persist(user);
            } else {
                user = entityManager.merge(user);
            }

            entityManager.getTransaction().commit();
            return user;
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde de l'utilisateur", e);
        }
    }

    public List<User> findAll() {
        TypedQuery<User> query = entityManager.createQuery(
            "SELECT u FROM User u WHERE u.isActive = true ORDER BY u.username",
            User.class
        );
        return query.getResultList();
    }

    public void delete(UUID id) {
        try {
            entityManager.getTransaction().begin();
            User user = entityManager.find(User.class, id);
            if (user != null) {
                // Soft delete - marquer comme inactif
                user.setIsActive(false);
                entityManager.merge(user);
            }

            entityManager.getTransaction().commit();
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la suppression de l'utilisateur", e);
        }
    }

    public boolean existsByUsername(String username) {
        TypedQuery<Long> query = entityManager.createQuery(
            "SELECT COUNT(u) FROM User u WHERE u.username = :username",
            Long.class
        );
        query.setParameter("username", username);
        return query.getSingleResult() > 0;
    }
}