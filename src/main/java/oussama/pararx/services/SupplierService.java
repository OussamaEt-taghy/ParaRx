package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Supplier;
import oussama.pararx.repositories.SupplierRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
public class SupplierService {

    private final SupplierRepository supplierRepository;

    public SupplierService() {
        this.supplierRepository = new SupplierRepository();
    }

    /**
     * Crée un nouveau fournisseur
     */
    public Supplier createSupplier(String name, String phone, String address, String createdBy) {
        log.info("Création d'un nouveau fournisseur: {}", name);

        // Validation métier : vérifier si le fournisseur existe déjà
        if (supplierRepository.existsByName(name)) {
            throw new IllegalArgumentException("Un fournisseur avec ce nom existe déjà: " + name);
        }

        // Validation du nom
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Le nom du fournisseur est obligatoire");
        }

        // Construction de l'entité Supplier
        Supplier supplier = Supplier.builder()
                .name(name.trim())
                .phone(phone != null ? phone.trim() : null)
                .address(address != null ? address.trim() : null)
                .isActive(true) // Par défaut, un nouveau fournisseur est actif
                .createdBy(createdBy)
                .build();

        // Sauvegarde en base de données
        Supplier savedSupplier = supplierRepository.save(supplier);
        log.info("Nouveau fournisseur créé avec succès: {} (ID: {})", savedSupplier.getName(), savedSupplier.getId());

