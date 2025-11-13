package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.Segment;
import oussama.pararx.repositories.SegmentRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
public class SegmentService {
    private final SegmentRepository segmentRepository;
    public SegmentService() {
        this.segmentRepository = new SegmentRepository();
    }

    /**
     * Crée un nouveau segment
     */
    public Segment createSegment(String name, String description, String createdBy) {
        log.info("Création d'un nouveau segment: {}", name);

        // Validation métier : vérifier si le segment existe déjà
        if (segmentRepository.existsByName(name)) {
            throw new IllegalArgumentException("Un segment avec ce nom existe déjà: " + name);
        }

        // Validation du nom
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Le nom du segment est obligatoire");
        }

        // Construction de l'entité Segment
        Segment segment = Segment.builder()
                .name(name.trim())
                .description(description != null ? description.trim() : null)
                .createdBy(createdBy)
                .build();

        // Sauvegarde en base de données
        Segment savedSegment = segmentRepository.save(segment);
        log.info("Nouveau segment créé avec succès: {} (ID: {})", savedSegment.getName(), savedSegment.getId());

        return savedSegment;
    }

    /**
     * Met à jour un segment existant
     */
    public Segment updateSegment(UUID id, String name, String description, String updatedBy) {
        log.info("Mise à jour du segment ID: {}", id);

        Optional<Segment> segmentOptional = segmentRepository.findById(id);
        if (segmentOptional.isEmpty()) {
            throw new IllegalArgumentException("Segment non trouvé avec l'ID: " + id);
        }

        Segment segment = segmentOptional.get();

        // Vérifier si le nouveau nom n'existe pas déjà (sauf si c'est le même segment)
        if (name != null && !name.equals(segment.getName()) && segmentRepository.existsByName(name)) {
            throw new IllegalArgumentException("Un segment avec ce nom existe déjà: " + name);
        }

        // Mise à jour des champs
        if (name != null && !name.trim().isEmpty()) {
            segment.setName(name.trim());
        }
        if (description != null) {
            segment.setDescription(description.trim());
        }
        if (updatedBy != null) {
            segment.setUpdatedBy(updatedBy);
        }

        Segment updatedSegment = segmentRepository.save(segment);
        log.info("Segment mis à jour: {} (ID: {})", updatedSegment.getName(), updatedSegment.getId());

        return updatedSegment;
    }

    /**
     * Supprime un segment
     */
    public boolean deleteSegment(UUID id) {
        log.info("Suppression du segment ID: {}", id);

        try {
            Optional<Segment> segmentOptional = segmentRepository.findById(id);
            if (segmentOptional.isEmpty()) {
                log.warn("Segment non trouvé pour suppression: {}", id);
                return false;
            }

            Segment segment = segmentOptional.get();

            // Vérifier si le segment a des produits associés
            if (segment.getProducts() != null && !segment.getProducts().isEmpty()) {
                throw new IllegalStateException("Impossible de supprimer ce segment car il contient " +
                    segment.getProducts().size() + " produit(s)");
            }

            segmentRepository.delete(id);
            log.info("Segment supprimé: {} (ID: {})", segment.getName(), id);
            return true;
        } catch (Exception e) {
            log.error("Erreur lors de la suppression du segment: {}", id, e);
            throw e;
        }
    }

    /**
     * Récupère tous les segments
     */
    public List<Segment> getAllSegments() {
        log.debug("Récupération de tous les segments");
        return segmentRepository.findAll();
    }

    /**
     * Recherche des segments par nom
     */
    public List<Segment> searchSegments(String searchTerm) {
        log.debug("Recherche segments avec: {}", searchTerm);
        if (searchTerm == null || searchTerm.trim().isEmpty()) {
            return getAllSegments();
        }
        return segmentRepository.searchByName(searchTerm.trim());
    }

    /**
     * Recherche un segment par son ID
     */
    public Optional<Segment> getSegmentById(UUID id) {
        log.debug("Recherche segment par ID: {}", id);
        return segmentRepository.findById(id);
    }

    /**
     * Recherche un segment par son nom
     */
    public Optional<Segment> getSegmentByName(String name) {
        log.debug("Recherche segment par nom: {}", name);
        return segmentRepository.findByName(name);
    }

    /**
     * Récupère tous les segments actifs (pour l'instant tous les segments)
     */
    public List<Segment> getAllActiveSegments() {
        log.debug("Récupération de tous les segments actifs");
        // Pour l'instant, l'entité Segment n'a pas de champ isActive, donc on retourne tous les segments
        return segmentRepository.findAll();
    }

    /**
     * Compte le nombre total de segments
     */
    public long countSegments() {
        return segmentRepository.count();
    }
}
