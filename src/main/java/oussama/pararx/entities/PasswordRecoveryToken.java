package oussama.pararx.entities;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entité représentant un token de récupération de mot de passe
 */
@Entity
@Table(name = "password_recovery_tokens")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PasswordRecoveryToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /**
     * Code de récupération généré (6 caractères alphanumériques)
     */
    @Column(nullable = false, unique = true, length = 6)
    private String recoveryCode;

    /**
     * Nom d'utilisateur associé au token
     */
    @Column(nullable = false, length = 50)
    private String username;

    /**
     * Date et heure de création du token
     */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * Date et heure d'expiration du token (24h par défaut)
     */
    @Column(nullable = false)
    private LocalDateTime expiresAt;

    /**
     * Indique si le token a été utilisé
     */
    @Column(nullable = false)
    @Builder.Default
    private Boolean used = false;

    /**
     * Date et heure d'utilisation du token
     */
    private LocalDateTime usedAt;

    /**
     * Vérifie si le token a expiré
     */
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiresAt);
    }

    /**
     * Vérifie si le token est valide (pas utilisé et pas expiré)
     */
    public boolean isValid() {
        return !used && !isExpired();
    }
}
