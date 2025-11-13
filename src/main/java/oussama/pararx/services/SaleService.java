package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.*;
import oussama.pararx.enums.PaymentMethod;
import oussama.pararx.repositories.ProductRepository;
import oussama.pararx.repositories.SaleRepository;
import oussama.pararx.repositories.StockRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service pour la gestion des ventes
 */
@Slf4j
public class SaleService {

    private final SaleRepository saleRepository;
    private final StockRepository stockRepository;
    private final ProductRepository productRepository;
    private final MovementService movementService;

    public SaleService() {
        this.saleRepository = new SaleRepository();
        this.stockRepository = new StockRepository();
        this.productRepository = new ProductRepository();
        this.movementService = new MovementService();
    }

    /**
     * Traite une nouvelle vente
     */
    public Sale processSale(
            User seller,
            Map<Product, Integer> cartItems,
            PaymentMethod paymentMethod,
            BigDecimal amountReceived,
            String createdBy
    ) {
        log.info("=== DÉBUT TRAITEMENT VENTE ===");
        log.info("Vendeur: {}, Nombre d'articles: {}", seller.getUsername(), cartItems.size());

        try {
            // 1. Valider le stock disponible
            validateStock(cartItems);

            // 2. Calculer les montants ligne par ligne avec les taux de TVA individuels
            BigDecimal subtotal = BigDecimal.ZERO;
            BigDecimal taxAmount = BigDecimal.ZERO;

            for (Map.Entry<Product, Integer> entry : cartItems.entrySet()) {
                Product product = entry.getKey();
                Integer quantity = entry.getValue();

                // Prix HT ligne
                BigDecimal ligneHT = product.getSellingPrice().multiply(BigDecimal.valueOf(quantity));

                // TVA ligne = Prix HT × (taux TVA / 100)
                BigDecimal ligneTVA = ligneHT.multiply(product.getVatRate())
                    .divide(BigDecimal.valueOf(100), 2, BigDecimal.ROUND_HALF_UP);

                subtotal = subtotal.add(ligneHT);
                taxAmount = taxAmount.add(ligneTVA);
            }

            BigDecimal total = subtotal.add(taxAmount);

            System.out.println("[SALE_SERVICE] Montants calculés - HT: " + subtotal + ", TVA: " + taxAmount + ", TTC: " + total);

            // 3. Valider le paiement
            BigDecimal changeAmount = BigDecimal.ZERO;
            if (paymentMethod == PaymentMethod.CASH) {
                System.out.println("[SALE_SERVICE] Validation paiement - Reçu: " + amountReceived + ", Total: " + total);
                if (amountReceived.compareTo(total) < 0) {
                    throw new IllegalArgumentException("Montant reçu insuffisant: " + amountReceived + " < " + total);
                }
                changeAmount = amountReceived.subtract(total);
            }

            // 4. Générer le numéro de vente
            String saleNumber = saleRepository.generateSaleNumber();

            // 5. Créer la vente
            Sale sale = Sale.builder()
                    .saleNumber(saleNumber)
                    .saleDate(LocalDateTime.now())
                    .subtotalAmount(subtotal)
                    .taxAmount(taxAmount)
                    .totalAmount(total)
                    .discountAmount(BigDecimal.ZERO)
                    .paymentMethod(paymentMethod)
                    .amountReceived(amountReceived)
                    .changeAmount(changeAmount)
                    .seller(seller)
                    .createdBy(createdBy)
                    .build();

            // 6. Créer les lignes de vente
            List<SaleItem> saleItems = new ArrayList<>();
            for (Map.Entry<Product, Integer> entry : cartItems.entrySet()) {
                Product product = entry.getKey();
                Integer quantity = entry.getValue();

                SaleItem saleItem = SaleItem.builder()
                        .sale(sale)
                        .product(product)
                        .quantity(quantity)
                        .unitPrice(product.getSellingPrice())
                        .totalPrice(product.getSellingPrice().multiply(BigDecimal.valueOf(quantity)))
                        .createdBy(createdBy)
                        .build();

                saleItems.add(saleItem);
            }
            sale.setSaleItems(saleItems);

            // 7. Sauvegarder la vente
            Sale savedSale = saleRepository.save(sale);
            log.info("Vente sauvegardée: {}", savedSale.getSaleNumber());

            // 8. Mettre à jour le stock et créer les mouvements
            updateStockAndRecordMovements(cartItems, seller, createdBy);
            log.info("Stock mis à jour et mouvements enregistrés pour {} produits", cartItems.size());

            log.info("=== FIN TRAITEMENT VENTE ===");
            return savedSale;

        } catch (Exception e) {
            log.error("ERREUR lors du traitement de la vente", e);
            throw new RuntimeException("Erreur lors du traitement de la vente: " + e.getMessage(), e);
        }
    }

