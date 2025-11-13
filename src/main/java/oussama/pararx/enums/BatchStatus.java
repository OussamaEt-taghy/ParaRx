package oussama.pararx.enums;

/**
 * Statut d'un lot de produits
 */
public enum BatchStatus {
    /**
     * Lot actif et disponible pour la vente
     */
    ACTIVE,

    /**
     * Lot expiré (date de péremption dépassée)
     */
    EXPIRED,

    /**
     * Lot rappelé par le fournisseur ou retiré du marché
     */
    RECALLED,

    /**
     * Lot épuisé (quantité = 0)
     */
    SOLD_OUT,

    /**
     * Lot en quarantaine (problème qualité détecté)
     */
    QUARANTINE
}