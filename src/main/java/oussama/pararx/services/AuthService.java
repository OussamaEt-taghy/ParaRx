package oussama.pararx.services;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.dtos.user.LoginRequest;
import oussama.pararx.entities.User;
import oussama.pararx.enums.Role;
import oussama.pararx.repositories.UserRepository;
import oussama.pararx.utils.SecurityUtil;
import java.util.Optional;

@Slf4j
public class AuthService {

    private final UserRepository userRepository;

    public AuthService() {
        this.userRepository = new UserRepository();
    }

    /**
     * Authentifie un utilisateur avec username/password
     * @param loginRequest les données de connexion
     * @return l'utilisateur authentifié ou Optional.empty() si échec
     */
    public Optional<User> authenticate(LoginRequest loginRequest) {
        try {
            log.info("Tentative de connexion pour l'utilisateur: {}", loginRequest.getUsername());
            // Validation des données d'entrée
            if (loginRequest.getUsername() == null || loginRequest.getPassword() == null) {
                log.warn("Username ou password null");
                return Optional.empty();
            }
            // Rechercher l'utilisateur
            Optional<User> userOptional = userRepository.findByUsername(loginRequest.getUsername());
            if (userOptional.isEmpty()) {
                log.warn("Utilisateur non trouvé: {}", loginRequest.getUsername());
                return Optional.empty();
            }
            User user = userOptional.get();
            // Vérifier si l'utilisateur est actif
            if (!user.getIsActive()) {
                log.warn("Tentative de connexion d'un utilisateur inactif: {}", loginRequest.getUsername());
                return Optional.empty();
            }
            // Vérifier le mot de passe
            if (!SecurityUtil.verifyPassword(loginRequest.getPassword(), user.getPassword())) {
                log.warn("Mot de passe incorrect pour l'utilisateur: {}", loginRequest.getUsername());
                return Optional.empty();
            }
            log.info("Connexion réussie pour l'utilisateur: {}", loginRequest.getUsername());
            return Optional.of(user);

        } catch (Exception e) {
            log.error("Erreur lors de l'authentification de l'utilisateur: {}", loginRequest.getUsername(), e);
            return Optional.empty();
        }
    }

    /**
     * Crée un nouvel utilisateur
     * @param username nom d'utilisateur
     * @param password mot de passe en clair
     * @param firstName prénom
     * @param lastName nom
     * @param role rôle
     * @param createdBy utilisateur qui crée ce compte
     * @return l'utilisateur créé
     */
    public User createUser(String username, String password, String firstName, String lastName,
                          Role role, String createdBy) {
        // Vérifier si l'utilisateur existe déjà
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Un utilisateur avec ce nom existe déjà");
        }
        // Valider la force du mot de passe
        if (!SecurityUtil.isPasswordStrong(password)) {
            throw new IllegalArgumentException("Le mot de passe ne respecte pas les critères de sécurité");
        }
        // Créer l'utilisateur
        User user = User.builder()
                .username(username)
                .password(SecurityUtil.hashPassword(password))
                .firstName(firstName)
                .lastName(lastName)
                .role(role)
                .isActive(true)
                .createdBy(createdBy)
                .build();
        User savedUser = userRepository.save(user);
        log.info("Nouvel utilisateur créé: {}", username);

        return savedUser;
    }

    /**
     * Change le mot de passe d'un utilisateur
     * @param userId ID de l'utilisateur
     * @param oldPassword ancien mot de passe
     * @param newPassword nouveau mot de passe
     * @param updatedBy utilisateur qui fait la modification
     * @return true si le changement a réussi
     */
    public boolean changePassword(String userId, String oldPassword, String newPassword, String updatedBy) {
        try {
            Optional<User> userOptional = userRepository.findById(java.util.UUID.fromString(userId));
            if (userOptional.isEmpty()) {
                return false;
            }
            User user = userOptional.get();
            // Vérifier l'ancien mot de passe
            if (!SecurityUtil.verifyPassword(oldPassword, user.getPassword())) {
                return false;
            }
            // Valider le nouveau mot de passe
            if (!SecurityUtil.isPasswordStrong(newPassword)) {
                throw new IllegalArgumentException("Le nouveau mot de passe ne respecte pas les critères de sécurité");
            }
            // Mettre à jour le mot de passe
            user.setPassword(SecurityUtil.hashPassword(newPassword));
            user.setUpdatedBy(updatedBy);
            userRepository.save(user);
            log.info("Mot de passe changé pour l'utilisateur: {}", user.getUsername());
            return true;
        } catch (Exception e) {
            log.error("Erreur lors du changement de mot de passe pour l'utilisateur: {}", userId, e);
            return false;
        }
    }

    /**
     * Désactive un utilisateur
     * @param userId ID de l'utilisateur
     * @param updatedBy utilisateur qui fait la modification
     * @return true si la désactivation a réussi
     */
    public boolean deactivateUser(String userId, String updatedBy) {
        try {
            Optional<User> userOptional = userRepository.findById(java.util.UUID.fromString(userId));
            if (userOptional.isEmpty()) {
                return false;
            }
            User user = userOptional.get();
            user.setIsActive(false);
            user.setUpdatedBy(updatedBy);
            userRepository.save(user);
            log.info("Utilisateur désactivé: {}", user.getUsername());
            return true;
        } catch (Exception e) {
            log.error("Erreur lors de la désactivation de l'utilisateur: {}", userId, e);
            return false;
        }
    }
}