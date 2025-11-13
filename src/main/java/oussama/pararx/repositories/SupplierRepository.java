package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Supplier;
import oussama.pararx.utils.DatabaseManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
public class SupplierRepository {

    private final EntityManager entityManager;

    public SupplierRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Trouve un fournisseur par son nom
     */
    public Optional<Supplier> findByName(String name) {
        try {
            TypedQuery<Supplier> query = entityManager.createQuery(
                "SELECT s FROM Supplier s WHERE s.name = :name",
                Supplier.class
            );
            query.setParameter("name", name);
            Supplier supplier = query.getSingleResult();
            return Optional.of(supplier);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Trouve un fournisseur par son ID
     */
    public Optional<Supplier> findById(UUID id) {
        Supplier supplier = entityManager.find(Supplier.class, id);
        return Optional.ofNullable(supplier);
    }

    /**
     * Sauvegarde ou met à jour un fournisseur
     */
    public Supplier save(Supplier supplier) {
        log.info("=== DÉBUT SupplierRepository.save() ===");
        log.info("Supplier reçu - ID: {}, Nom: {}, Statut: {}",
            supplier.getId(), supplier.getName(), supplier.getIsActive());

        try {
            log.info("Début de la transaction...");
            entityManager.getTransaction().begin();

            Supplier savedSupplier;
            if (supplier.getId() == null) {
                log.info("Nouveau fournisseur - utilisation de persist()");
                entityManager.persist(supplier);
                savedSupplier = supplier;
            } else {
                log.info("Fournisseur existant - utilisation de merge()");
                log.info("Statut AVANT merge: {}", supplier.getIsActive());
                savedSupplier = entityManager.merge(supplier);
                log.info("Statut APRÈS merge: {}", savedSupplier.getIsActive());
            }

            log.info("Commit de la transaction...");
            entityManager.getTransaction().commit();
            log.info("Transaction commitée avec succès");

            log.info("Objet retourné - ID: {}, Nom: {}, Statut: {}",
                savedSupplier.getId(), savedSupplier.getName(), savedSupplier.getIsActive());

            // Test immédiat de lecture depuis la DB
            log.info("=== TEST DE LECTURE IMMÉDIATE ===");
            entityManager.clear(); // Force un refresh depuis la DB
            Optional<Supplier> testRead = findById(savedSupplier.getId());
            if (testRead.isPresent()) {
                log.info("Lecture immédiate depuis DB - Statut: {}", testRead.get().getIsActive());
                if (!testRead.get().getIsActive().equals(savedSupplier.getIsActive())) {
                    log.error("❌ ALERTE: Incohérence détectée ! Objet retourné: {}, DB: {}",
                        savedSupplier.getIsActive(), testRead.get().getIsActive());
                } else {
                    log.info("✅ Cohérence confirmée entre objet retourné et DB");
                }
            }

            log.info("=== FIN SupplierRepository.save() ===");
            return savedSupplier;
        } catch (Exception e) {
            log.error("ERREUR dans SupplierRepository.save()", e);
            if (entityManager.getTransaction().isActive()) {
                log.info("Rollback de la transaction...");
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde du fournisseur", e);
        }
    }

    /**
     * Récupère tous les fournisseurs
     */
    public List<Supplier> findAll() {
        TypedQuery<Supplier> query = entityManager.createQuery(
            "SELECT s FROM Supplier s ORDER BY s.name",
            Supplier.class
        );
        return query.getResultList();
    }

    /**
     * Récupère uniquement les fournisseurs actifs
     */
    public List<Supplier> findAllActive() {
        TypedQuery<Supplier> query = entityManager.createQuery(
            "SELECT s FROM Supplier s WHERE s.isActive = true ORDER BY s.name",
            Supplier.class
        );
        return query.getResultList();
    }

    /**
     * Recherche des fournisseurs par nom, téléphone ou adresse
     */
    public List<Supplier> search(String searchTerm) {
        TypedQuery<Supplier> query = entityManager.createQuery(
            "SELECT s FROM Supplier s WHERE LOWER(s.name) LIKE LOWER(:searchTerm) " +
            "OR LOWER(s.phone) LIKE LOWER(:searchTerm) " +
            "OR LOWER(s.address) LIKE LOWER(:searchTerm) " +
            "ORDER BY s.name",
            Supplier.class
        );
        query.setParameter("searchTerm", "%" + searchTerm + "%");
        return query.getResultList();
    }

    /**
     * Supprime un fournisseur
     */
    public void delete(UUID id) {
        try {
            entityManager.getTransaction().begin();
            Supplier supplier = entityManager.find(Supplier.class, id);
            if (supplier != null) {
                entityManager.remove(supplier);
            }
            entityManager.getTransaction().commit();
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la suppression du fournisseur", e);
        }
    }

    /**
     * Vérifie si un fournisseur existe par son nom
     */
    public boolean existsByName(String name) {
        TypedQuery<Long> query = entityManager.createQuery(
            "SELECT COUNT(s) FROM Supplier s WHERE s.name = :name",
            Long.class
        );
        query.setParameter("name", name);
        return query.getSingleResult() > 0;
    }

    /**
     * Vérifie si un fournisseur existe par son nom (sauf un ID spécifique)
     */
    public boolean existsByNameExcludingId(String name, UUID excludeId) {
        TypedQuery<Long> query = entityManager.createQuery(
            "SELECT COUNT(s) FROM Supplier s WHERE s.name = :name AND s.id != :excludeId",
            Long.class
        );
        query.setParameter("name", name);
        query.setParameter("excludeId", excludeId);
        return query.getSingleResult() > 0;
    }

    /**
     * Compte le nombre total de fournisseurs
     */
    public long count() {
        TypedQuery<Long> query = entityManager.createQuery(
            "SELECT COUNT(s) FROM Supplier s",
            Long.class
        );
        return query.getSingleResult();
    }

    /**
     * Compte le nombre de fournisseurs actifs
     */
    public long countActive() {
        TypedQuery<Long> query = entityManager.createQuery(
            "SELECT COUNT(s) FROM Supplier s WHERE s.isActive = true",
            Long.class
        );
        return query.getSingleResult();
    }

    /**
     * Vérifie si un fournisseur a des produits associés
     */
    public boolean hasProducts(UUID supplierId) {
        TypedQuery<Long> query = entityManager.createQuery(
            "SELECT COUNT(p) FROM Product p WHERE p.supplier.id = :supplierId",
            Long.class
        );
        query.setParameter("supplierId", supplierId);
        return query.getSingleResult() > 0;
    }
}