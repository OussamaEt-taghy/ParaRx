package oussama.pararx.utils;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.User;
import oussama.pararx.enums.Role;

import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
public class UserSession {
    private static UserSession instance;
    private User currentUser;
    private LocalDateTime loginTime;
    private LocalDateTime lastActivity;
    private UserSession() {
        // Constructeur privé pour le singleton
    }

    /**
     * Obtient l'instance singleton de UserSession
     * @return l'instance de UserSession
     */
    public static synchronized UserSession getInstance() {
        if (instance == null) {
            instance = new UserSession();
        }
        return instance;
    }

    /**
     * Connecte un utilisateur
     * @param user l'utilisateur à connecter
     */
    public void login(User user) {
        this.currentUser = user;
        this.loginTime = LocalDateTime.now();
        this.lastActivity = LocalDateTime.now();
        log.info("Utilisateur connecté: {} ({})", user.getUsername(), user.getRole());
    }

    /**
     * Déconnecte l'utilisateur actuel
     */
    public void logout() {
        if (currentUser != null) {
            log.info("Utilisateur déconnecté: {}", currentUser.getUsername());
            this.currentUser = null;
            this.loginTime = null;
            this.lastActivity = null;
        }
    }

    /**
     * Vérifie si un utilisateur est connecté
     * @return true si un utilisateur est connecté
     */
    public boolean isLoggedIn() {
        return currentUser != null;
    }

    /**
     * Obtient l'utilisateur actuellement connecté
     * @return l'utilisateur connecté ou Optional.empty()
     */
    public Optional<User> getCurrentUser() {
        updateLastActivity();
        return Optional.ofNullable(currentUser);
    }

    /**
     * Obtient le nom d'utilisateur actuel
     * @return le nom d'utilisateur ou "Non connecté"
     */
    public String getCurrentUsername() {
        return currentUser != null ? currentUser.getUsername() : "Non connecté";
    }

    /**
     * Obtient le rôle de l'utilisateur actuel
     * @return le rôle ou null
     */
    public Role getCurrentUserRole() {
        return currentUser != null ? currentUser.getRole() : null;
    }

    /**
     * Obtient le nom complet de l'utilisateur actuel
     * @return le nom complet
     */
    public String getCurrentUserFullName() {
        if (currentUser != null) {
            return currentUser.getFirstName() + " " + currentUser.getLastName();
        }
        return "Non connecté";
    }

    /**
     * Vérifie si l'utilisateur actuel a un rôle spécifique
     * @param role le rôle à vérifier
     * @return true si l'utilisateur a ce rôle
     */
    public boolean hasRole(Role role) {
        return currentUser != null && currentUser.getRole() == role;
    }

    /**
     * Vérifie si l'utilisateur actuel est administrateur
     * @return true si l'utilisateur est admin
     */
    public boolean isAdmin() {
        return hasRole(Role.ADMIN);
    }

    /**
     * Vérifie si l'utilisateur actuel est vendeur
     * @return true si l'utilisateur est seller
     */
    public boolean isSeller() {
        return hasRole(Role.SELLER);
    }

    /**
     * Vérifie si l'utilisateur peut modifier les données
     * Dans votre système : ADMIN peut tout, SELLER peut certaines choses
     * @return true si l'utilisateur peut modifier
     */
    public boolean canModify() {
        return currentUser != null && (isAdmin() || isSeller());
    }

    /**
     * Obtient l'heure de connexion
     * @return l'heure de connexion
     */
    public LocalDateTime getLoginTime() {
        return loginTime;
    }

    /**
     * Obtient l'heure de la dernière activité
     * @return l'heure de la dernière activité
     */
    public LocalDateTime getLastActivity() {
        return lastActivity;
    }

    /**
     * Met à jour l'heure de la dernière activité
     */
    public void updateLastActivity() {
        if (currentUser != null) {
            this.lastActivity = LocalDateTime.now();
        }
    }

    /**
     * Calcule la durée de la session en minutes
     * @return la durée de session en minutes
     */
    public long getSessionDurationMinutes() {
        if (loginTime != null) {
            return java.time.Duration.between(loginTime, LocalDateTime.now()).toMinutes();
        }
        return 0;
    }

    /**
     * Vérifie si la session est expirée (plus de 8 heures d'inactivité)
     * @return true si la session est expirée
     */
    public boolean isSessionExpired() {
        if (lastActivity == null) {
            return false;
        }
        return java.time.Duration.between(lastActivity, LocalDateTime.now()).toHours() > 8;
    }

    /**
     * Force l'expiration de la session si elle est expirée
     */
    public void checkAndExpireSession() {
        if (isSessionExpired()) {
            log.warn("Session expirée pour l'utilisateur: {}", getCurrentUsername());
            logout();
        }
    }
}