        return savedSupplier;
    }

    /**
     * Met à jour un fournisseur existant
     */
    public Supplier updateSupplier(UUID id, String name, String phone, String address, String updatedBy) {
        log.info("Mise à jour du fournisseur ID: {}", id);

        Optional<Supplier> supplierOptional = supplierRepository.findById(id);
        if (supplierOptional.isEmpty()) {
            throw new IllegalArgumentException("Fournisseur non trouvé avec l'ID: " + id);
        }

        Supplier supplier = supplierOptional.get();

        // Vérifier si le nouveau nom n'existe pas déjà (sauf si c'est le même fournisseur)
        if (name != null && !name.equals(supplier.getName()) &&
            supplierRepository.existsByNameExcludingId(name, id)) {
            throw new IllegalArgumentException("Un fournisseur avec ce nom existe déjà: " + name);
        }

        // Mise à jour des champs
        if (name != null && !name.trim().isEmpty()) {
            supplier.setName(name.trim());
        }
        if (phone != null) {
            supplier.setPhone(phone.trim().isEmpty() ? null : phone.trim());
        }
        if (address != null) {
            supplier.setAddress(address.trim().isEmpty() ? null : address.trim());
        }
        if (updatedBy != null) {
            supplier.setUpdatedBy(updatedBy);
        }

        Supplier updatedSupplier = supplierRepository.save(supplier);
        log.info("Fournisseur mis à jour: {} (ID: {})", updatedSupplier.getName(), updatedSupplier.getId());

        return updatedSupplier;
    }

    /**
     * Active ou désactive un fournisseur
     */
    public Supplier toggleSupplierStatus(UUID id, String updatedBy) {
        log.info("=== DÉBUT toggleSupplierStatus ===");
        System.out.println("=== DÉBUT toggleSupplierStatus ===");
        log.info("Changement du statut du fournisseur ID: {}", id);
        System.out.println("Changement du statut du fournisseur ID: " + id);
        log.info("Modifié par: {}", updatedBy);
        System.out.println("Modifié par: " + updatedBy);

        Optional<Supplier> supplierOptional = supplierRepository.findById(id);
        if (supplierOptional.isEmpty()) {
            log.error("ERREUR: Fournisseur non trouvé avec l'ID: {}", id);
            throw new IllegalArgumentException("Fournisseur non trouvé avec l'ID: " + id);
        }

        Supplier supplier = supplierOptional.get();
        boolean oldStatus = supplier.getIsActive();
        boolean newStatus = !oldStatus;

        log.info("Fournisseur trouvé: {} (ID: {})", supplier.getName(), supplier.getId());
        System.out.println("Fournisseur trouvé: " + supplier.getName() + " (ID: " + supplier.getId() + ")");
        log.info("Statut AVANT modification: {}", oldStatus);
        System.out.println("Statut AVANT modification: " + oldStatus);
        log.info("Statut APRÈS modification (calculé): {}", newStatus);
        System.out.println("Statut APRÈS modification (calculé): " + newStatus);

        supplier.setIsActive(newStatus);
        supplier.setUpdatedBy(updatedBy);

        log.info("Appel de supplierRepository.save()...");
        System.out.println("Appel de supplierRepository.save()...");
        Supplier updatedSupplier = supplierRepository.save(supplier);

        log.info("Retour de supplierRepository.save():");
        System.out.println("Retour de supplierRepository.save():");
        log.info("  - ID: {}", updatedSupplier.getId());
        System.out.println("  - ID: " + updatedSupplier.getId());
        log.info("  - Nom: {}", updatedSupplier.getName());
        System.out.println("  - Nom: " + updatedSupplier.getName());
        log.info("  - Statut dans l'objet retourné: {}", updatedSupplier.getIsActive());
        System.out.println("  - Statut dans l'objet retourné: " + updatedSupplier.getIsActive());
        log.info("  - ModifiéPar: {}", updatedSupplier.getUpdatedBy());
        System.out.println("  - ModifiéPar: " + updatedSupplier.getUpdatedBy());
        log.info("  - ModifiéLe: {}", updatedSupplier.getUpdatedAt());
        System.out.println("  - ModifiéLe: " + updatedSupplier.getUpdatedAt());

        // Vérification supplémentaire en relisant depuis la DB
        log.info("=== VÉRIFICATION EN RELISANT DEPUIS LA DB ===");
        Optional<Supplier> verificationOptional = supplierRepository.findById(id);
        if (verificationOptional.isPresent()) {
            Supplier verificationSupplier = verificationOptional.get();
            log.info("Statut relu depuis la DB: {}", verificationSupplier.getIsActive());
            if (verificationSupplier.getIsActive().equals(updatedSupplier.getIsActive())) {
                log.info("✅ COHÉRENCE: Le statut en DB correspond à l'objet retourné");
            } else {
                log.error("❌ INCOHÉRENCE: Statut en DB ({}) != objet retourné ({})",
                    verificationSupplier.getIsActive(), updatedSupplier.getIsActive());
            }
        }

        log.info("Statut du fournisseur modifié: {} -> {} (ID: {})",
                updatedSupplier.getName(),
                updatedSupplier.getIsActive() ? "Actif" : "Inactif",
                updatedSupplier.getId());
        log.info("=== FIN toggleSupplierStatus ===");

        return updatedSupplier;
    }

    /**
     * Supprime un fournisseur
     */
    public boolean deleteSupplier(UUID id) {
        log.info("Suppression du fournisseur ID: {}", id);

        try {
            Optional<Supplier> supplierOptional = supplierRepository.findById(id);
            if (supplierOptional.isEmpty()) {
                log.warn("Fournisseur non trouvé pour suppression: {}", id);
                return false;
            }

            Supplier supplier = supplierOptional.get();

            // Vérifier si le fournisseur a des produits associés
            if (supplierRepository.hasProducts(id)) {
                throw new IllegalStateException("Impossible de supprimer ce fournisseur car il a des produits associés. " +
                        "Veuillez d'abord désactiver le fournisseur ou réassigner ses produits.");
            }

            supplierRepository.delete(id);
            log.info("Fournisseur supprimé: {} (ID: {})", supplier.getName(), id);
            return true;
        } catch (Exception e) {
            log.error("Erreur lors de la suppression du fournisseur: {}", id, e);
            throw e;
        }
    }

    /**
     * Récupère tous les fournisseurs
     */
    public List<Supplier> getAllSuppliers() {
        log.debug("Récupération de tous les fournisseurs");
        return supplierRepository.findAll();
    }

    /**
     * Récupère uniquement les fournisseurs actifs
     */
    public List<Supplier> getActiveSuppliers() {
        log.debug("Récupération des fournisseurs actifs");
        return supplierRepository.findAllActive();
    }

    /**
     * Récupère tous les fournisseurs actifs (alias pour getActiveSuppliers)
     */
    public List<Supplier> getAllActiveSuppliers() {
        return getActiveSuppliers();
    }

    /**
     * Recherche des fournisseurs par nom, téléphone ou adresse
     */
    public List<Supplier> searchSuppliers(String searchTerm) {
        log.debug("Recherche fournisseurs avec: {}", searchTerm);
        if (searchTerm == null || searchTerm.trim().isEmpty()) {
            return getAllSuppliers();
        }
        return supplierRepository.search(searchTerm.trim());
    }

    /**
     * Recherche un fournisseur par son ID
     */
    public Optional<Supplier> getSupplierById(UUID id) {
        log.debug("Recherche fournisseur par ID: {}", id);
        return supplierRepository.findById(id);
    }

    /**
     * Recherche un fournisseur par son nom
     */
    public Optional<Supplier> getSupplierByName(String name) {
        log.debug("Recherche fournisseur par nom: {}", name);
        if (name == null || name.trim().isEmpty()) {
            return Optional.empty();
        }
        return supplierRepository.findByName(name.trim());
    }

    /**
     * Vérifie si un fournisseur existe par son nom
     */
    public boolean supplierExistsByName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return false;
        }
        return supplierRepository.existsByName(name.trim());
    }

    /**
     * Compte le nombre total de fournisseurs
     */
    public long countSuppliers() {
        return supplierRepository.count();
    }

    /**
     * Compte le nombre de fournisseurs actifs
     */
    public long countActiveSuppliers() {
        return supplierRepository.countActive();
    }

    /**
     * Vérifie si un fournisseur peut être supprimé (n'a pas de produits associés)
     */
    public boolean canDeleteSupplier(UUID id) {
        return !supplierRepository.hasProducts(id);
    }
}