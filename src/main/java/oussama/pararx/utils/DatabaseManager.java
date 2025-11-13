package oussama.pararx.utils;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import lombok.extern.slf4j.Slf4j;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

@Slf4j
public class DatabaseManager {
    private static DatabaseManager instance;
    private EntityManagerFactory entityManagerFactory;
    private EntityManager entityManager;

    private DatabaseManager() {
        // Constructeur privé pour le singleton
    }

    /**
     * Obtient l'instance singleton de DatabaseManager
     * @return l'instance de DatabaseManager
     */
    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }

    /**
     * Initialise la connexion à la base de données
     */
    public void initialize() {
        try {
            log.info("Initialisation de la connexion à la base de données...");
            // Charger les propriétés de configuration
            Properties properties = loadDatabaseProperties();
            // Créer l'EntityManagerFactory
            entityManagerFactory = Persistence.createEntityManagerFactory("ParaRxPU", properties);
            // Créer l'EntityManager
            entityManager = entityManagerFactory.createEntityManager();
            log.info("Connexion à la base de données établie avec succès");
            // Créer l'utilisateur admin par défaut si nécessaire
            createDefaultAdminUser();
        } catch (Exception e) {
            log.error("Erreur lors de l'initialisation de la base de données", e);
            throw new RuntimeException("Impossible d'initialiser la base de données", e);
        }
    }

    /**
     * Charge les propriétés de la base de données depuis application.properties
     * @return les propriétés chargées
     */
    private Properties loadDatabaseProperties() {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("oussama/pararx/application.properties")) {
            if (input == null) {
                log.warn("Fichier application.properties non trouvé, utilisation des valeurs par défaut");
                return getDefaultProperties();
            }
            properties.load(input);
            log.info("Propriétés de base de données chargées depuis application.properties");
        } catch (IOException e) {
            log.warn("Erreur lors du chargement de application.properties, utilisation des valeurs par défaut", e);
            return getDefaultProperties();
        }
        return properties;
    }

    /**
     * Retourne les propriétés par défaut de la base de données
     * @return les propriétés par défaut
     */
    private Properties getDefaultProperties() {
        Properties properties = new Properties();

        // Déterminer l'environnement (dev ou prod)
        String environment = System.getProperty("app.environment", "development");

        if ("production".equals(environment)) {
            // Configuration PRODUCTION (mot de passe plus sécurisé)
            properties.setProperty("jakarta.persistence.jdbc.driver", "org.postgresql.Driver");
            properties.setProperty("jakarta.persistence.jdbc.url", "jdbc:postgresql://localhost:5432/pararx_db");
            properties.setProperty("jakarta.persistence.jdbc.user", "pararx_user");
            properties.setProperty("jakarta.persistence.jdbc.password", "ParaRx2025@Secure#");

            properties.setProperty("hibernate.hbm2ddl.auto", "update");
            properties.setProperty("hibernate.show_sql", "false");
            properties.setProperty("hibernate.format_sql", "false");
        } else {
            // Configuration DÉVELOPPEMENT
            properties.setProperty("jakarta.persistence.jdbc.driver", "org.postgresql.Driver");
            properties.setProperty("jakarta.persistence.jdbc.url", "jdbc:postgresql://localhost:5432/pararx_db");
            properties.setProperty("jakarta.persistence.jdbc.user", "postgres");
            properties.setProperty("jakarta.persistence.jdbc.password", "Eghy@@2002");

            properties.setProperty("hibernate.hbm2ddl.auto", "update");
            properties.setProperty("hibernate.show_sql", "true");
            properties.setProperty("hibernate.format_sql", "true");
        }

        return properties;
    }

    /**
     * Crée les utilisateurs par défaut (Admin et Seller)
     */
    private void createDefaultAdminUser() {
        try {
            // Vérifier si l'admin existe déjà
            Long adminCount = entityManager.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.username = 'admin'", Long.class
            ).getSingleResult();

            // Vérifier si le seller existe déjà
            Long sellerCount = entityManager.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.username = 'seller'", Long.class
            ).getSingleResult();

            // Déterminer les mots de passe selon l'environnement
            String environment = System.getProperty("app.environment", "development");
            String adminPassword = "production".equals(environment) ? "Admin@ParaRx2025#" : "mdp@#129";
            String sellerPassword = "production".equals(environment) ? "Seller@ParaRx2025#" : "mdp@#129";

            // Créer l'admin s'il n'existe pas
            if (adminCount == 0) {
                log.info("Création de l'utilisateur administrateur par défaut...");
                entityManager.getTransaction().begin();

                oussama.pararx.entities.User admin = oussama.pararx.entities.User.builder()
                        .username("admin")
                        .password(SecurityUtil.hashPassword(adminPassword))
                        .firstName("Administrateur")
                        .lastName("ParaRx")
                        .role(oussama.pararx.enums.Role.ADMIN)
                        .isActive(true)
                        .createdBy("system")
                        .build();
                entityManager.persist(admin);
                entityManager.getTransaction().commit();

                log.info("Utilisateur administrateur créé avec succès (username: admin)");
                if ("development".equals(environment)) {
                    log.info("Mot de passe de développement: {}", adminPassword);
                }
            }

            // Créer le seller s'il n'existe pas
            if (sellerCount == 0) {
                log.info("Création de l'utilisateur vendeur par défaut...");
                entityManager.getTransaction().begin();

                oussama.pararx.entities.User seller = oussama.pararx.entities.User.builder()
                        .username("seller")
                        .password(SecurityUtil.hashPassword(sellerPassword))
                        .firstName("Vendeur")
                        .lastName("ParaRx")
                        .role(oussama.pararx.enums.Role.SELLER)
                        .phone("0600000000")
                        .isActive(true)
                        .createdBy("system")
                        .build();
                entityManager.persist(seller);
                entityManager.getTransaction().commit();

                log.info("Utilisateur vendeur créé avec succès (username: seller)");
                if ("development".equals(environment)) {
                    log.info("Mot de passe de développement: {}", sellerPassword);
                }
            }

        } catch (Exception e) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            log.error("Erreur lors de la création des utilisateurs par défaut", e);
        }
    }

    /**
     * Obtient l'EntityManager
     * @return l'EntityManager
     */
    public EntityManager getEntityManager() {
        if (entityManager == null || !entityManager.isOpen()) {
            entityManager = entityManagerFactory.createEntityManager();
        }
        return entityManager;
    }

    /**
     * Teste la connexion à la base de données
     * @return true si la connexion fonctionne
     */
    public boolean testConnection() {
        try {
            entityManager.createQuery("SELECT 1").getSingleResult();
            log.info("Test de connexion à la base de données réussi");
            return true;
        } catch (Exception e) {
            log.error("Test de connexion à la base de données échoué", e);
            return false;
        }
    }

    /**
     * Ferme la connexion à la base de données
     */
    public void closeConnection() {
        try {
            if (entityManager != null && entityManager.isOpen()) {
                entityManager.close();
                log.info("EntityManager fermé");
            }
            if (entityManagerFactory != null && entityManagerFactory.isOpen()) {
                entityManagerFactory.close();
                log.info("EntityManagerFactory fermé");
            }
            log.info("Connexion à la base de données fermée");

        } catch (Exception e) {
            log.error("Erreur lors de la fermeture de la connexion", e);
        }
    }

    /**
     * Redémarre la connexion à la base de données
     */
    public void restart() {
        log.info("Redémarrage de la connexion à la base de données...");
        closeConnection();
        initialize();
    }
}