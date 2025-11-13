package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.dto.ExpiringBatchDTO;
import oussama.pararx.entities.Batch;
import oussama.pararx.repositories.BatchRepository;
import oussama.pararx.repositories.ProductRepository;
import oussama.pararx.repositories.SaleRepository;
import oussama.pararx.repositories.StockRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
public class DashboardService {

    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;
    private final BatchRepository batchRepository;

    public DashboardService() {
        this.saleRepository = new SaleRepository();
        this.productRepository = new ProductRepository();
        this.stockRepository = new StockRepository();
        this.batchRepository = new BatchRepository();
    }

    /**
     * Calcule le revenu total du jour en cours (chiffre d'affaires du jour)
     */
    public double getTotalRevenueToday() {
        try {
            LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
            LocalDateTime endOfDay = LocalDate.now().atTime(LocalTime.MAX);

            log.info("Calcul du revenu du jour - Période: {} à {}", startOfDay, endOfDay);

            Double totalRevenue = saleRepository.getTotalRevenueBetweenDates(startOfDay, endOfDay);

            log.info("Revenu total du jour récupéré: {}", totalRevenue);

            return totalRevenue != null ? totalRevenue : 0.0;
        } catch (Exception e) {
            log.error("Erreur lors du calcul du revenu total du jour", e);
            e.printStackTrace();
            return 0.0;
        }
    }

    /**
     * Calcule le pourcentage de croissance du revenu par rapport au mois précédent
     */
    public double getRevenueGrowthPercentage() {
        try {
            // Revenu du mois en cours
            LocalDateTime startOfCurrentMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
            LocalDateTime endOfCurrentMonth = LocalDate.now().withDayOfMonth(LocalDate.now().lengthOfMonth()).atTime(LocalTime.MAX);
            Double currentMonthRevenue = saleRepository.getTotalRevenueBetweenDates(startOfCurrentMonth, endOfCurrentMonth);

            // Revenu du mois précédent
            LocalDate lastMonth = LocalDate.now().minusMonths(1);
            LocalDateTime startOfLastMonth = lastMonth.withDayOfMonth(1).atStartOfDay();
            LocalDateTime endOfLastMonth = lastMonth.withDayOfMonth(lastMonth.lengthOfMonth()).atTime(LocalTime.MAX);
            Double lastMonthRevenue = saleRepository.getTotalRevenueBetweenDates(startOfLastMonth, endOfLastMonth);

            if (lastMonthRevenue == null || lastMonthRevenue == 0) {
                return currentMonthRevenue != null && currentMonthRevenue > 0 ? 100.0 : 0.0;
            }

            double growth = ((currentMonthRevenue - lastMonthRevenue) / lastMonthRevenue) * 100;
            return Math.round(growth * 10.0) / 10.0; // Arrondi à 1 décimale
        } catch (Exception e) {
            log.error("Erreur lors du calcul du pourcentage de croissance", e);
            return 0.0;
        }
    }

    /**
     * Compte le nombre de ventes aujourd'hui
     */
    public long getSalesToday() {
        try {
            LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
            LocalDateTime endOfDay = LocalDate.now().atTime(LocalTime.MAX);

            return saleRepository.countSalesBetweenDates(startOfDay, endOfDay);
        } catch (Exception e) {
            log.error("Erreur lors du comptage des ventes du jour", e);
            return 0;
        }
    }

    /**
     * Calcule le pourcentage de croissance des ventes par rapport à hier
     */
    public double getSalesGrowthPercentage() {
        try {
            // Ventes aujourd'hui
            LocalDateTime startOfToday = LocalDate.now().atStartOfDay();
            LocalDateTime endOfToday = LocalDate.now().atTime(LocalTime.MAX);
            long todaySales = saleRepository.countSalesBetweenDates(startOfToday, endOfToday);

            // Ventes hier
            LocalDate yesterday = LocalDate.now().minusDays(1);
            LocalDateTime startOfYesterday = yesterday.atStartOfDay();
            LocalDateTime endOfYesterday = yesterday.atTime(LocalTime.MAX);
            long yesterdaySales = saleRepository.countSalesBetweenDates(startOfYesterday, endOfYesterday);

            if (yesterdaySales == 0) {
                return todaySales > 0 ? 100.0 : 0.0;
            }

            double growth = ((double)(todaySales - yesterdaySales) / yesterdaySales) * 100;
            return Math.round(growth * 10.0) / 10.0;
        } catch (Exception e) {
            log.error("Erreur lors du calcul du pourcentage de croissance des ventes", e);
            return 0.0;
        }
    }

    /**
     * Compte le nombre total de produits actifs en stock
     */
    public long getTotalActiveProducts() {
        try {
            return productRepository.countActive();
        } catch (Exception e) {
            log.error("Erreur lors du comptage des produits actifs", e);
            return 0;
        }
    }

