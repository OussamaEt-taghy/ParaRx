package oussama.pararx.repositories;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import oussama.pararx.entities.Sale;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.utils.DatabaseManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository pour la gestion des ventes
 */
@Slf4j
public class SaleRepository {

    private final EntityManager entityManager;

    public SaleRepository() {
        this.entityManager = DatabaseManager.getInstance().getEntityManager();
    }

    /**
     * Sauvegarde une vente
     */
    public Sale save(Sale sale) {
        try {
            entityManager.getTransaction().begin();
            if (sale.getId() == null) {
                entityManager.persist(sale);
            } else {
                sale = entityManager.merge(sale);
            }
            entityManager.getTransaction().commit();
            return sale;
        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            throw new RuntimeException("Erreur lors de la sauvegarde de la vente", e);
        }
    }

    /**
     * Trouve une vente par ID
     */
    public Optional<Sale> findById(UUID id) {
        try {
            Sale sale = entityManager.find(Sale.class, id);
            return Optional.ofNullable(sale);
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche de la vente", e);
        }
    }

    /**
     * Trouve une vente par numéro
     */
    public Optional<Sale> findBySaleNumber(String saleNumber) {
        try {
            TypedQuery<Sale> query = entityManager.createQuery(
                "SELECT s FROM Sale s WHERE s.saleNumber = :saleNumber", Sale.class);
            query.setParameter("saleNumber", saleNumber);
            List<Sale> results = query.getResultList();
            return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche de la vente par numéro", e);
        }
    }

    /**
     * Trouve toutes les ventes
     */
    public List<Sale> findAll() {
        try {
            // Première requête : récupérer les ventes avec leur vendeur
            TypedQuery<Sale> query = entityManager.createQuery(
                "SELECT DISTINCT s FROM Sale s " +
                "LEFT JOIN FETCH s.seller " +
                "ORDER BY s.saleDate DESC", Sale.class);
            List<Sale> sales = query.getResultList();

            // Deuxième requête : charger les items pour toutes les ventes en une seule requête
            if (!sales.isEmpty()) {
                TypedQuery<Sale> itemsQuery = entityManager.createQuery(
                    "SELECT DISTINCT s FROM Sale s " +
                    "LEFT JOIN FETCH s.saleItems si " +
                    "WHERE s IN :sales", Sale.class);
                itemsQuery.setParameter("sales", sales);
                itemsQuery.getResultList();
            }

            return sales;
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la récupération des ventes", e);
        }
    }

    /**
     * Trouve les ventes d'une période
     */
    public List<Sale> findByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        try {
            // Première requête : récupérer les ventes avec leur vendeur
            TypedQuery<Sale> query = entityManager.createQuery(
                "SELECT DISTINCT s FROM Sale s " +
                "LEFT JOIN FETCH s.seller " +
                "WHERE s.saleDate BETWEEN :startDate AND :endDate " +
                "ORDER BY s.saleDate DESC",
                Sale.class);
            query.setParameter("startDate", startDate);
            query.setParameter("endDate", endDate);
            List<Sale> sales = query.getResultList();

            // Deuxième requête : charger les items pour toutes les ventes en une seule requête
            if (!sales.isEmpty()) {
                TypedQuery<Sale> itemsQuery = entityManager.createQuery(
                    "SELECT DISTINCT s FROM Sale s " +
                    "LEFT JOIN FETCH s.saleItems si " +
                    "WHERE s IN :sales", Sale.class);
                itemsQuery.setParameter("sales", sales);
                itemsQuery.getResultList();
            }

            return sales;
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la recherche des ventes par période", e);
        }
    }

    /**
     * Génère le prochain numéro de vente
     */
    public String generateSaleNumber() {
        try {
            LocalDateTime now = LocalDateTime.now();
            String prefix = String.format("VTE%04d%02d%02d",
                now.getYear(), now.getMonthValue(), now.getDayOfMonth());

            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(s) FROM Sale s WHERE s.saleNumber LIKE :prefix", Long.class);
            query.setParameter("prefix", prefix + "%");

            long count = query.getSingleResult();
            return String.format("%s%03d", prefix, count + 1);
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la génération du numéro de vente", e);
        }
    }

    /**
     * Trouve les ventes du jour en cours
     */
    public List<Sale> findTodaySales() {
        try {
            LocalDateTime startOfDay = LocalDateTime.now().toLocalDate().atStartOfDay();
            LocalDateTime endOfDay = startOfDay.plusDays(1).minusSeconds(1);

            // Première requête : récupérer les ventes avec leur vendeur
            TypedQuery<Sale> query = entityManager.createQuery(
                "SELECT DISTINCT s FROM Sale s " +
                "LEFT JOIN FETCH s.seller " +
                "WHERE s.saleDate BETWEEN :startOfDay AND :endOfDay " +
                "ORDER BY s.saleDate DESC",
                Sale.class);
            query.setParameter("startOfDay", startOfDay);
            query.setParameter("endOfDay", endOfDay);
            List<Sale> sales = query.getResultList();

            // Deuxième requête : charger les items pour toutes les ventes en une seule requête
            if (!sales.isEmpty()) {
                TypedQuery<Sale> itemsQuery = entityManager.createQuery(
                    "SELECT DISTINCT s FROM Sale s " +
                    "LEFT JOIN FETCH s.saleItems si " +
                    "WHERE s IN :sales", Sale.class);
                itemsQuery.setParameter("sales", sales);
                itemsQuery.getResultList();
            }

            return sales;
        } catch (Exception e) {
            throw new RuntimeException("Erreur lors de la récupération des ventes du jour", e);
        }
    }

    /**
     * Calcule le revenu total entre deux dates
     */
    public Double getTotalRevenueBetweenDates(LocalDateTime startDate, LocalDateTime endDate) {
        try {
            TypedQuery<java.math.BigDecimal> query = entityManager.createQuery(
                "SELECT COALESCE(SUM(s.totalAmount), 0) FROM Sale s WHERE s.saleDate BETWEEN :startDate AND :endDate",
                java.math.BigDecimal.class);
            query.setParameter("startDate", startDate);
            query.setParameter("endDate", endDate);
            java.math.BigDecimal result = query.getSingleResult();
            return result != null ? result.doubleValue() : 0.0;
        } catch (Exception e) {
            log.error("Erreur lors du calcul du revenu total", e);
            return 0.0;
        }
    }

    /**
     * Compte le nombre de ventes entre deux dates
     */
    public long countSalesBetweenDates(LocalDateTime startDate, LocalDateTime endDate) {
        try {
            TypedQuery<Long> query = entityManager.createQuery(
                "SELECT COUNT(s) FROM Sale s WHERE s.saleDate BETWEEN :startDate AND :endDate",
                Long.class);
            query.setParameter("startDate", startDate);
            query.setParameter("endDate", endDate);
            Long result = query.getSingleResult();
            return result != null ? result : 0L;
        } catch (Exception e) {
            log.error("Erreur lors du comptage des ventes", e);
            return 0L;
        }
    }
}