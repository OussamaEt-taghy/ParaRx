package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Inventory;
import oussama.pararx.entities.InventoryLine;
import oussama.pararx.utils.DatabaseManager;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository pour la gestion des lignes d'inventaire
 */
@Slf4j
public class InventoryLineRepository {

    private final EntityManager entityManager;

    public InventoryLineRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Sauvegarde une ligne d'inventaire
     */
    public InventoryLine save(InventoryLine inventoryLine) {
        try {
            entityManager.getTransaction().begin();
            if (inventoryLine.getId() == null) {
                entityManager.persist(inventoryLine);
            } else {
                inventoryLine = entityManager.merge(inventoryLine);
            }
            entityManager.getTransaction().commit();
            return inventoryLine;
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde de la ligne d'inventaire", e);
        }
    }

    /**
     * Trouve une ligne d'inventaire par ID
     */
    public Optional<InventoryLine> findById(UUID id) {
        try {
            InventoryLine line = entityManager.find(InventoryLine.class, id);
            return Optional.ofNullable(line);
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche de la ligne d'inventaire", e);
        }
    }

    /**
     * Trouve toutes les lignes d'un inventaire
     */
    public List<InventoryLine> findByInventory(Inventory inventory) {
        try {
            // Vider le cache pour forcer le rechargement depuis la base de données
            entityManager.clear();

            TypedQuery<InventoryLine> query = entityManager.createQuery(
                "SELECT il FROM InventoryLine il WHERE il.inventory = :inventory ORDER BY il.product.name",
                InventoryLine.class);
            query.setParameter("inventory", inventory);
            return query.getResultList();
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la récupération des lignes d'inventaire", e);
        }
    }

    /**
     * Supprime une ligne d'inventaire
     */
    public void delete(UUID id) {
        try {
            entityManager.getTransaction().begin();
            InventoryLine line = entityManager.find(InventoryLine.class, id);
            if (line != null) {
                entityManager.remove(line);
            }
            entityManager.getTransaction().commit();
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la suppression de la ligne d'inventaire", e);
        }
    }
}