    /**
     * Compte le nombre de produits avec stock bas (inférieur au seuil minimum)
     */
    public long getLowStockAlerts() {
        try {
            return stockRepository.countLowStocks();
        } catch (Exception e) {
            log.error("Erreur lors du comptage des alertes de stock bas", e);
            return 0;
        }
    }

    /**
     * Calcule la différence d'alertes de stock bas par rapport à hier
     */
    public long getLowStockAlertsDifference() {
        try {
            // Pour simplifier, on retourne juste le nombre actuel
            // Une vraie implémentation nécessiterait un historique
            return 0;
        } catch (Exception e) {
            log.error("Erreur lors du calcul de la différence d'alertes", e);
            return 0;
        }
    }

    /**
     * Récupère les ventes par jour de la semaine (Lundi à Dimanche)
     * @return Map avec le nom du jour en clé et le chiffre d'affaires en valeur
     */
    public Map<String, Double> getWeeklySalesData() {
        try {
            Map<String, Double> weeklySales = new LinkedHashMap<>();

            // Obtenir le lundi de la semaine actuelle
            LocalDate today = LocalDate.now();
            LocalDate monday = today.with(DayOfWeek.MONDAY);

            log.info("Calcul des ventes de la semaine - Aujourd'hui: {}, Lundi: {}", today, monday);

            // Parcourir les 7 jours de la semaine
            for (int i = 0; i < 7; i++) {
                LocalDate currentDay = monday.plusDays(i);
                LocalDateTime startOfDay = currentDay.atStartOfDay();
                LocalDateTime endOfDay = currentDay.atTime(LocalTime.MAX);

                // Récupérer le chiffre d'affaires du jour
                Double dayRevenue = saleRepository.getTotalRevenueBetweenDates(startOfDay, endOfDay);

                // Obtenir le nom du jour en français (Lun, Mar, Mer, etc.)
                String dayName = currentDay.getDayOfWeek()
                    .getDisplayName(TextStyle.SHORT, Locale.FRENCH);

                log.info("Jour: {} ({}), Revenue: {}", dayName, currentDay, dayRevenue);

                weeklySales.put(dayName, dayRevenue != null ? dayRevenue : 0.0);
            }

            log.info("Données hebdomadaires complètes: {}", weeklySales);
            return weeklySales;
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des ventes hebdomadaires", e);
            e.printStackTrace();
            // Retourner des données vides en cas d'erreur
            Map<String, Double> emptyData = new LinkedHashMap<>();
            emptyData.put("Lun", 0.0);
            emptyData.put("Mar", 0.0);
            emptyData.put("Mer", 0.0);
            emptyData.put("Jeu", 0.0);
            emptyData.put("Ven", 0.0);
            emptyData.put("Sam", 0.0);
            emptyData.put("Dim", 0.0);
            return emptyData;
        }
    }

    /**
     * Récupère les lots qui expirent bientôt (limité aux 5 premiers)
     * @param days nombre de jours (par défaut 90 jours)
     * @return Liste des lots à péremption proche
     */
    public List<ExpiringBatchDTO> getExpiringBatches(int days) {
        try {
            log.info("Récupération des lots expirant dans {} jours", days);

            List<Batch> expiringBatches = batchRepository.findExpiringSoon(days);

            log.info("Nombre de lots trouvés: {}", expiringBatches.size());

            // Convertir en DTO et limiter à 5 résultats
            return expiringBatches.stream()
                .limit(5)
                .map(batch -> ExpiringBatchDTO.builder()
                    .batchId(batch.getId())
                    .batchNumber(batch.getBatchNumber())
                    .productId(batch.getProduct().getId())
                    .productName(batch.getProduct().getName())
                    .productCode(batch.getProduct().getCodeBarre())
                    .quantity(batch.getRemainingQuantity())
                    .expirationDate(batch.getExpirationDate())
                    .daysUntilExpiration(batch.getDaysUntilExpiration())
                    .urgencyLevel(ExpiringBatchDTO.determineUrgencyLevel(batch.getDaysUntilExpiration()))
                    .build())
                .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("Erreur lors de la récupération des lots expirant bientôt", e);
            e.printStackTrace();
            return List.of(); // Retourner une liste vide
        }
    }

    /**
     * Compte le nombre total de lots expirant bientôt
     * @param days nombre de jours
     * @return nombre de lots
     */
    public long countExpiringBatches(int days) {
        try {
            return batchRepository.countExpiringSoon(days);
        } catch (Exception e) {
            log.error("Erreur lors du comptage des lots expirant bientôt", e);
            return 0;
        }
    }
}
