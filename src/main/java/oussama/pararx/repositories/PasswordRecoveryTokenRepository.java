package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.PasswordRecoveryToken;
import oussama.pararx.utils.DatabaseManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository pour gérer les tokens de récupération de mot de passe
 */
@Slf4j
public class PasswordRecoveryTokenRepository {

    private final EntityManager entityManager;

    /**
     * Utilise le pattern Singleton de DatabaseManager pour obtenir l'EntityManager
     */
    public PasswordRecoveryTokenRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Sauvegarde ou met à jour un token
     */
    public PasswordRecoveryToken save(PasswordRecoveryToken token) {
        try {
            entityManager.getTransaction().begin();

            if (token.getId() == null) {
                entityManager.persist(token);
                log.info("Nouveau token de récupération créé: {}", token.getRecoveryCode());
            } else {
                token = entityManager.merge(token);
                log.info("Token de récupération mis à jour: {}", token.getRecoveryCode());
            }

            entityManager.getTransaction().commit();
            return token;
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde du token de récupération", e);
        }
    }

    /**
     * Recherche un token par son code
     */
    public Optional<PasswordRecoveryToken> findByRecoveryCode(String recoveryCode) {
        try {
            TypedQuery<PasswordRecoveryToken> query = entityManager.createQuery(
                "SELECT t FROM PasswordRecoveryToken t WHERE t.recoveryCode = :code",
                PasswordRecoveryToken.class
            );
            query.setParameter("code", recoveryCode);
            PasswordRecoveryToken token = query.getSingleResult();
            return Optional.of(token);
        } catch (NoResultException e) {
            log.debug("Aucun token trouvé avec le code: {}", recoveryCode);
            return Optional.empty();
        }
    }

    /**
     * Recherche un token par nom d'utilisateur (le plus récent non utilisé)
     */
    public Optional<PasswordRecoveryToken> findLatestByUsername(String username) {
        try {
            TypedQuery<PasswordRecoveryToken> query = entityManager.createQuery(
                "SELECT t FROM PasswordRecoveryToken t WHERE t.username = :username " +
                "AND t.used = false ORDER BY t.createdAt DESC",
                PasswordRecoveryToken.class
            );
            query.setParameter("username", username);
            query.setMaxResults(1);
            PasswordRecoveryToken token = query.getSingleResult();
            return Optional.of(token);
        } catch (NoResultException e) {
            log.debug("Aucun token valide trouvé pour l'utilisateur: {}", username);
            return Optional.empty();
        }
    }

    /**
     * Récupère tous les tokens actifs (non utilisés et non expirés)
     */
    public List<PasswordRecoveryToken> findAllActive() {
        TypedQuery<PasswordRecoveryToken> query = entityManager.createQuery(
            "SELECT t FROM PasswordRecoveryToken t WHERE t.used = false " +
            "AND t.expiresAt > :now ORDER BY t.createdAt DESC",
            PasswordRecoveryToken.class
        );
        query.setParameter("now", LocalDateTime.now());
        return query.getResultList();
    }

    /**
     * Marque un token comme utilisé
     */
    public void markAsUsed(UUID tokenId) {
        try {
            entityManager.getTransaction().begin();

            PasswordRecoveryToken token = entityManager.find(PasswordRecoveryToken.class, tokenId);
            if (token != null) {
                token.setUsed(true);
                token.setUsedAt(LocalDateTime.now());
                entityManager.merge(token);
                log.info("Token marqué comme utilisé: {}", token.getRecoveryCode());
            }

            entityManager.getTransaction().commit();
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors du marquage du token comme utilisé", e);
        }
    }

    /**
     * Supprime les tokens expirés (nettoyage)
     */
    public int deleteExpiredTokens() {
        try {
            entityManager.getTransaction().begin();

            int deleted = entityManager.createQuery(
                "DELETE FROM PasswordRecoveryToken t WHERE t.expiresAt < :now"
            ).setParameter("now", LocalDateTime.now())
             .executeUpdate();

            entityManager.getTransaction().commit();
            log.info("Tokens expirés supprimés: {}", deleted);
            return deleted;
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la suppression des tokens expirés", e);
        }
    }

    /**
     * Vérifie si un code de récupération existe déjà
     */
    public boolean existsByRecoveryCode(String recoveryCode) {
        TypedQuery<Long> query = entityManager.createQuery(
            "SELECT COUNT(t) FROM PasswordRecoveryToken t WHERE t.recoveryCode = :code",
            Long.class
        );
        query.setParameter("code", recoveryCode);
        return query.getSingleResult() > 0;
    }
}
