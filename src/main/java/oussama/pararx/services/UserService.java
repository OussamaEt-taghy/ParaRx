package oussama.pararx.services;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.dtos.user.ChangePasswordRequest;
import oussama.pararx.dtos.user.CreateUserRequest;
import oussama.pararx.dtos.user.UpdateUserRequest;
import oussama.pararx.entities.User;
import oussama.pararx.repositories.UserRepository;
import oussama.pararx.utils.SecurityUtil;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
public class UserService {
    private final UserRepository userRepository;
    public UserService() {
        this.userRepository = new UserRepository();
    }

    /**
     * Crée un nouvel utilisateur à partir d'un DTO
     * @param createUserRequest les données pour créer l'utilisateur
     */
    public User createUser(CreateUserRequest createUserRequest) {
        log.info("Création d'un nouvel utilisateur: {}", createUserRequest.getUsername());
        // Validation métier : vérifier si l'utilisateur existe déjà
        if (userRepository.existsByUsername(createUserRequest.getUsername())) {
            throw new IllegalArgumentException("Un utilisateur avec ce nom existe déjà: " + createUserRequest.getUsername());
        }
        // Validation de la force du mot de passe
        if (!SecurityUtil.isPasswordStrong(createUserRequest.getPassword())) {
            throw new IllegalArgumentException("Le mot de passe ne respecte pas les critères de sécurité");
        }
        // Construction de l'entité User à partir du DTO
        // Pattern Builder de Lombok pour une construction fluide
        User user = User.builder()
                .username(createUserRequest.getUsername())
                .password(SecurityUtil.hashPassword(createUserRequest.getPassword())) // Hachage sécurisé
                .firstName(createUserRequest.getFirstName())
                .lastName(createUserRequest.getLastName())
                .role(createUserRequest.getRole())
                .phone(createUserRequest.getPhone())
                .isActive(true)
                .createdBy(createUserRequest.getCreatedBy())
                .build();
        // Sauvegarde en base de données
        User savedUser = userRepository.save(user);
        log.info("Nouvel utilisateur créé avec succès: {} (ID: {})", savedUser.getUsername(), savedUser.getId());
        return savedUser;
    }
    /**
     * Met à jour un utilisateur existant
     * @param updateUserRequest les données de mise à jour
     */
    public User updateUser(UpdateUserRequest updateUserRequest) {
        log.info("Mise à jour de l'utilisateur ID: {}", updateUserRequest.getId());
        Optional<User> userOptional = userRepository.findById(updateUserRequest.getId());
        if (userOptional.isEmpty()) {
            throw new IllegalArgumentException("Utilisateur non trouvé avec l'ID: " + updateUserRequest.getId());
        }
        User user = userOptional.get();
        // Mise à jour des champs non-null seulement (pattern de mise à jour partielle)
        if (updateUserRequest.getFirstName() != null) {
            user.setFirstName(updateUserRequest.getFirstName());
        }
        if (updateUserRequest.getLastName() != null) {
            user.setLastName(updateUserRequest.getLastName());
        }
        if (updateUserRequest.getRole() != null) {
            user.setRole(updateUserRequest.getRole());
        }
        if (updateUserRequest.getPhone() != null) {
            user.setPhone(updateUserRequest.getPhone());
        }
        if (updateUserRequest.getIsActive() != null) {
            user.setIsActive(updateUserRequest.getIsActive());
        }
        if (updateUserRequest.getUpdatedBy() != null) {
            user.setUpdatedBy(updateUserRequest.getUpdatedBy());
        }
        User updatedUser = userRepository.save(user);
        log.info("Utilisateur mis à jour: {} (ID: {})", updatedUser.getUsername(), updatedUser.getId());
        return updatedUser;
    }
    /**
     * Change le mot de passe d'un utilisateur
     */
    public boolean changePassword(ChangePasswordRequest changePasswordDTO) {
        log.info("Changement de mot de passe pour l'utilisateur ID: {}", changePasswordDTO.getUserId());
        try {
            // Rechercher l'utilisateur
            Optional<User> userOptional = userRepository.findById(changePasswordDTO.getUserId());
            if (userOptional.isEmpty()) {
                log.warn("Utilisateur non trouvé pour changement de mot de passe: {}", changePasswordDTO.getUserId());
                return false;
            }
            User user = userOptional.get();
            // Vérifier l'ancien mot de passe
            if (!SecurityUtil.verifyPassword(changePasswordDTO.getOldPassword(), user.getPassword())) {
                log.warn("Ancien mot de passe incorrect pour l'utilisateur: {}", user.getUsername());
                return false;
            }
            // Valider le nouveau mot de passe
            if (!SecurityUtil.isPasswordStrong(changePasswordDTO.getNewPassword())) {
                throw new IllegalArgumentException("Le nouveau mot de passe ne respecte pas les critères de sécurité");
            }
            // Mettre à jour le mot de passe
            user.setPassword(SecurityUtil.hashPassword(changePasswordDTO.getNewPassword()));
            user.setUpdatedBy(changePasswordDTO.getUpdatedBy());
            userRepository.save(user);
            log.info("Mot de passe changé avec succès pour l'utilisateur: {}", user.getUsername());
            return true;
        } catch (Exception e) {
            log.error("Erreur lors du changement de mot de passe pour l'utilisateur: {}",
                     changePasswordDTO.getUserId(), e);
            return false;
        }
    }
    /**
     * Désactive un utilisateur (soft delete)
     */
    public boolean deactivateUser(UUID userId, String updatedBy) {
        log.info("Désactivation de l'utilisateur ID: {}", userId);
        try {
            Optional<User> userOptional = userRepository.findById(userId);
            if (userOptional.isEmpty()) {
                log.warn("Utilisateur non trouvé pour désactivation: {}", userId);
                return false;
            }
            User user = userOptional.get();
            user.setIsActive(false);
            user.setUpdatedBy(updatedBy);
            userRepository.save(user);
            log.info("Utilisateur désactivé: {} (ID: {})", user.getUsername(), userId);
            return true;
        } catch (Exception e) {
            log.error("Erreur lors de la désactivation de l'utilisateur: {}", userId, e);
            return false;
        }
    }
    /**
     * Recherche un utilisateur par son ID
     */
    public Optional<User> getUserById(UUID userId) {
        log.debug("Recherche utilisateur par ID: {}", userId);
        return userRepository.findById(userId);
    }

