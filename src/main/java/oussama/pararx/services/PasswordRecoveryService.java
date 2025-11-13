package oussama.pararx.services;

import lombok.extern.slf4j.Slf4j;
import oussama.pararx.entities.PasswordRecoveryToken;
import oussama.pararx.repositories.PasswordRecoveryTokenRepository;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Service pour gérer la récupération de mot de passe
 */
@Slf4j
public class PasswordRecoveryService {

    private final PasswordRecoveryTokenRepository tokenRepository;
    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int CODE_LENGTH = 6;
    private static final int EXPIRATION_HOURS = 24;
    private final SecureRandom random = new SecureRandom();

    public PasswordRecoveryService() {
        this.tokenRepository = new PasswordRecoveryTokenRepository();
    }

    /**
     * Génère un code de récupération pour un utilisateur
     * @param username le nom d'utilisateur
     * @return le code de récupération généré
     */
    public String generateRecoveryCode(String username) {
        log.info("Génération d'un code de récupération pour: {}", username);

        // Générer un code unique
        String code = generateUniqueCode();

        // Calculer la date d'expiration (24h)
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(EXPIRATION_HOURS);

        // Créer le token
        PasswordRecoveryToken token = PasswordRecoveryToken.builder()
            .recoveryCode(code)
            .username(username)
            .expiresAt(expiresAt)
            .used(false)
            .build();

        // Sauvegarder en base de données
        tokenRepository.save(token);

        log.info("Code de récupération généré et sauvegardé: {} (expire le: {})", code, expiresAt);

        return code;
    }

    /**
     * Génère un code alphanumérique unique de 6 caractères
     */
    private String generateUniqueCode() {
        String code;
        int attempts = 0;
        int maxAttempts = 10;

        do {
            code = generateRandomCode();
            attempts++;

            if (attempts >= maxAttempts) {
                log.warn("Difficulté à générer un code unique après {} tentatives", attempts);
            }
        } while (tokenRepository.existsByRecoveryCode(code) && attempts < maxAttempts);

        return code;
    }

    /**
     * Génère un code alphanumérique aléatoire
     */
    private String generateRandomCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
        }
        return code.toString();
    }

    /**
     * Valide un code de récupération
     * @param code le code de récupération
     * @return Optional contenant le nom d'utilisateur si le code est valide
     */
    public Optional<String> validateRecoveryCode(String code) {
        log.info("Validation du code de récupération: {}", code);

        Optional<PasswordRecoveryToken> tokenOpt = tokenRepository.findByRecoveryCode(code);

        if (tokenOpt.isEmpty()) {
            log.warn("Code de récupération invalide: {}", code);
            return Optional.empty();
        }

        PasswordRecoveryToken token = tokenOpt.get();

        // Vérifier si le token est valide (pas utilisé et pas expiré)
        if (!token.isValid()) {
            if (token.getUsed()) {
                log.warn("Code de récupération déjà utilisé: {}", code);
            } else if (token.isExpired()) {
                log.warn("Code de récupération expiré: {}", code);
            }
            return Optional.empty();
        }

        log.info("Code de récupération valide pour l'utilisateur: {}", token.getUsername());
        return Optional.of(token.getUsername());
    }

    /**
     * Marque un code comme utilisé après la réinitialisation du mot de passe
     * @param code le code de récupération
     */
    public void markCodeAsUsed(String code) {
        log.info("Marquage du code comme utilisé: {}", code);

        Optional<PasswordRecoveryToken> tokenOpt = tokenRepository.findByRecoveryCode(code);

        if (tokenOpt.isPresent()) {
            PasswordRecoveryToken token = tokenOpt.get();
            tokenRepository.markAsUsed(token.getId());
            log.info("Code marqué comme utilisé: {}", code);
        } else {
            log.warn("Tentative de marquage d'un code inexistant: {}", code);
        }
    }

    /**
     * Nettoie les tokens expirés (à appeler périodiquement)
     */
    public void cleanupExpiredTokens() {
        log.info("Nettoyage des tokens expirés");
        int deleted = tokenRepository.deleteExpiredTokens();
        log.info("Tokens expirés supprimés: {}", deleted);
    }
}