    /**
     * Valide que tous les produits ont le stock suffisant
     */
    private void validateStock(Map<Product, Integer> cartItems) {
        for (Map.Entry<Product, Integer> entry : cartItems.entrySet()) {
            Product product = entry.getKey();
            Integer requestedQuantity = entry.getValue();

            Stock stock = product.getStock();
            if (stock == null || stock.getCurrentQuantity() < requestedQuantity) {
                throw new IllegalStateException(
                    String.format("Stock insuffisant pour %s. Disponible: %d, Demandé: %d",
                        product.getName(),
                        stock != null ? stock.getCurrentQuantity() : 0,
                        requestedQuantity)
                );
            }
        }
    }

    /**
     * Calcule le sous-total
     */
    private BigDecimal calculateSubtotal(Map<Product, Integer> cartItems) {
        return cartItems.entrySet().stream()
                .map(entry -> entry.getKey().getSellingPrice()
                        .multiply(BigDecimal.valueOf(entry.getValue())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Calcule la TVA (20%)
     */
    private BigDecimal calculateTax(BigDecimal subtotal) {
        return subtotal.multiply(new BigDecimal("0.20"));
    }

    /**
     * Met à jour le stock après une vente et enregistre les mouvements
     */
    private void updateStockAndRecordMovements(Map<Product, Integer> cartItems, User seller, String createdBy) {
        for (Map.Entry<Product, Integer> entry : cartItems.entrySet()) {
            Product product = entry.getKey();
            Integer quantity = entry.getValue();

            // Enregistrer le mouvement de sortie (vente)
            // recordExit va automatiquement mettre à jour le stock
            try {
                movementService.recordExit(product, quantity, seller, createdBy);
                log.info("Mouvement de sortie enregistré et stock mis à jour pour {} (quantité: {})",
                    product.getName(), quantity);
            } catch (Exception e) {
                log.error("Erreur lors de l'enregistrement du mouvement pour {}", product.getName(), e);
                // Si l'enregistrement du mouvement échoue, on met à jour le stock manuellement
                Stock stock = product.getStock();
                int oldQuantity = stock.getCurrentQuantity();
                int newQuantity = oldQuantity - quantity;
                stock.setCurrentQuantity(newQuantity);
                stockRepository.save(stock);
                log.info("Stock mis à jour manuellement pour {}: {} -> {}", product.getName(), oldQuantity, newQuantity);
            }
        }
    }

    /**
     * Récupère toutes les ventes
     */
    public List<Sale> getAllSales() {
        return saleRepository.findAll();
    }

    /**
     * Récupère les ventes par période
     */
    public List<Sale> getSalesByDateRange(LocalDateTime startDate, LocalDateTime endDate) {
        return saleRepository.findByDateRange(startDate, endDate);
    }

    /**
     * Récupère une vente par numéro
     */
    public Sale getSaleBySaleNumber(String saleNumber) {
        return saleRepository.findBySaleNumber(saleNumber)
                .orElseThrow(() -> new IllegalArgumentException("Vente non trouvée: " + saleNumber));
    }

    /**
     * Récupère les ventes du jour
     */
    public List<Sale> getTodaySales() {
        return saleRepository.findTodaySales();
    }

    /**
     * Calcule le total des ventes du jour
     */
    public BigDecimal getTodayTotalSales() {
        List<Sale> todaySales = getTodaySales();
        return todaySales.stream()
                .map(Sale::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Compte le nombre de transactions du jour
     */
    public int getTodayTransactionCount() {
        return getTodaySales().size();
    }
}