    /**
     * Recherche un utilisateur par son nom d'utilisateur
     */
    public Optional<User> getUserByname(String username) {
        log.debug("Recherche utilisateur par username: {}", username);
        return userRepository.findByUsername(username);
    }

    /**
     * Récupère tous les utilisateurs actifs
     */
    public List<User> getAllUsers() {
        log.debug("Récupération de tous les utilisateurs");
        return userRepository.findAll();
    }

    /**
     * Vérifie si un nom d'utilisateur existe déjà
     */
    public boolean existsByUsername(String username) {
        return userRepository.existsByUsername(username);
    }

    /**
     * Réinitialise le mot de passe d'un utilisateur (admin uniquement)
     */
    public void resetUserPassword(UUID userId, String newPassword, String updatedBy) {
        log.info("Réinitialisation du mot de passe pour l'utilisateur ID: {}", userId);

        Optional<User> userOptional = userRepository.findById(userId);
        if (userOptional.isEmpty()) {
            throw new IllegalArgumentException("Utilisateur non trouvé avec l'ID: " + userId);
        }

        // Valider le nouveau mot de passe
        if (!SecurityUtil.isPasswordStrong(newPassword)) {
            throw new IllegalArgumentException("Le nouveau mot de passe ne respecte pas les critères de sécurité (minimum 8 caractères)");
        }

        User user = userOptional.get();
        user.setPassword(SecurityUtil.hashPassword(newPassword));
        user.setUpdatedBy(updatedBy);
        userRepository.save(user);

        log.info("Mot de passe réinitialisé avec succès pour l'utilisateur: {}", user.getUsername());
    }
}
