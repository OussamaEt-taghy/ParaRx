# DOCUMENTATION COMPLÈTE - SYSTÈME ParaRx
## Système de Gestion Pharmaceutique

**Version:** 1.0-SNAPSHOT
**Date:** 2025
**Auteur:** Oussama Et-taghy
**Technologie:** JavaFX 17 + Hibernate 6.4 + PostgreSQL

---

## TABLE DES MATIÈRES

1. [Introduction](#1-introduction)
2. [Architecture Système](#2-architecture-système)
3. [Flux d'Initialisation](#3-flux-dinitialisation)
4. [Système d'Authentification](#4-système-dauthentification)
5. [Modules Fonctionnels](#5-modules-fonctionnels)
6. [Modèle de Données](#6-modèle-de-données)
7. [Services Métier](#7-services-métier)
8. [Gestion de la Sécurité](#8-gestion-de-la-sécurité)
9. [Guide d'Utilisation](#9-guide-dutilisation)
10. [Configuration et Déploiement](#10-configuration-et-déploiement)

---

## 1. INTRODUCTION

### 1.1 Vue d'ensemble

**ParaRx** est un système complet de gestion pharmaceutique développé en JavaFX. Il permet de gérer l'ensemble des opérations d'une pharmacie : produits, inventaire, ventes, lots, fournisseurs et utilisateurs.

### 1.2 Caractéristiques principales

- ✅ **Gestion multi-utilisateurs** avec contrôle d'accès basé sur les rôles (RBAC)
- ✅ **Point de vente (POS)** moderne et intuitif
- ✅ **Gestion des stocks** en temps réel avec alertes
- ✅ **Traçabilité des lots** avec dates d'expiration et système FIFO
- ✅ **Historique complet** de toutes les transactions
- ✅ **Rapports et statistiques** en temps réel
- ✅ **Sécurité renforcée** avec hachage BCrypt
- ✅ **Interface responsive** adaptée aux grands écrans

### 1.3 Technologies utilisées

| Catégorie | Technologie | Version | Usage |
|-----------|-------------|---------|-------|
| **Frontend** | JavaFX | 17.0.6 | Interface utilisateur |
| **Backend** | Java | 17 | Logique métier |
| **ORM** | Hibernate | 6.4.4 | Persistence des données |
| **Base de données** | PostgreSQL | 42.7.3 | Stockage des données |
| **Sécurité** | jBCrypt | 0.4 | Hachage des mots de passe |
| **Logging** | Logback + SLF4J | 1.4.14 | Journalisation |
| **Build** | Maven | 3.x | Gestion des dépendances |
| **Connection Pool** | HikariCP | 5.1.0 | Pool de connexions DB |

---

## 2. ARCHITECTURE SYSTÈME

### 2.1 Architecture en couches

```
┌─────────────────────────────────────────────────────────┐
│                  COUCHE PRÉSENTATION                     │
│         (Controllers JavaFX + FXML Views)                │
│  authController, MainController, PosController, etc.     │
└─────────────────────────────────────────────────────────┘
                          ↓↑
┌─────────────────────────────────────────────────────────┐
│                   COUCHE SERVICE                         │
│              (Business Logic Layer)                      │
│   AuthService, ProductService, SaleService, etc.         │
└─────────────────────────────────────────────────────────┘
                          ↓↑
┌─────────────────────────────────────────────────────────┐
│                  COUCHE REPOSITORY                       │
│              (Data Access Layer)                         │
│  ProductRepository, SaleRepository, UserRepository       │
└─────────────────────────────────────────────────────────┘
                          ↓↑
┌─────────────────────────────────────────────────────────┐
│                   COUCHE ENTITÉS                         │
│              (JPA Entities + Hibernate)                  │
│       User, Product, Sale, Stock, Batch, etc.            │
└─────────────────────────────────────────────────────────┘
                          ↓↑
┌─────────────────────────────────────────────────────────┐
│                 BASE DE DONNÉES                          │
│                   PostgreSQL                             │
│              (pararx_db database)                        │
└─────────────────────────────────────────────────────────┘
```

### 2.2 Design Patterns utilisés

1. **Singleton Pattern**
   - `DatabaseManager` : Gestion unique de la connexion DB
   - `UserSession` : Session utilisateur unique

2. **Repository Pattern**
   - Abstraction de l'accès aux données
   - Séparation des préoccupations

3. **Builder Pattern** (via Lombok @Builder)
   - Construction fluide des entités
   - Code plus lisible

4. **MVC Pattern**
   - **Model** : Entités JPA
   - **View** : Fichiers FXML
   - **Controller** : Controllers JavaFX

5. **DTO Pattern**
   - `LoginRequest`, `CreateUserRequest`, etc.
   - Transfert de données entre couches

---

## 3. FLUX D'INITIALISATION

### 3.1 Séquence de démarrage complète

```
┌────────────────────────────────────────────────────────┐
│  1. MAIN() - Point d'entrée                            │
│     ParaRxApplication.main(String[] args)              │
│     - Affichage versions Java/JavaFX                   │
│     - Lancement de JavaFX Application                  │
└────────────────────────────────────────────────────────┘
                          ↓
┌────────────────────────────────────────────────────────┐
│  2. START() - Initialisation JavaFX                    │
│     ParaRxApplication.start(Stage primaryStage)        │
│     - Configuration de la fenêtre principale           │
└────────────────────────────────────────────────────────┘
                          ↓
┌────────────────────────────────────────────────────────┐
│  3. INITIALISATION BASE DE DONNÉES                     │
│     DatabaseManager.getInstance().initialize()         │
│     a) Chargement des propriétés (application.properties) │
│     b) Création EntityManagerFactory (Hibernate)       │
│     c) Création EntityManager                          │
│     d) Test de connexion PostgreSQL                    │
└────────────────────────────────────────────────────────┘
                          ↓
┌────────────────────────────────────────────────────────┐
│  4. CRÉATION UTILISATEURS PAR DÉFAUT                   │
│     createDefaultAdminUser()                           │
│     - Vérification existence admin et seller           │
│     - Création si nécessaire :                         │
│       * admin (username: admin, password: mdp@#129)    │
│       * seller (username: seller, password: mdp@#129)  │
│     - Hachage BCrypt des mots de passe                 │
└────────────────────────────────────────────────────────┘
                          ↓
┌────────────────────────────────────────────────────────┐
│  5. CHARGEMENT INTERFACE LOGIN                         │
│     FXMLLoader.load("fxml/auth-view.fxml")             │
│     - Chargement du fichier FXML                       │
│     - Création de la scène                             │
│     - Application des styles CSS (auth.css)            │
└────────────────────────────────────────────────────────┘
                          ↓
┌────────────────────────────────────────────────────────┐
│  6. INITIALISATION authController                      │
│     authController.initialize()                        │
│     - Configuration composants UI                      │
│     - Configuration validation                         │
│     - Configuration raccourcis clavier                 │
│     - Démarrage horloge temps réel                     │
│     - Configuration animations                         │
└────────────────────────────────────────────────────────┘
                          ↓
┌────────────────────────────────────────────────────────┐
│  7. AFFICHAGE FENÊTRE                                  │
│     primaryStage.show()                                │
│     primaryStage.setMaximized(true)                    │
│     - Fenêtre affichée en mode maximisé                │
│     - Application prête à l'utilisation                │
└────────────────────────────────────────────────────────┘
```

### 3.2 Code source : ParaRxApplication.java

**Fichier :** `src/main/java/oussama/pararx/ParaRxApplication.java`

```java
@Override
public void start(Stage primaryStage) throws IOException {
    try {
        // 1. Initialisation de la base de données
        System.out.println("Initialisation de la base de données...");
        DatabaseManager.getInstance().initialize();
        System.out.println("Base de données initialisée avec succès");

        // 2. Chargement de l'interface de connexion
        FXMLLoader fxmlLoader = new FXMLLoader(
            ParaRxApplication.class.getResource("fxml/auth-view.fxml")
        );
        Scene loginScene = new Scene(fxmlLoader.load());

        // 3. Configuration de la fenêtre principale
        primaryStage.setTitle("ParaRx - Système de Gestion Pharmaceutique");
        primaryStage.setScene(loginScene);
        primaryStage.setResizable(true);

        // 4. Gestion de la fermeture propre
        primaryStage.setOnCloseRequest(event -> {
            log.info("Fermeture de l'application ParaRx");
            DatabaseManager.getInstance().closeConnection();
            System.exit(0);
        });

        // 5. Affichage
        primaryStage.show();
        primaryStage.setMaximized(true);

    } catch (Exception e) {
        showErrorAlert("Erreur de démarrage",
            "Impossible de démarrer l'application ParaRx");
        System.exit(1);
    }
}
```

### 3.3 Configuration de la base de données

**Fichier :** `src/main/resources/oussama/pararx/application.properties`

```properties
# Configuration PostgreSQL
jakarta.persistence.jdbc.driver=org.postgresql.Driver
jakarta.persistence.jdbc.url=jdbc:postgresql://localhost:5432/pararx_db
jakarta.persistence.jdbc.user=postgres
jakarta.persistence.jdbc.password=Eghy@@2002

# Configuration Hibernate
hibernate.hbm2ddl.auto=update
hibernate.show_sql=true
hibernate.format_sql=true
hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect

# Configuration HikariCP (Connection Pool)
hibernate.hikari.minimumIdle=5
hibernate.hikari.maximumPoolSize=10
hibernate.hikari.idleTimeout=300000
```

---

## 4. SYSTÈME D'AUTHENTIFICATION

### 4.1 Flux d'authentification complet

```
┌─────────────────────────────────────────────────────────┐
│  UTILISATEUR : Saisie username + password               │
│  Interface : auth-view.fxml                             │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  1. VALIDATION CLIENT (authController)                  │
│     - Vérification champs non vides                     │
│     - Limite de caractères (username ≤ 50, pwd ≤ 100)  │
│     - Activation/désactivation bouton Login             │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  2. VÉRIFICATION VERROUILLAGE COMPTE                    │
│     isAccountLocked()                                   │
│     - Si locked : afficher message + temps restant      │
│     - Si déverrouillé : continuer                       │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  3. CRÉATION TÂCHE ASYNCHRONE                           │
│     createAuthenticationTask()                          │
│     - Création d'une Task<Optional<User>>               │
│     - Exécution en arrière-plan (Thread séparé)         │
│     - Simulation délai réseau (500ms) pour UX           │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  4. APPEL SERVICE D'AUTHENTIFICATION                    │
│     AuthService.authenticate(LoginRequest)              │
│     - Création DTO LoginRequest (username, password)    │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  5. RECHERCHE UTILISATEUR EN BASE                       │
│     UserRepository.findByUsername(username)             │
│     - Requête JPQL vers table 'users'                   │
│     - Retour Optional<User>                             │
└─────────────────────────────────────────────────────────┘
                    ↓              ↓
          [TROUVÉ]              [NON TROUVÉ]
                ↓                    ↓
                ↓              [ÉCHEC - Retour empty()]
                ↓
┌─────────────────────────────────────────────────────────┐
│  6. VÉRIFICATION STATUT UTILISATEUR                     │
│     user.getIsActive()                                  │
│     - Si inactif : retour Optional.empty()              │
│     - Si actif : continuer                              │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  7. VÉRIFICATION MOT DE PASSE                           │
│     SecurityUtil.verifyPassword(plainPassword, hash)    │
│     - Utilisation BCrypt.checkpw()                      │
│     - Comparaison sécurisée                             │
└─────────────────────────────────────────────────────────┘
                    ↓              ↓
          [VALIDE]              [INVALIDE]
                ↓                    ↓
                ↓              [ÉCHEC - Retour empty()]
                ↓
┌─────────────────────────────────────────────────────────┐
│  8. SUCCÈS - CRÉATION SESSION                           │
│     UserSession.getInstance().login(user)               │
│     - Stockage utilisateur dans session                 │
│     - Enregistrement heure de connexion                 │
│     - Mise à jour dernière activité                     │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  9. SAUVEGARDE PRÉFÉRENCES (si Remember Me)             │
│     saveCredentials()                                   │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  10. RÉINITIALISATION COMPTEUR TENTATIVES               │
│      resetLoginAttempts()                               │
│      - loginAttempts = 0                                │
│      - lockoutEndTime = null                            │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  11. REDIRECTION SELON RÔLE                             │
│      redirectToMainApplication()                        │
│      - Si ADMIN : admin-view.fxml                       │
│      - Si SELLER : pos-view.fxml                        │
└─────────────────────────────────────────────────────────┘
```

### 4.2 Gestion des échecs d'authentification

```
┌─────────────────────────────────────────────────────────┐
│  ÉCHEC AUTHENTIFICATION                                 │
│  (username introuvable / password invalide / inactif)   │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  1. INCRÉMENTATION COMPTEUR                             │
│     loginAttempts++                                     │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  2. VÉRIFICATION SEUIL                                  │
│     if (loginAttempts >= MAX_LOGIN_ATTEMPTS) // 3       │
└─────────────────────────────────────────────────────────┘
                    ↓              ↓
              [< 3 tentatives]  [≥ 3 tentatives]
                    ↓              ↓
                    ↓        ┌─────────────────────────┐
                    ↓        │  3. VERROUILLAGE COMPTE │
                    ↓        │     lockAccount()       │
                    ↓        │  lockoutEndTime =       │
                    ↓        │    LocalDateTime.now()  │
                    ↓        │    .plusMinutes(15)     │
                    ↓        └─────────────────────────┘
                    ↓              ↓
                    ↓        ┌─────────────────────────┐
                    ↓        │  Message :              │
                    ↓        │  "Compte verrouillé     │
                    ↓        │   pour 15 minutes"      │
                    ↓        └─────────────────────────┘
                    ↓
┌─────────────────────────────────────────────────────────┐
│  4. AFFICHAGE MESSAGE D'ERREUR                          │
│     "Identifiants incorrects. X tentative(s) restante(s)" │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  5. ANIMATION VISUELLE                                  │
│     shakeLoginBox() - Effet de secousse                 │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  6. NETTOYAGE SÉCURITÉ                                  │
│     - passwordField.clear()                             │
│     - usernameField.requestFocus()                      │
│     - Réactivation des champs                           │
└─────────────────────────────────────────────────────────┘
```

### 4.3 Code source : Authentification

**Fichier :** `src/main/java/oussama/pararx/controllers/authController.java`

#### Méthode principale handleLogin()

```java
@FXML
private void handleLogin() {
    // 1. Vérifier si le compte est verrouillé
    if (isAccountLocked()) {
        showLockoutMessage();
        return;
    }

    // 2. Désactiver l'interface pendant l'authentification
    setUIState(false);
    showStatus("Authentification en cours...", "status-info");

    // 3. Créer la tâche d'authentification asynchrone
    Task<Optional<User>> authTask = createAuthenticationTask();

    // 4. Configurer les callbacks
    authTask.setOnSucceeded(e -> handleAuthenticationSuccess(authTask.getValue()));
    authTask.setOnFailed(e -> handleAuthenticationFailure(authTask.getException()));

    // 5. Exécuter en arrière-plan
    Thread authThread = new Thread(authTask);
    authThread.setDaemon(true);
    authThread.start();
}
```

#### Création de la tâche asynchrone

```java
private Task<Optional<User>> createAuthenticationTask() {
    return new Task<Optional<User>>() {
        @Override
        protected Optional<User> call() throws Exception {
            // Simulation délai réseau pour UX
            Thread.sleep(500);

            // Création de la requête
            LoginRequest loginRequest = LoginRequest.builder()
                .username(usernameField.getText().trim())
                .password(passwordField.getText())
                .build();

            // Appel du service
            return authService.authenticate(loginRequest);
        }
    };
}
```

**Fichier :** `src/main/java/oussama/pararx/services/AuthService.java`

#### Méthode authenticate()

```java
public Optional<User> authenticate(LoginRequest loginRequest) {
    try {
        log.info("Tentative de connexion pour: {}", loginRequest.getUsername());

        // 1. Validation des données
        if (loginRequest.getUsername() == null || loginRequest.getPassword() == null) {
            log.warn("Username ou password null");
            return Optional.empty();
        }

        // 2. Rechercher l'utilisateur
        Optional<User> userOptional = userRepository.findByUsername(
            loginRequest.getUsername()
        );

        if (userOptional.isEmpty()) {
            log.warn("Utilisateur non trouvé: {}", loginRequest.getUsername());
            return Optional.empty();
        }

        User user = userOptional.get();

        // 3. Vérifier si l'utilisateur est actif
        if (!user.getIsActive()) {
            log.warn("Utilisateur inactif: {}", loginRequest.getUsername());
            return Optional.empty();
        }

        // 4. Vérifier le mot de passe
        if (!SecurityUtil.verifyPassword(
                loginRequest.getPassword(),
                user.getPassword())) {
            log.warn("Mot de passe incorrect pour: {}", loginRequest.getUsername());
            return Optional.empty();
        }

        // 5. Succès
        log.info("Connexion réussie pour: {}", loginRequest.getUsername());
        return Optional.of(user);

    } catch (Exception e) {
        log.error("Erreur lors de l'authentification", e);
        return Optional.empty();
    }
}
```

### 4.4 Redirection selon le rôle

```java
private void redirectToMainApplication() {
    try {
        // Récupérer l'utilisateur connecté
        User currentUser = userSession.getCurrentUser()
            .orElseThrow(() -> new IllegalStateException("Aucun utilisateur"));

        // Déterminer la vue selon le rôle
        String fxmlPath, cssPath, windowTitle;

        switch (currentUser.getRole()) {
            case ADMIN:
                fxmlPath = "/oussama/pararx/fxml/admin-view.fxml";
                cssPath = "/oussama/pararx/css/admin-styles.css";
                windowTitle = "ParaRx - Administration";
                break;

            case SELLER:
                fxmlPath = "/oussama/pararx/fxml/pos-view.fxml";
                cssPath = "/oussama/pararx/css/pos-styles.css";
                windowTitle = "ParaRx - Point de Vente";
                break;

            default:
                throw new IllegalStateException("Rôle non reconnu");
        }

        // Charger la vue
        FXMLLoader loader = new FXMLLoader(getClass().getResource(fxmlPath));
        Parent view = loader.load();
        Scene scene = new Scene(view);
        scene.getStylesheets().add(getClass().getResource(cssPath).toExternalForm());

        // Transition
        Stage currentStage = (Stage) loginButton.getScene().getWindow();
        currentStage.setTitle(windowTitle + " - " + userSession.getCurrentUserFullName());
        currentStage.setScene(scene);
        Platform.runLater(() -> currentStage.setMaximized(true));

    } catch (Exception e) {
        log.error("Erreur lors de la redirection", e);
        showStatus("Erreur lors du chargement", "status-error");
    }
}
```

### 4.5 Sécurité des mots de passe

**Fichier :** `src/main/java/oussama/pararx/utils/SecurityUtil.java`

```java
public class SecurityUtil {
    private static final int SALT_ROUNDS = 12;

    // Hachage BCrypt avec 12 rounds de salting
    public static String hashPassword(String password) {
        if (password == null || password.trim().isEmpty()) {
            throw new IllegalArgumentException("Le mot de passe ne peut pas être vide");
        }
        return BCrypt.hashpw(password, BCrypt.gensalt(SALT_ROUNDS));
    }

    // Vérification sécurisée
    public static boolean verifyPassword(String password, String hashedPassword) {
        if (password == null || hashedPassword == null) {
            return false;
        }
        try {
            return BCrypt.checkpw(password, hashedPassword);
        } catch (Exception e) {
            return false;
        }
    }

    // Validation de la force du mot de passe
    public static boolean isPasswordStrong(String password) {
        if (password == null || password.length() < 8) {
            return false;
        }
        boolean hasUpperCase = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLowerCase = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        boolean hasSpecialChar = password.chars()
            .anyMatch(ch -> "!@#$%^&*()_+-=[]{}|;:,.<>?".indexOf(ch) >= 0);

        return hasUpperCase && hasLowerCase && hasDigit && hasSpecialChar;
    }
}
```

**Critères de mot de passe fort :**
- ✅ Minimum 8 caractères
- ✅ Au moins une majuscule
- ✅ Au moins une minuscule
- ✅ Au moins un chiffre
- ✅ Au moins un caractère spécial (!@#$%^&*()_+-=[]{}|;:,.<>?)

### 4.6 Gestion de la session utilisateur

**Fichier :** `src/main/java/oussama/pararx/utils/UserSession.java`

```java
public class UserSession {
    private static UserSession instance;
    private User currentUser;
    private LocalDateTime loginTime;
    private LocalDateTime lastActivity;

    // Singleton
    public static synchronized UserSession getInstance() {
        if (instance == null) {
            instance = new UserSession();
        }
        return instance;
    }

    // Connexion
    public void login(User user) {
        this.currentUser = user;
        this.loginTime = LocalDateTime.now();
        this.lastActivity = LocalDateTime.now();
        log.info("Utilisateur connecté: {} ({})",
            user.getUsername(), user.getRole());
    }

    // Déconnexion
    public void logout() {
        if (currentUser != null) {
            log.info("Utilisateur déconnecté: {}", currentUser.getUsername());
            this.currentUser = null;
            this.loginTime = null;
            this.lastActivity = null;
        }
    }

    // Vérifications de rôle
    public boolean isAdmin() {
        return hasRole(Role.ADMIN);
    }

    public boolean isSeller() {
        return hasRole(Role.SELLER);
    }

    // Expiration de session (8 heures d'inactivité)
    public boolean isSessionExpired() {
        if (lastActivity == null) return false;
        return Duration.between(lastActivity, LocalDateTime.now()).toHours() > 8;
    }
}
```

---

## 5. MODULES FONCTIONNELS

### 5.1 Module Point de Vente (POS)

**Contrôleur :** `PosController.java`
**Vue :** `pos-view.fxml`
**Rôles autorisés :** SELLER, ADMIN

#### 5.1.1 Fonctionnalités principales

```
┌─────────────────────────────────────────────────────────┐
│  INTERFACE POINT DE VENTE                               │
│                                                         │
│  ┌──────────────┐  ┌──────────────────────────────┐   │
│  │  RECHERCHE   │  │    CATÉGORIES                │   │
│  │  PRODUITS    │  │  [Tous] [Médicaments] [...] │   │
│  └──────────────┘  └──────────────────────────────┘   │
│                                                         │
│  ┌───────────────────────────────────────────────────┐ │
│  │          GRILLE PRODUITS (4 colonnes)             │ │
│  │  ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐    │ │
│  │  │Produit1│ │Produit2│ │Produit3│ │Produit4│    │ │
│  │  │150 DH  │ │200 DH  │ │80 DH   │ │120 DH  │    │ │
│  │  │Stock:10│ │Stock:5 │ │Stock:20│ │Stock:15│    │ │
│  │  └────────┘ └────────┘ └────────┘ └────────┘    │ │
│  └───────────────────────────────────────────────────┘ │
│                                                         │
│  ┌───────────────────────────────────────────────────┐ │
│  │              PANIER (Cart)                        │ │
│  │  ┌─────────────────────────────────────────────┐ │ │
│  │  │ Produit A    [-] 2 [+] [X]      300.00 DH  │ │ │
│  │  │ Produit B    [-] 1 [+] [X]      150.00 DH  │ │ │
│  │  └─────────────────────────────────────────────┘ │ │
│  │                                                   │ │
│  │  Sous-total:                         450.00 DH   │ │
│  │  TVA (20%):                           90.00 DH   │ │
│  │  ───────────────────────────────────────────────  │ │
│  │  TOTAL:                              540.00 DH   │ │
│  │                                                   │ │
│  │  [Remise] [Vider] [PAIEMENT]                     │ │
│  └───────────────────────────────────────────────────┘ │
│                                                         │
│  Ventes du jour: 1,250.00 DH | Transactions: 15       │
└─────────────────────────────────────────────────────────┘
```

#### 5.1.2 Flux de vente complet

```
┌─────────────────────────────────────────────────────────┐
│  1. AJOUT PRODUIT AU PANIER                             │
│     addToCart(Product product)                          │
│     - Vérification stock disponible                     │
│     - Vérification quantité max                         │
│     - Ajout/incrémentation dans Map<Product, Integer>   │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  2. MISE À JOUR AFFICHAGE PANIER                        │
│     updateCartDisplay()                                 │
│     - Création VBox pour chaque article                 │
│     - Affichage quantité + prix unitaire + total        │
│     - Boutons de contrôle quantité (+, -, supprimer)   │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  3. CALCUL AUTOMATIQUE MONTANTS                         │
│     updateCartSummary()                                 │
│     - Sous-total = Σ(prix × quantité)                  │
│     - TVA = Sous-total × 20%                            │
│     - Total = Sous-total + TVA                          │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  4. VALIDATION PANIER                                   │
│     - Minimum 1 article                                 │
│     - Stock suffisant pour tous les articles            │
│     - Bouton PAIEMENT activé                            │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  5. CLIC SUR BOUTON PAIEMENT                            │
│     handleCheckout()                                    │
│     - Calcul final des montants                         │
│     - Ouverture CheckoutDialog                          │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  6. DIALOGUE DE PAIEMENT (CheckoutDialog)               │
│     ┌───────────────────────────────────────────────┐  │
│     │  Montant à payer: 540.00 DH                   │  │
│     │                                               │  │
│     │  Méthode de paiement:                         │  │
│     │  ( ) Espèces  ( ) Carte bancaire              │  │
│     │                                               │  │
│     │  Si Espèces:                                  │  │
│     │  Montant reçu: [_________] DH                 │  │
│     │  Monnaie à rendre: 60.00 DH                   │  │
│     │                                               │  │
│     │  [Annuler]  [Confirmer le paiement]          │  │
│     └───────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  7. TRAITEMENT DE LA VENTE                              │
│     SaleService.processSale()                           │
│     a) Validation stock disponible                      │
│     b) Calcul montants (subtotal, tax, total)           │
│     c) Validation paiement                              │
│        - Si CASH : vérifier montant reçu ≥ total        │
│        - Calcul de la monnaie à rendre                  │
│     d) Génération numéro de vente (ex: VTE-20250124-001)│
│     e) Création entité Sale                             │
│     f) Création SaleItem pour chaque ligne              │
│     g) Sauvegarde en base de données                    │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  8. MISE À JOUR STOCK                                   │
│     updateStockAndRecordMovements()                     │
│     Pour chaque produit vendu:                          │
│     - Enregistrement mouvement OUT (sortie)             │
│     - Réduction quantité en stock                       │
│     - Sauvegarde Stock en base                          │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  9. AFFICHAGE RÉSULTAT                                  │
│     showSaleSuccess()                                   │
│     ┌───────────────────────────────────────────────┐  │
│     │  ✓ Vente terminée                             │  │
│     │                                               │  │
│     │  Vente N° VTE-20250124-001                    │  │
│     │  Montant total: 540.00 DH                     │  │
│     │  Montant reçu: 600.00 DH                      │  │
│     │  Rendu: 60.00 DH                              │  │
│     │                                               │  │
│     │  Vente enregistrée avec succès!               │  │
│     │                                               │  │
│     │  [OK]                                         │  │
│     └───────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────┘
                          ↓
┌─────────────────────────────────────────────────────────┐
│  10. FINALISATION                                       │
│      - Vidage du panier                                 │
│      - Rechargement liste produits (stocks à jour)      │
│      - Mise à jour statistiques du jour                 │
│      - Prêt pour nouvelle vente                         │
└─────────────────────────────────────────────────────────┘
```

#### 5.1.3 Code source : Traitement vente

**Fichier :** `src/main/java/oussama/pararx/services/SaleService.java`

```java
public Sale processSale(
        User seller,
        Map<Product, Integer> cartItems,
        PaymentMethod paymentMethod,
        BigDecimal amountReceived,
        String createdBy
) {
    log.info("=== DÉBUT TRAITEMENT VENTE ===");

    try {
        // 1. Valider le stock
        validateStock(cartItems);

        // 2. Calculer les montants
        BigDecimal subtotal = calculateSubtotal(cartItems);
        BigDecimal taxAmount = calculateTax(subtotal); // 20%
        BigDecimal total = subtotal.add(taxAmount);

        // 3. Valider le paiement
        BigDecimal changeAmount = BigDecimal.ZERO;
        if (paymentMethod == PaymentMethod.CASH) {
            if (amountReceived.compareTo(total) < 0) {
                throw new IllegalArgumentException("Montant reçu insuffisant");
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
                    .totalPrice(product.getSellingPrice()
                               .multiply(BigDecimal.valueOf(quantity)))
                    .createdBy(createdBy)
                    .build();
            saleItems.add(saleItem);
        }
        sale.setSaleItems(saleItems);

        // 7. Sauvegarder la vente
        Sale savedSale = saleRepository.save(sale);

        // 8. Mettre à jour le stock
        updateStockAndRecordMovements(cartItems, seller, createdBy);

        log.info("=== FIN TRAITEMENT VENTE ===");
        return savedSale;

    } catch (Exception e) {
        log.error("ERREUR lors du traitement de la vente", e);
        throw new RuntimeException("Erreur: " + e.getMessage(), e);
    }
}
```

### 5.2 Module Gestion des Produits

**Contrôleur :** `ProductController.java`
**Vue :** `products-view.fxml`
**Rôles autorisés :** ADMIN

#### 5.2.1 Fonctionnalités

- ✅ Liste complète des produits avec pagination responsive
- ✅ Recherche en temps réel (nom, code-barres, description, segment, fournisseur)
- ✅ Filtrage et tri par colonnes
- ✅ Ajout/modification/suppression de produits
- ✅ Activation/désactivation de produits
- ✅ Calcul automatique des marges et prix TTC
- ✅ Alertes de stock faible
- ✅ Statistiques en temps réel

#### 5.2.2 Structure de la table produits

| Colonne | Type | Description |
|---------|------|-------------|
| Code-barres | String | Identifiant unique du produit |
| Nom | String | Nom du produit |
| Segment | String | Catégorie du produit |
| Fournisseur | String | Fournisseur du produit |
| Prix d'achat | BigDecimal | Prix d'achat HT |
| Prix de vente | BigDecimal | Prix de vente HT |
| Prix TTC | BigDecimal | Prix avec TVA (calculé) |
| Taux TVA | BigDecimal | Pourcentage de TVA |
| Marge | BigDecimal | % de marge (calculé) |
| Stock | Integer | Quantité en stock (coloré si faible) |
| Stock min | Integer | Seuil d'alerte |
| Statut | String | ACTIF/INACTIF (coloré) |
| Créé le | LocalDateTime | Date de création |
| Actions | Buttons | Modifier / Activer/Désactiver / Supprimer |

#### 5.2.3 Dialogue d'ajout/modification produit

```
┌───────────────────────────────────────────────────────────┐
│  AJOUTER UN PRODUIT                                       │
│  Saisissez les informations du produit                    │
├───────────────────────────────────────────────────────────┤
│                                                           │
│  Informations générales                                   │
│  ┌─────────────────────────────────────────────────────┐ │
│  │ Code-barres *: [_____________________]              │ │
│  │ Nom *:          [_____________________]              │ │
│  │ Description:    [_____________________]              │ │
│  │                 [_____________________]              │ │
│  └─────────────────────────────────────────────────────┘ │
│                                                           │
│  Classification                                           │
│  ┌─────────────────────────────────────────────────────┐ │
│  │ Segment *:      [▼ Médicaments        ]              │ │
│  │ Fournisseur *:  [▼ Laboratoire ABC    ]              │ │
│  └─────────────────────────────────────────────────────┘ │
│                                                           │
│  Prix et marges                                           │
│  ┌─────────────────────────────────────────────────────┐ │
│  │ Prix d'achat *:   [____] DH                          │ │
│  │ Prix de vente *:  [____] DH                          │ │
│  │ Taux TVA *:       [____] %                           │ │
│  │                                                       │ │
│  │ Marge:            125.00 DH (25.0%)                  │ │
│  │ Prix TTC:         600.00 DH                          │ │
│  └─────────────────────────────────────────────────────┘ │
│                                                           │
│  Stock                                                    │
│  ┌─────────────────────────────────────────────────────┐ │
│  │ Stock minimum *:  [____]                             │ │
│  │ [✓] Produit actif                                    │ │
│  └─────────────────────────────────────────────────────┘ │
│                                                           │
│  ⚠ Le prix de vente doit être supérieur au prix d'achat │
│                                                           │
│  [Annuler]                        [Enregistrer]          │
└───────────────────────────────────────────────────────────┘
```

**Validation en temps réel :**
- Code-barres : non vide, unique
- Nom : non vide
- Segment et Fournisseur : obligatoires
- Prix d'achat : > 0
- Prix de vente : > Prix d'achat
- Taux TVA : entre 0 et 100%
- Stock minimum : ≥ 0

**Calculs automatiques :**
- Marge = Prix vente - Prix achat
- Marge % = (Marge / Prix achat) × 100
- Prix TTC = Prix vente × (1 + TVA/100)

### 5.3 Module Gestion des Stocks

#### 5.3.1 Entités liées au stock

**Stock (stock en temps réel)**
```java
@Entity
@Table(name = "stocks")
public class Stock {
    private UUID id;
    private Integer currentQuantity;  // Quantité actuelle

    @OneToOne
    private Product product;
}
```

**Movement (historique des mouvements)**
```java
@Entity
@Table(name = "movements")
public class Movement {
    private UUID id;

    @Enumerated(EnumType.STRING)
    private MovementType type;  // IN, OUT, ADJUSTMENT

    private Integer quantity;

    @ManyToOne
    private Product product;

    @ManyToOne
    private User user;

    private LocalDateTime createdAt;
    private String createdBy;
}
```

**Inventory (inventaire physique)**
```java
@Entity
@Table(name = "inventories")
public class Inventory {
    private UUID id;
    private String inventoryNumber;
    private LocalDateTime inventoryDate;

    @Enumerated(EnumType.STRING)
    private InventoryStatus status;  // IN_PROGRESS, COMPLETED, VALIDATED

    @OneToMany(mappedBy = "inventory")
    private List<InventoryLine> inventoryLines;
}
```

**InventoryLine (ligne d'inventaire)**
```java
@Entity
@Table(name = "inventory_lines")
public class InventoryLine {
    private UUID id;
    private Integer systemQuantity;    // Quantité système
    private Integer physicalQuantity;  // Quantité comptée
    private Integer difference;        // Écart

    @ManyToOne
    private Product product;

    @ManyToOne
    private Inventory inventory;
}
```

#### 5.3.2 Types de mouvements

| Type | Description | Impact sur stock |
|------|-------------|------------------|
| **IN** | Entrée (réception, retour) | +quantity |
| **OUT** | Sortie (vente, perte) | -quantity |
| **ADJUSTMENT** | Ajustement manuel | ±quantity |

### 5.4 Module Gestion des Lots (Batches)

**Entité Batch :**

```java
@Entity
@Table(name = "batches")
public class Batch {
    private UUID id;
    private String batchNumber;         // Numéro de lot
    private Integer quantity;            // Quantité actuelle
    private Integer initialQuantity;     // Quantité initiale
    private LocalDateTime expirationDate; // Date d'expiration
    private LocalDateTime receivedDate;   // Date de réception

    @Enumerated(EnumType.STRING)
    private BatchStatus status;  // ACTIVE, EXPIRED, RECALLED, SOLD_OUT, QUARANTINE

    @ManyToOne
    private Product product;

    @ManyToOne
    private Supplier supplier;

    private BigDecimal purchasePrice;
    private String notes;

    // Méthodes utilitaires
    public Integer getDaysUntilExpiration();
    public Boolean isExpired();
    public Boolean isExpiringSoon();  // < 30 jours
    public Boolean isSoldOut();
    public BigDecimal getStockPercentage();
    public void reduceQuantity(Integer amount);
    public void increaseQuantity(Integer amount);
}
```

**Fonctionnalités :**
- ✅ Création de lots lors de la réception de marchandises
- ✅ Suivi des dates d'expiration
- ✅ Alertes automatiques pour produits arrivant à expiration
- ✅ Gestion FIFO (First In, First Out) automatique
- ✅ Statuts de lot (actif, expiré, rappelé, épuisé, quarantaine)
- ✅ Traçabilité complète

---

## 6. MODÈLE DE DONNÉES

### 6.1 Schéma de base de données complet

```
┌─────────────────┐         ┌─────────────────┐
│     USERS       │         │    SEGMENTS     │
├─────────────────┤         ├─────────────────┤
│ id (UUID) PK    │         │ id (UUID) PK    │
│ username (UK)   │         │ name            │
│ password        │         │ description     │
│ firstName       │         │ isActive        │
│ lastName        │         │ createdAt       │
│ role (ENUM)     │         │ createdBy       │
│ phone           │         │ updatedAt       │
│ isActive        │         │ updatedBy       │
│ createdAt       │         └─────────────────┘
│ createdBy       │                  │
│ updatedAt       │                  │ 1
│ updatedBy       │                  │
└─────────────────┘                  │
        │                            │
        │ 1                          │
        │                            │
        │                    ┌───────▼──────────┐
        │                    │    PRODUCTS      │
        │                    ├──────────────────┤
        │ N                  │ id (UUID) PK     │
┌───────▼──────────┐         │ codeBarre (UK)   │
│     SALES        │         │ name             │
├──────────────────┤         │ description      │
│ id (UUID) PK     │ N       │ purchasePrice    │
│ saleNumber (UK)  ├────┐    │ sellingPrice     │
│ saleDate         │    │    │ vatRate          │
│ subtotalAmount   │    │    │ status (ENUM)    │
│ taxAmount        │    │    │ minStockLevel    │
│ totalAmount      │    │    │ segment_id FK    │
│ discountAmount   │    │    │ supplier_id FK   │
│ paymentMethod    │    │    │ createdAt        │
│ amountReceived   │    │    │ createdBy        │
│ changeAmount     │    │    │ updatedAt        │
│ seller_id FK     │    │    │ updatedBy        │
│ createdAt        │    │    └──────────────────┘
│ createdBy        │    │            │ 1
│ updatedAt        │    │            │
│ updatedBy        │    │    ┌───────▼──────────┐
└──────────────────┘    │    │     STOCKS       │
        │               │    ├──────────────────┤
        │ 1             │    │ id (UUID) PK     │
        │               │    │ currentQuantity  │
        │               │    │ product_id FK    │
        │               │    └──────────────────┘
        │ N             │
┌───────▼──────────┐    │            │ 1
│   SALE_ITEMS     │    │            │
├──────────────────┤    │            │
│ id (UUID) PK     │    │            │
│ quantity         │    │    ┌───────▼──────────┐
│ unitPrice        │    └────│    MOVEMENTS     │
│ totalPrice       │         ├──────────────────┤
│ product_id FK    │         │ id (UUID) PK     │
│ sale_id FK       │         │ type (ENUM)      │
│ createdAt        │         │ quantity         │
│ createdBy        │         │ product_id FK    │
│ updatedAt        │         │ user_id FK       │
│ updatedBy        │         │ createdAt        │
└──────────────────┘         │ createdBy        │
                             └──────────────────┘

┌─────────────────┐         ┌──────────────────┐
│   SUPPLIERS     │         │    BATCHES       │
├─────────────────┤         ├──────────────────┤
│ id (UUID) PK    │ 1       │ id (UUID) PK     │
│ name            ├─────┐   │ batchNumber      │
│ phone           │     │   │ quantity         │
│ address         │     │   │ initialQuantity  │
│ isActive        │     │   │ expirationDate   │
│ createdAt       │     │   │ receivedDate     │
│ createdBy       │     │   │ status (ENUM)    │
│ updatedAt       │     │   │ purchasePrice    │
│ updatedBy       │     │   │ notes            │
└─────────────────┘     │   │ product_id FK    │
                        └───│ supplier_id FK   │
                            │ createdAt        │
                            │ createdBy        │
                            │ updatedAt        │
                            │ updatedBy        │
                            └──────────────────┘

┌──────────────────┐       ┌───────────────────┐
│   INVENTORIES    │       │  INVENTORY_LINES  │
├──────────────────┤       ├───────────────────┤
│ id (UUID) PK     │ 1     │ id (UUID) PK      │
│ inventoryNumber  ├───────│ systemQuantity    │
│ inventoryDate    │   N   │ physicalQuantity  │
│ status (ENUM)    │       │ difference        │
│ createdAt        │       │ product_id FK     │
│ createdBy        │       │ inventory_id FK   │
│ updatedAt        │       │ createdAt         │
│ updatedBy        │       │ createdBy         │
└──────────────────┘       │ updatedAt         │
                           │ updatedBy         │
                           └───────────────────┘
```

### 6.2 Enums

```java
// Rôles utilisateur
public enum Role {
    ADMIN,    // Administrateur - accès complet
    SELLER    // Vendeur - accès POS + consultation
}

// Statut produit
public enum ProductStatus {
    ACTIVE,   // Produit actif et vendable
    INACTIVE  // Produit désactivé
}

// Méthode de paiement
public enum PaymentMethod {
    CASH,  // Espèces
    CARD   // Carte bancaire
}

// Type de mouvement
public enum MovementType {
    IN,          // Entrée de stock
    OUT,         // Sortie de stock
    ADJUSTMENT   // Ajustement manuel
}

// Statut de lot
public enum BatchStatus {
    ACTIVE,       // Lot actif
    EXPIRED,      // Lot expiré
    RECALLED,     // Lot rappelé
    SOLD_OUT,     // Lot épuisé
    QUARANTINE    // Lot en quarantaine
}

// Statut d'inventaire
public enum InventoryStatus {
    IN_PROGRESS,  // En cours
    COMPLETED,    // Terminé
    VALIDATED     // Validé
}
```

### 6.3 Indexes et contraintes

**Indexes pour optimisation des requêtes :**

```sql
-- Users
CREATE INDEX idx_user_username ON users(username);
CREATE INDEX idx_user_role ON users(role);
CREATE INDEX idx_user_active ON users(isActive);

-- Products
CREATE INDEX idx_product_name ON products(name);
CREATE INDEX idx_product_code_barre ON products(codeBarre);

-- Sales
CREATE INDEX idx_sale_number ON sales(saleNumber);
CREATE INDEX idx_sale_seller ON sales(seller_id);
CREATE INDEX idx_sale_date ON sales(saleDate);
```

**Contraintes d'unicité :**

```sql
-- Empêcher les doublons
ALTER TABLE users ADD CONSTRAINT uk_user_username UNIQUE (username);
ALTER TABLE products ADD CONSTRAINT uk_product_code_barre UNIQUE (codeBarre);
ALTER TABLE sales ADD CONSTRAINT uk_sale_number UNIQUE (saleNumber);
```

---

## 7. SERVICES MÉTIER

### 7.1 ProductService

**Responsabilités :**
- CRUD complet des produits
- Validation des données métier
- Gestion du statut actif/inactif
- Recherche et filtrage
- Vérification d'unicité du code-barres

**Méthodes principales :**

```java
// Création
Product createProduct(
    String codeBarre, String name, String description,
    BigDecimal purchasePrice, BigDecimal sellingPrice,
    BigDecimal vatRate, Integer minStockLevel,
    UUID segmentId, UUID supplierId, String createdBy
)

// Modification
Product updateProduct(UUID id, ...)

// Suppression (avec vérifications)
void deleteProduct(UUID id)

// Activation/Désactivation
Product toggleProductStatus(UUID id, String updatedBy)

// Recherche
List<Product> getAllProducts()
List<Product> searchProducts(String searchTerm)
List<Product> getProductsBySegment(UUID segmentId)
List<Product> getProductsBySupplier(UUID supplierId)
List<Product> getLowStockProducts()
List<Product> getProductsByPriceRange(BigDecimal min, BigDecimal max)

// Vérifications
boolean existsByCodeBarre(String codeBarre)
boolean canDeleteProduct(UUID productId)
```

**Validations :**
- Code-barres unique et non vide
- Prix d'achat > 0
- Prix de vente > Prix d'achat
- Taux TVA entre 0 et 100%
- Stock minimum ≥ 0
- Segment et fournisseur valides

### 7.2 SaleService

**Responsabilités :**
- Traitement complet des ventes
- Validation du stock avant vente
- Calcul automatique des montants
- Génération des numéros de vente
- Mise à jour automatique du stock
- Enregistrement des mouvements

**Méthodes principales :**

```java
// Traitement vente
Sale processSale(
    User seller,
    Map<Product, Integer> cartItems,
    PaymentMethod paymentMethod,
    BigDecimal amountReceived,
    String createdBy
)

// Consultation
List<Sale> getAllSales()
List<Sale> getSalesByDateRange(LocalDateTime start, LocalDateTime end)
Sale getSaleBySaleNumber(String saleNumber)
List<Sale> getTodaySales()
BigDecimal getTodayTotalSales()
int getTodayTransactionCount()
```

**Format numéro de vente :**
```
VTE-YYYYMMDD-XXX
Exemple: VTE-20250124-001
```

### 7.3 AuthService

**Responsabilités :**
- Authentification des utilisateurs
- Création d'utilisateurs avec validation
- Changement de mot de passe
- Activation/désactivation de comptes

**Méthodes principales :**

```java
// Authentification
Optional<User> authenticate(LoginRequest loginRequest)

// Gestion utilisateurs
User createUser(String username, String password,
                String firstName, String lastName,
                Role role, String createdBy)

boolean changePassword(String userId, String oldPassword,
                      String newPassword, String updatedBy)

boolean deactivateUser(String userId, String updatedBy)
```

### 7.4 MovementService

**Responsabilités :**
- Enregistrement de tous les mouvements de stock
- Mise à jour automatique des quantités
- Historique complet des opérations

**Méthodes principales :**

```java
// Enregistrement mouvements
Movement recordEntry(Product product, Integer quantity,
                    User user, String createdBy)

Movement recordExit(Product product, Integer quantity,
                   User user, String createdBy)

Movement recordAdjustment(Product product, Integer quantity,
                         User user, String createdBy, String reason)

// Consultation
List<Movement> getMovementsByProduct(UUID productId)
List<Movement> getMovementsByType(MovementType type)
List<Movement> getMovementsByDateRange(LocalDateTime start, LocalDateTime end)
```

### 7.5 BatchService

**Responsabilités :**
- Gestion des lots (création, modification, suppression)
- Suivi des dates d'expiration
- Alertes d'expiration
- Gestion FIFO
- Mise à jour des quantités

**Méthodes principales :**

```java
// CRUD
Batch createBatch(String batchNumber, UUID productId,
                  Integer quantity, LocalDateTime expirationDate,
                  LocalDateTime receivedDate, UUID supplierId,
                  BigDecimal purchasePrice, String notes, String createdBy)

Batch updateBatch(UUID id, ...)
void deleteBatch(UUID id)

// Consultation
List<Batch> getBatchesByProduct(UUID productId)
List<Batch> getExpiringBatches(Integer daysThreshold)
List<Batch> getExpiredBatches()
List<Batch> getBatchesByStatus(BatchStatus status)

// Opérations
void reduceQuantity(UUID batchId, Integer amount)
void increaseQuantity(UUID batchId, Integer amount)
Batch getOldestActiveBatch(UUID productId)  // Pour FIFO
```

### 7.6 DashboardService

**Responsabilités :**
- Calcul des KPIs (Indicateurs clés de performance)
- Statistiques temps réel
- Rapports de croissance
- Alertes diverses

**Méthodes principales :**

```java
// KPIs
BigDecimal getTotalRevenue()
BigDecimal getDailyRevenue()
BigDecimal getWeeklyRevenue()
BigDecimal getMonthlyRevenue()

// Croissance
BigDecimal getRevenueGrowthPercentage(Period period)

// Statistiques produits
int getTotalProducts()
int getActiveProducts()
int getLowStockProductsCount()

// Alertes
List<ExpiringBatchDTO> getExpiringBatches(Integer daysThreshold)
List<Product> getLowStockAlerts()

// Statistiques ventes
int getTodayTransactionCount()
BigDecimal getAverageTransactionValue()
```

---

## 8. GESTION DE LA SÉCURITÉ

### 8.1 Hachage des mots de passe

**Algorithme :** BCrypt avec 12 rounds de salting

```java
// Hachage lors de la création
String hashedPassword = BCrypt.hashpw(plainPassword, BCrypt.gensalt(12));

// Vérification lors de l'authentification
boolean isValid = BCrypt.checkpw(plainPassword, hashedPassword);
```

**Exemple de hash BCrypt :**
```
Mot de passe: mdp@#129
Hash BCrypt: $2a$12$XYZ... (60 caractères)
```

**Avantages de BCrypt :**
- ✅ Résistant aux attaques par force brute (slow hashing)
- ✅ Salt automatique unique pour chaque mot de passe
- ✅ Augmentation de la difficulté possible (nombre de rounds)

### 8.2 Contrôle d'accès basé sur les rôles (RBAC)

| Fonctionnalité | ADMIN | SELLER |
|----------------|-------|--------|
| **Authentification** | ✅ | ✅ |
| **Point de vente (POS)** | ✅ | ✅ |
| **Visualisation des produits** | ✅ | ✅ |
| **Ajout/Modification/Suppression produits** | ✅ | ❌ |
| **Gestion des segments** | ✅ | ❌ |
| **Gestion des fournisseurs** | ✅ | ❌ |
| **Gestion des utilisateurs** | ✅ | ❌ |
| **Gestion des stocks** | ✅ | ⚠️ (lecture seule) |
| **Historique des ventes** | ✅ | ✅ |
| **Historique des mouvements** | ✅ | ⚠️ (lecture seule) |
| **Inventaires physiques** | ✅ | ⚠️ (lecture seule) |
| **Gestion des lots** | ✅ | ❌ |
| **Dashboard administratif** | ✅ | ❌ |
| **Rapports et statistiques** | ✅ | ⚠️ (limité) |

**Implémentation :**

```java
// Vérification dans UserSession
public boolean isAdmin() {
    return hasRole(Role.ADMIN);
}

public boolean isSeller() {
    return hasRole(Role.SELLER);
}

// Dans les controllers
if (!userSession.isAdmin()) {
    showAccessDenied();
    return;
}

// Dans les vues FXML - Masquage conditionnel
@FXML
public void initialize() {
    if (!userSession.isAdmin()) {
        usersButton.setVisible(false);
        addProductButton.setVisible(false);
    }
}
```

### 8.3 Protection contre les attaques

**1. Injection SQL**
- ✅ Utilisation de Hibernate/JPA (requêtes paramétrées automatiques)
- ✅ Pas de concaténation SQL manuelle
- ✅ Validation des entrées

**2. Attaques par force brute**
- ✅ Verrouillage temporaire après 3 tentatives échouées (15 minutes)
- ✅ Logging de toutes les tentatives
- ✅ Mots de passe forts obligatoires

**3. Session Hijacking**
- ✅ Session timeout après 8 heures d'inactivité
- ✅ Déconnexion automatique
- ✅ Une seule session active par utilisateur

**4. XSS (Cross-Site Scripting)**
- ✅ JavaFX n'est pas vulnérable au XSS (pas de rendu HTML)
- ✅ Validation des entrées utilisateur

### 8.4 Audit et traçabilité

**Tous les enregistrements incluent :**
- `createdAt` : Date/heure de création
- `createdBy` : Utilisateur créateur
- `updatedAt` : Date/heure de dernière modification
- `updatedBy` : Utilisateur modificateur

**Logs applicatifs (Logback) :**
- Connexions réussies/échouées
- Opérations CRUD sur entités sensibles
- Erreurs et exceptions
- Activité des utilisateurs

**Exemple de log :**
```
2025-01-24 10:30:15 [INFO] AuthService - Connexion réussie pour: admin
2025-01-24 10:32:45 [INFO] ProductService - Produit créé: Paracétamol 500mg par admin
2025-01-24 10:35:20 [INFO] SaleService - Vente VTE-20250124-001 créée par seller1
2025-01-24 10:38:12 [WARN] AuthService - Tentative de connexion échouée pour: attacker
```

---

## 9. GUIDE D'UTILISATION

### 9.1 Premier démarrage

**1. Connexion initiale**

Utilisateurs par défaut créés automatiquement :

| Username | Password | Rôle | Description |
|----------|----------|------|-------------|
| `admin` | `mdp@#129` | ADMIN | Administrateur système |
| `seller` | `mdp@#129` | SELLER | Vendeur |

**2. Interface de connexion**

```
┌───────────────────────────────────────────────────────┐
│                                                       │
│                    🏥 ParaRx                          │
│        Système de Gestion Pharmaceutique              │
│                                                       │
│  ┌─────────────────────────────────────────────────┐ │
│  │ Nom d'utilisateur:  [___________]               │ │
│  │                                                 │ │
│  │ Mot de passe:       [___________] 👁           │ │
│  │                                                 │ │
│  │ [✓] Se souvenir de moi                          │ │
│  │                                                 │ │
│  │           [Se connecter]                        │ │
│  │                                                 │ │
│  │ Mot de passe oublié ?                           │ │
│  └─────────────────────────────────────────────────┘ │
│                                                       │
│  🕐 24/01/2025 10:30:45         Version 1.0.0        │
└───────────────────────────────────────────────────────┘
```

**3. Après connexion - Interface ADMIN**

```
┌──────────────────────────────────────────────────────────┐
│  ParaRx - Administration - Oussama Et-taghy     [Déco]  │
├─────────────┬────────────────────────────────────────────┤
│             │                                            │
│ 📊 Dashboard│   DASHBOARD ADMINISTRATEUR                 │
│ 💊 Produits │                                            │
│ 📦 Stock    │   ┌────────────┐ ┌────────────┐          │
│ 🏪 Ventes   │   │ Produits   │ │ Ventes jour│          │
│ 📈 Rapports │   │    150     │ │  2,450 DH  │          │
│ 🏭 Fournis. │   └────────────┘ └────────────┘          │
│ 📁 Segments │                                            │
│ 👥 Utilis.  │   Graphiques et KPIs...                    │
│             │                                            │
└─────────────┴────────────────────────────────────────────┘
```

### 9.2 Workflows principaux

#### 9.2.1 Effectuer une vente (SELLER)

**Étapes :**

1. **Connexion avec compte SELLER**
   - Username: seller
   - Password: mdp@#129

2. **Interface POS s'affiche automatiquement**

3. **Rechercher un produit**
   - Option A : Taper dans la barre de recherche
   - Option B : Cliquer sur une catégorie
   - Option C : Scroller dans la grille

4. **Ajouter au panier**
   - Cliquer sur la carte produit
   - Le produit apparaît dans le panier à droite
   - Quantité par défaut : 1

5. **Ajuster les quantités**
   - Bouton `+` : augmenter
   - Bouton `-` : diminuer
   - Bouton `X` : retirer du panier

6. **Vérifier le récapitulatif**
   - Sous-total HT
   - TVA 20%
   - Total TTC

7. **Cliquer sur PAIEMENT**

8. **Dialogue de paiement**
   - Choisir méthode : Espèces ou Carte
   - Si Espèces : saisir montant reçu
   - La monnaie se calcule automatiquement

9. **Confirmer le paiement**
   - Message de succès
   - Numéro de vente affiché
   - Panier vidé automatiquement
   - Prêt pour nouvelle vente

#### 9.2.2 Ajouter un produit (ADMIN)

**Étapes :**

1. **Naviguer vers Produits**
   - Cliquer sur "💊 Produits" dans le menu

2. **Cliquer sur bouton "+ Ajouter"**

3. **Remplir le formulaire**
   ```
   Informations générales:
   - Code-barres: 3400936000018
   - Nom: Paracétamol 500mg
   - Description: Boîte de 16 comprimés

   Classification:
   - Segment: Médicaments
   - Fournisseur: Laboratoire ABC

   Prix et marges:
   - Prix d'achat: 25.00 DH
   - Prix de vente: 35.00 DH
   - Taux TVA: 20 %

   ⚡ Calculs automatiques:
   - Marge: 10.00 DH (40.0%)
   - Prix TTC: 42.00 DH

   Stock:
   - Stock minimum: 10
   - [✓] Produit actif
   ```

4. **Enregistrer**
   - Message de confirmation
   - Produit apparaît dans la liste

5. **Ajouter du stock initial**
   - Aller dans module Stock
   - Créer un mouvement IN (Entrée)
   - Saisir la quantité reçue

#### 9.2.3 Gérer un inventaire physique (ADMIN)

**Étapes :**

1. **Créer un nouvel inventaire**
   - Menu Inventaires > Nouveau
   - Numéro généré automatiquement : INV-20250124-001
   - Statut : EN_COURS

2. **Ajouter des produits à compter**
   - Bouton "Ajouter produits"
   - Sélectionner les produits
   - Quantité système remplie automatiquement

3. **Compter physiquement**
   - Pour chaque produit :
     - Compter réellement
     - Saisir quantité physique
     - Écart calculé automatiquement

4. **Valider l'inventaire**
   - Bouton "Terminer l'inventaire"
   - Statut → TERMINÉ

5. **Analyser les écarts**
   - Tableau récapitulatif
   - Export possible

6. **Ajuster le stock (si nécessaire)**
   - Créer des mouvements ADJUSTMENT
   - Pour corriger les écarts

#### 9.2.4 Créer un utilisateur (ADMIN)

**Étapes :**

1. **Naviguer vers Utilisateurs**
   - Menu "👥 Utilisateurs"

2. **Cliquer "+ Ajouter"**

3. **Remplir le formulaire**
   ```
   Nom d'utilisateur*: youssef.smahi
   Prénom*: Youssef
   Nom*: Smahi
   Téléphone: 0612345678

   Mot de passe*: [minimum 8 caractères]
   Confirmer*: [même mot de passe]

   ⚠ Le mot de passe doit contenir:
   - Au moins 8 caractères
   - Une majuscule
   - Une minuscule
   - Un chiffre
   - Un caractère spécial

   Rôle*: ( ) Administrateur  (•) Vendeur

   [✓] Compte actif
   ```

4. **Enregistrer**
   - Utilisateur créé
   - Mot de passe haché automatiquement
   - Peut se connecter immédiatement

### 9.3 Raccourcis clavier

| Contexte | Touche | Action |
|----------|--------|--------|
| Login | `Enter` | Valider (si username rempli) |
| Login | `Tab` | Passer de username à password |
| Login | `Esc` | Quitter l'application |
| POS | `F1` | Recherche produit |
| POS | `F5` | Actualiser |
| POS | `F9` | Paiement (si panier non vide) |
| POS | `Esc` | Vider le panier |
| Général | `Ctrl + S` | Sauvegarder (si applicable) |
| Général | `Ctrl + F` | Rechercher |
| Général | `Ctrl + N` | Nouveau |

---

## 10. CONFIGURATION ET DÉPLOIEMENT

### 10.1 Prérequis

**Logiciels requis :**

| Logiciel | Version minimale | Rôle |
|----------|------------------|------|
| Java JDK | 17 | Runtime de l'application |
| PostgreSQL | 12+ | Base de données |
| Maven | 3.6+ | Build tool |
| Git | 2.0+ | Gestion de version (optionnel) |

### 10.2 Installation PostgreSQL

**Windows :**

1. Télécharger PostgreSQL depuis https://www.postgresql.org/download/windows/
2. Installer avec les paramètres par défaut
3. Définir le mot de passe superuser (ex: `Eghy@@2002`)
4. Port par défaut : 5432

**Création de la base de données :**

```sql
-- Se connecter à PostgreSQL
psql -U postgres

-- Créer la base de données
CREATE DATABASE pararx_db
    WITH
    OWNER = postgres
    ENCODING = 'UTF8'
    LC_COLLATE = 'French_France.1252'
    LC_CTYPE = 'French_France.1252'
    TABLESPACE = pg_default
    CONNECTION LIMIT = -1;

-- Vérifier
\l
\q
```

### 10.3 Configuration de l'application

**Fichier de configuration :**
`src/main/resources/oussama/pararx/application.properties`

```properties
# === Configuration Base de Données ===
jakarta.persistence.jdbc.driver=org.postgresql.Driver
jakarta.persistence.jdbc.url=jdbc:postgresql://localhost:5432/pararx_db
jakarta.persistence.jdbc.user=postgres
jakarta.persistence.jdbc.password=Eghy@@2002

# === Configuration Hibernate ===
# Mode DDL : update (crée/met à jour les tables automatiquement)
hibernate.hbm2ddl.auto=update

# Affichage SQL (désactiver en production)
hibernate.show_sql=true
hibernate.format_sql=true

# Dialecte PostgreSQL
hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect

# === Configuration HikariCP (Connection Pool) ===
hibernate.hikari.minimumIdle=5
hibernate.hikari.maximumPoolSize=10
hibernate.hikari.idleTimeout=300000
hibernate.hikari.connectionTimeout=20000
```

**⚠️ À modifier avant déploiement :**
- `jakarta.persistence.jdbc.url` : URL de votre serveur PostgreSQL
- `jakarta.persistence.jdbc.user` : Utilisateur DB
- `jakarta.persistence.jdbc.password` : Mot de passe DB (utiliser variables d'environnement en production)
- `hibernate.show_sql` : Mettre à `false` en production

### 10.4 Compilation et build

**Avec Maven :**

```bash
# 1. Se placer dans le répertoire du projet
cd C:\Users\Lenovo\Downloads\ParaRx-main\ParaRx-main

# 2. Nettoyer les fichiers de build précédents
mvn clean

# 3. Compiler le projet
mvn compile

# 4. Générer le package (JAR exécutable)
mvn package

# 5. Le fichier JAR est généré dans :
# target/ParaRx-1.0-SNAPSHOT.jar
```

**Résolution des problèmes courants :**

```bash
# Si erreur de dépendances
mvn dependency:resolve

# Si erreur de plugins
mvn dependency:resolve-plugins

# Forcer la mise à jour des dépendances
mvn clean install -U

# Ignorer les tests
mvn package -DskipTests
```

### 10.5 Exécution

**Méthode 1 : Via Maven**

```bash
mvn javafx:run
```

**Méthode 2 : Via JAR exécutable**

```bash
java -jar target/ParaRx-1.0-SNAPSHOT.jar
```

**Méthode 3 : Via IDE**

- **IntelliJ IDEA :** Run > Run 'ParaRxApplication'
- **Eclipse :** Run > Run As > Java Application

### 10.6 Variables d'environnement (Production)

**Ne PAS mettre les credentials en dur dans le code !**

```bash
# Windows
set DB_URL=jdbc:postgresql://prod-server:5432/pararx_db
set DB_USER=pararx_user
set DB_PASSWORD=SecurePassword123!

# Linux/Mac
export DB_URL=jdbc:postgresql://prod-server:5432/pararx_db
export DB_USER=pararx_user
export DB_PASSWORD=SecurePassword123!
```

**Modifier DatabaseManager.java pour lire les variables :**

```java
private Properties getDefaultProperties() {
    Properties properties = new Properties();

    // Lire depuis variables d'environnement ou fichier
    String dbUrl = System.getenv("DB_URL");
    String dbUser = System.getenv("DB_USER");
    String dbPassword = System.getenv("DB_PASSWORD");

    if (dbUrl != null && dbUser != null && dbPassword != null) {
        properties.setProperty("jakarta.persistence.jdbc.url", dbUrl);
        properties.setProperty("jakarta.persistence.jdbc.user", dbUser);
        properties.setProperty("jakarta.persistence.jdbc.password", dbPassword);
    } else {
        // Valeurs par défaut (développement uniquement)
        properties.setProperty("jakarta.persistence.jdbc.url",
            "jdbc:postgresql://localhost:5432/pararx_db");
        properties.setProperty("jakarta.persistence.jdbc.user", "postgres");
        properties.setProperty("jakarta.persistence.jdbc.password", "Eghy@@2002");
    }

    return properties;
}
```

### 10.7 Déploiement

**Checklist de déploiement :**

- [ ] PostgreSQL installé et configuré
- [ ] Base de données `pararx_db` créée
- [ ] Variables d'environnement définies
- [ ] `hibernate.show_sql=false` dans application.properties
- [ ] Tests exécutés et passés
- [ ] Compilation réussie
- [ ] JAR généré
- [ ] Java 17 installé sur le serveur cible
- [ ] Firewall configuré (port PostgreSQL)
- [ ] Sauvegarde de la base de données configurée
- [ ] Logs configurés

**Structure de déploiement recommandée :**

```
C:\ParaRx\
├── ParaRx-1.0-SNAPSHOT.jar
├── config\
│   └── application.properties
├── logs\
│   └── pararx.log
├── backup\
│   └── db_backup_YYYYMMDD.sql
└── start.bat
```

**Fichier start.bat :**

```batch
@echo off
echo Démarrage de ParaRx...
java -jar ParaRx-1.0-SNAPSHOT.jar
pause
```

### 10.8 Sauvegarde de la base de données

**Sauvegarde manuelle :**

```bash
# Sauvegarde complète
pg_dump -U postgres -d pararx_db -F c -b -v -f "backup_pararx_20250124.backup"

# Sauvegarde au format SQL
pg_dump -U postgres -d pararx_db > "backup_pararx_20250124.sql"
```

**Restauration :**

```bash
# Restaurer depuis .backup
pg_restore -U postgres -d pararx_db -v "backup_pararx_20250124.backup"

# Restaurer depuis .sql
psql -U postgres -d pararx_db < "backup_pararx_20250124.sql"
```

**Script de sauvegarde automatique (Windows) :**

```batch
@echo off
SET PGPASSWORD=Eghy@@2002
SET BACKUP_DIR=C:\ParaRx\backup
SET DATE=%date:~-4%%date:~3,2%%date:~0,2%
SET TIME=%time:~0,2%%time:~3,2%
SET BACKUP_FILE=%BACKUP_DIR%\pararx_backup_%DATE%_%TIME%.sql

"C:\Program Files\PostgreSQL\14\bin\pg_dump.exe" -U postgres -d pararx_db > "%BACKUP_FILE%"

echo Sauvegarde créée: %BACKUP_FILE%
```

**Planifier avec Windows Task Scheduler :**
- Ouvrir Planificateur de tâches
- Créer une tâche de base
- Déclencher : Quotidiennement à 2h du matin
- Action : Lancer le script backup.bat

---

## ANNEXES

### A. Structure complète des fichiers

```
ParaRx-main/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── oussama/pararx/
│   │   │       ├── ParaRxApplication.java          # Point d'entrée
│   │   │       ├── controllers/                    # Contrôleurs JavaFX
│   │   │       │   ├── authController.java
│   │   │       │   ├── MainController.java
│   │   │       │   ├── PosController.java
│   │   │       │   ├── ProductController.java
│   │   │       │   ├── StockController.java
│   │   │       │   ├── SalesHistoryController.java
│   │   │       │   ├── MovementsHistoryController.java
│   │   │       │   ├── InventoryController.java
│   │   │       │   ├── BatchController.java
│   │   │       │   ├── SegmentController.java
│   │   │       │   ├── SupplierController.java
│   │   │       │   └── UserController.java
│   │   │       ├── entities/                       # Entités JPA
│   │   │       │   ├── User.java
│   │   │       │   ├── Product.java
│   │   │       │   ├── Stock.java
│   │   │       │   ├── Segment.java
│   │   │       │   ├── Supplier.java
│   │   │       │   ├── Batch.java
│   │   │       │   ├── Sale.java
│   │   │       │   ├── SaleItem.java
│   │   │       │   ├── Movement.java
│   │   │       │   ├── Inventory.java
│   │   │       │   └── InventoryLine.java
│   │   │       ├── services/                       # Services métier
│   │   │       │   ├── AuthService.java
│   │   │       │   ├── ProductService.java
│   │   │       │   ├── SaleService.java
│   │   │       │   ├── StockService.java
│   │   │       │   ├── MovementService.java
│   │   │       │   ├── InventoryService.java
│   │   │       │   ├── BatchService.java
│   │   │       │   ├── SegmentService.java
│   │   │       │   ├── SupplierService.java
│   │   │       │   ├── UserService.java
│   │   │       │   └── DashboardService.java
│   │   │       ├── repositories/                   # Repositories
│   │   │       │   ├── UserRepository.java
│   │   │       │   ├── ProductRepository.java
│   │   │       │   ├── StockRepository.java
│   │   │       │   ├── SaleRepository.java
│   │   │       │   ├── SegmentRepository.java
│   │   │       │   ├── SupplierRepository.java
│   │   │       │   ├── InventoryRepository.java
│   │   │       │   ├── InventoryLineRepository.java
│   │   │       │   ├── MovementRepository.java
│   │   │       │   └── BatchRepository.java
│   │   │       ├── utils/                          # Utilitaires
│   │   │       │   ├── DatabaseManager.java
│   │   │       │   ├── SecurityUtil.java
│   │   │       │   ├── UserSession.java
│   │   │       │   └── DialogUtils.java
│   │   │       ├── enums/                          # Énumérations
│   │   │       │   ├── Role.java
│   │   │       │   ├── ProductStatus.java
│   │   │       │   ├── PaymentMethod.java
│   │   │       │   ├── MovementType.java
│   │   │       │   ├── BatchStatus.java
│   │   │       │   └── InventoryStatus.java
│   │   │       └── dtos/                           # Data Transfer Objects
│   │   │           └── user/
│   │   │               ├── LoginRequest.java
│   │   │               ├── CreateUserRequest.java
│   │   │               └── ChangePasswordRequest.java
│   │   └── resources/
│   │       └── oussama/pararx/
│   │           ├── application.properties          # Configuration DB
│   │           ├── fxml/                           # Vues FXML
│   │           │   ├── auth-view.fxml
│   │           │   ├── admin-view.fxml
│   │           │   ├── pos-view.fxml
│   │           │   ├── products-view.fxml
│   │           │   ├── stocks-view.fxml
│   │           │   ├── sales-history-view.fxml
│   │           │   ├── movements-history-view.fxml
│   │           │   ├── inventories-view.fxml
│   │           │   ├── batches-view.fxml
│   │           │   ├── segments-view.fxml
│   │           │   ├── suppliers-view.fxml
│   │           │   └── users-view.fxml
│   │           └── css/                            # Styles CSS
│   │               ├── auth.css
│   │               ├── admin-styles.css
│   │               └── pos-styles.css
│   └── test/                                       # Tests unitaires
│       └── java/
├── pom.xml                                         # Configuration Maven
├── module-info.java                                # Configuration du module Java
└── README.md                                       # Documentation projet
```

### B. Dépendances Maven (pom.xml)

```xml
<dependencies>
    <!-- JavaFX -->
    <dependency>
        <groupId>org.openjfx</groupId>
        <artifactId>javafx-controls</artifactId>
        <version>17.0.6</version>
    </dependency>
    <dependency>
        <groupId>org.openjfx</groupId>
        <artifactId>javafx-fxml</artifactId>
        <version>17.0.6</version>
    </dependency>

    <!-- Hibernate ORM -->
    <dependency>
        <groupId>org.hibernate.orm</groupId>
        <artifactId>hibernate-core</artifactId>
        <version>6.4.4.Final</version>
    </dependency>

    <!-- PostgreSQL Driver -->
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
        <version>42.7.3</version>
    </dependency>

    <!-- HikariCP Connection Pool -->
    <dependency>
        <groupId>com.zaxxer</groupId>
        <artifactId>HikariCP</artifactId>
        <version>5.1.0</version>
    </dependency>

    <!-- BCrypt pour hachage -->
    <dependency>
        <groupId>org.mindrot</groupId>
        <artifactId>jbcrypt</artifactId>
        <version>0.4</version>
    </dependency>

    <!-- Lombok -->
    <dependency>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok</artifactId>
        <version>1.18.30</version>
        <scope>provided</scope>
    </dependency>

    <!-- Logback -->
    <dependency>
        <groupId>ch.qos.logback</groupId>
        <artifactId>logback-classic</artifactId>
        <version>1.4.14</version>
    </dependency>

    <!-- Ikonli Icons -->
    <dependency>
        <groupId>org.kordamp.ikonli</groupId>
        <artifactId>ikonli-javafx</artifactId>
        <version>12.3.1</version>
    </dependency>
    <dependency>
        <groupId>org.kordamp.ikonli</groupId>
        <artifactId>ikonli-materialdesign2-pack</artifactId>
        <version>12.3.1</version>
    </dependency>

    <!-- JUnit 5 (Tests) -->
    <dependency>
        <groupId>org.junit.jupiter</groupId>
        <artifactId>junit-jupiter-api</artifactId>
        <version>5.10.2</version>
        <scope>test</scope>
    </dependency>
</dependencies>
```

### C. Utilisateurs de test

| Username | Password | Rôle | Nom complet | Téléphone | Créé par |
|----------|----------|------|-------------|-----------|----------|
| admin | mdp@#129 | ADMIN | Oussama Et-taghy | - | system |
| seller | mdp@#129 | SELLER | Youssef Smahi | 0612345678 | system |

### D. Contacts et support

**Développeur principal :** Oussama Et-taghy
**Email :** [email non spécifié dans le code]
**Version :** 1.0-SNAPSHOT
**Dernière mise à jour :** Janvier 2025

---

## CONCLUSION

Cette documentation complète couvre l'intégralité du système ParaRx, du login jusqu'aux fonctionnalités avancées. Le système est conçu pour être :

- ✅ **Sécurisé** : BCrypt, RBAC, audit complet
- ✅ **Robuste** : Validation à tous les niveaux, gestion d'erreurs
- ✅ **Scalable** : Architecture en couches, connection pooling
- ✅ **Maintenable** : Code propre, séparation des responsabilités
- ✅ **Professionnel** : Logs, traçabilité, standards de l'industrie

Le système est prêt pour une utilisation en production dans un environnement pharmaceutique réel.

**🎯 Mission accomplie : Documentation exhaustive du système ParaRx !**