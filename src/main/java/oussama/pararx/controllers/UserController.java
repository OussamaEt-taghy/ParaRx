package oussama.pararx.controllers;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;
import lombok.extern.slf4j.Slf4j;
import org.kordamp.ikonli.javafx.FontIcon;
import oussama.pararx.dtos.user.CreateUserRequest;
import oussama.pararx.dtos.user.UpdateUserRequest;
import oussama.pararx.entities.User;
import oussama.pararx.enums.Role;
import oussama.pararx.services.UserService;
import oussama.pararx.utils.DialogUtils;
import oussama.pararx.utils.UserSession;

import java.net.URL;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

@Slf4j
public class UserController implements Initializable {

    // ===== FXML Components =====
    @FXML private TextField searchField;
    @FXML private Button addButton;

    // Stat Cards Labels
    @FXML private Label totalUsersLabel;
    @FXML private Label activeUsersLabel;
    @FXML private Label adminsLabel;
    @FXML private Label sellersLabel;

    @FXML private TableView<User> usersTable;
    @FXML private TableColumn<User, String> usernameColumn;
    @FXML private TableColumn<User, String> firstNameColumn;
    @FXML private TableColumn<User, String> lastNameColumn;
    @FXML private TableColumn<User, String> roleColumn;
    @FXML private TableColumn<User, String> phoneColumn;
    @FXML private TableColumn<User, String> statusColumn;
    @FXML private TableColumn<User, String> createdAtColumn;
    @FXML private TableColumn<User, Void> actionsColumn;

    // Footer Labels
    @FXML private Label totalLabel;
    @FXML private Label filteredLabel;
    @FXML private Label statusLabel;

    @FXML private Button prevButton;
    @FXML private Button nextButton;
    @FXML private HBox pageButtonsContainer;
    @FXML private HBox paginationBox;

    // ===== Services & Data =====
    private final UserService userService;
    private final UserSession userSession;

    // Two-list pattern to avoid perturbation
    private ObservableList<User> users;
    private ObservableList<User> allUsers;

    // ===== Pagination =====
    private int rowsPerPage = 10;
    private static final int MAX_PAGE_BUTTONS = 5;
    private int currentPage = 0;
    private int totalPages = 0;

    // ===== Formatters =====
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public UserController() {
        this.userService = new UserService();
        this.userSession = UserSession.getInstance();
    }

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        log.info("=== Initialisation de la page Utilisateurs ===");
        users = FXCollections.observableArrayList();
        allUsers = FXCollections.observableArrayList();

        setupTableColumns();
        setupSearchFilter();
        setupPagination();

        // Load data after UI is fully rendered
        PauseTransition pause = new PauseTransition(Duration.millis(100));
        pause.setOnFinished(event -> loadUsers());
        pause.play();
    }

    /**
     * Configuration des colonnes du TableView
     */
    private void setupTableColumns() {
        // Colonne Nom d'utilisateur
        usernameColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(cellData.getValue().getUsername())
        );

        // Colonne Prénom
        firstNameColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(cellData.getValue().getFirstName())
        );

        // Colonne Nom
        lastNameColumn.setCellValueFactory(cellData ->
            new SimpleStringProperty(cellData.getValue().getLastName())
        );

        // Colonne Rôle
        roleColumn.setCellValueFactory(cellData -> {
            Role role = cellData.getValue().getRole();
            String roleText = role == Role.ADMIN ? "Administrateur" : "Vendeur";
            return new SimpleStringProperty(roleText);
        });

        // Style pour la colonne rôle
        roleColumn.setCellFactory(column -> new TableCell<User, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    getStyleClass().removeAll("role-admin", "role-seller");
                } else {
                    setText(item);
                    getStyleClass().removeAll("role-admin", "role-seller");
                    getStyleClass().add(item.equals("Administrateur") ? "role-admin" : "role-seller");
                }
            }
        });

        // Colonne Téléphone
        phoneColumn.setCellValueFactory(cellData -> {
            String phone = cellData.getValue().getPhone();
            return new SimpleStringProperty(phone != null ? phone : "-");
        });

        // Colonne État
        statusColumn.setCellValueFactory(cellData -> {
            boolean isActive = cellData.getValue().getIsActive();
            return new SimpleStringProperty(isActive ? "Actif" : "Inactif");
        });

        // Style pour la colonne état
        statusColumn.setCellFactory(column -> new TableCell<User, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    getStyleClass().removeAll("status-active", "status-inactive");
                } else {
                    setText(item);
                    getStyleClass().removeAll("status-active", "status-inactive");
                    getStyleClass().add(item.equals("Actif") ? "status-active" : "status-inactive");
                }
            }
        });

        // Colonne Date Création
        createdAtColumn.setCellValueFactory(cellData -> {
            String date = cellData.getValue().getCreatedAt() != null
                ? cellData.getValue().getCreatedAt().format(DATE_FORMATTER)
                : "-";
            return new SimpleStringProperty(date);
        });

        // Colonne Actions
        actionsColumn.setCellFactory(param -> new TableCell<>() {
            private final Button editButton = createActionButton("mdi2p-pencil", "#0077B6", "Modifier");
            private final Button toggleButton = createActionButton("mdi2p-power", "#F59E0B", "Activer/Désactiver");
            private final Button resetPasswordButton = createActionButton("mdi2k-key-variant", "#6366F1", "Réinitialiser mot de passe");
            private final HBox actionBox = new HBox(6, editButton, toggleButton, resetPasswordButton);

            {
                actionBox.setAlignment(Pos.CENTER);

                editButton.setOnAction(event -> {
                    User user = getTableView().getItems().get(getIndex());
                    handleEditUser(user);
                });

                toggleButton.setOnAction(event -> {
                    User user = getTableView().getItems().get(getIndex());
                    handleToggleUserStatus(user);
                });

                resetPasswordButton.setOnAction(event -> {
                    User user = getTableView().getItems().get(getIndex());
                    handleResetPassword(user);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    User user = getTableView().getItems().get(getIndex());
                    // Mettre à jour l'icône du bouton toggle selon le statut
                    FontIcon toggleIcon = (FontIcon) toggleButton.getGraphic();
                    if (user.getIsActive()) {
                        toggleIcon.setIconLiteral("mdi2p-pause");
                        toggleIcon.setIconColor(javafx.scene.paint.Paint.valueOf("#F59E0B"));
                        toggleButton.setTooltip(new Tooltip("Désactiver"));
                    } else {
                        toggleIcon.setIconLiteral("mdi2p-play");
                        toggleIcon.setIconColor(javafx.scene.paint.Paint.valueOf("#10B981"));
                        toggleButton.setTooltip(new Tooltip("Activer"));
                    }
                    setGraphic(actionBox);
                }
            }
        });
    }

    /**
     * Crée un bouton d'action stylisé
     */
    private Button createActionButton(String iconLiteral, String iconColor, String tooltip) {
        Button button = new Button();
        FontIcon icon = new FontIcon(iconLiteral);
        icon.setIconSize(16);
        icon.setIconColor(javafx.scene.paint.Paint.valueOf(iconColor));
        button.setGraphic(icon);
        button.setTooltip(new Tooltip(tooltip));
        button.getStyleClass().add("action-button");
        return button;
    }

    /**
     * Configuration du filtre de recherche en temps réel
     */
    private void setupSearchFilter() {
        searchField.textProperty().addListener((observable, oldValue, newValue) -> {
            filterUsers(newValue);
        });
    }

    /**
     * Filtre les utilisateurs selon le texte de recherche
     */
    private void filterUsers(String searchText) {
        if (searchText == null || searchText.trim().isEmpty()) {
            users.setAll(allUsers);
        } else {
            String lowerCaseFilter = searchText.toLowerCase();
            ObservableList<User> filteredList = FXCollections.observableArrayList();

            for (User user : allUsers) {
                // Recherche dans le nom d'utilisateur
                if (user.getUsername().toLowerCase().contains(lowerCaseFilter)) {
                    filteredList.add(user);
                    continue;
                }

                // Recherche dans le prénom
                if (user.getFirstName().toLowerCase().contains(lowerCaseFilter)) {
                    filteredList.add(user);
                    continue;
                }

                // Recherche dans le nom
                if (user.getLastName().toLowerCase().contains(lowerCaseFilter)) {
                    filteredList.add(user);
                    continue;
                }

                // Recherche dans le téléphone
                if (user.getPhone() != null && user.getPhone().toLowerCase().contains(lowerCaseFilter)) {
                    filteredList.add(user);
                }
            }

            users.setAll(filteredList);
        }

        updatePagination();
        updateStats();
    }

    /**
     * Configuration de la pagination
     */
    private void setupPagination() {
        currentPage = 0;
        updatePaginationButtons();
    }

    /**
     * Met à jour les boutons de pagination
     */
    private void updatePaginationButtons() {
        totalPages = (int) Math.ceil((double) users.size() / rowsPerPage);
        if (totalPages == 0) totalPages = 1;

        pageButtonsContainer.getChildren().clear();

        int startPage = Math.max(0, currentPage - MAX_PAGE_BUTTONS / 2);
        int endPage = Math.min(totalPages, startPage + MAX_PAGE_BUTTONS);

        if (endPage - startPage < MAX_PAGE_BUTTONS) {
            startPage = Math.max(0, endPage - MAX_PAGE_BUTTONS);
        }

        for (int i = startPage; i < endPage; i++) {
            final int pageIndex = i;
            Button pageButton = new Button(String.valueOf(i + 1));
            pageButton.getStyleClass().add("pagination-page-button");

            if (i == currentPage) {
                pageButton.getStyleClass().add("active");
            }

            pageButton.setOnAction(e -> goToPage(pageIndex));
            pageButtonsContainer.getChildren().add(pageButton);
        }

        prevButton.setDisable(currentPage == 0);
        nextButton.setDisable(currentPage >= totalPages - 1);

        updateTableData();
    }

    /**
     * Met à jour les données affichées dans la table
     */
    private void updateTableData() {
        int fromIndex = currentPage * rowsPerPage;
        int toIndex = Math.min(fromIndex + rowsPerPage, users.size());

        if (users.isEmpty()) {
            usersTable.setItems(FXCollections.observableArrayList());
        } else {
            ObservableList<User> pageData = FXCollections.observableArrayList();
            for (int i = fromIndex; i < toIndex; i++) {
                pageData.add(users.get(i));
            }
            usersTable.setItems(pageData);
        }
    }

    /**
     * Aller à une page spécifique
     */
    private void goToPage(int pageIndex) {
        if (pageIndex >= 0 && pageIndex < totalPages) {
            currentPage = pageIndex;
            updatePaginationButtons();
        }
    }

    /**
     * Met à jour la pagination après un changement de données
     */
    private void updatePagination() {
        currentPage = 0;
        updatePaginationButtons();
    }

    /**
     * Met à jour la pagination sans changer la page actuelle
     */
    private void refreshPagination() {
        int newTotalPages = (int) Math.ceil((double) users.size() / rowsPerPage);
        if (newTotalPages == 0) newTotalPages = 1;

        if (currentPage >= newTotalPages) {
            currentPage = Math.max(0, newTotalPages - 1);
        }

        updatePaginationButtons();
    }

    /**
     * Handler pour le bouton Previous
     */
    @FXML
    private void handlePreviousPage() {
        if (currentPage > 0) {
            goToPage(currentPage - 1);
        }
    }

    /**
     * Handler pour le bouton Next
     */
    @FXML
    private void handleNextPage() {
        if (currentPage < totalPages - 1) {
            goToPage(currentPage + 1);
        }
    }

    /**
     * Charge les utilisateurs depuis la base de données
     */
    private void loadUsers() {
        try {
            statusLabel.setText("Chargement...");
            List<User> userList = userService.getAllUsers();

            Platform.runLater(() -> {
                allUsers.setAll(userList);
                users.setAll(userList);
                updatePagination();
                updateStats();
                statusLabel.setText("Données chargées");
            });

            log.info("Utilisateurs chargés: {}", userList.size());
        } catch (Exception e) {
            log.error("Erreur lors du chargement des utilisateurs", e);
            Platform.runLater(() -> {
                DialogUtils.showError("Erreur de chargement", "Impossible de charger les utilisateurs: " + e.getMessage());
                statusLabel.setText("Erreur de chargement");
            });
        }
    }

    /**
     * Met à jour les statistiques
     */
    private void updateStats() {
        int total = users.size();
        long activeCount = users.stream().filter(User::getIsActive).count();
        long adminCount = users.stream().filter(u -> u.getRole() == Role.ADMIN).count();
        long sellerCount = users.stream().filter(u -> u.getRole() == Role.SELLER).count();

        // Mettre à jour les cartes de statistiques
        totalUsersLabel.setText(String.valueOf(total));
        activeUsersLabel.setText(String.valueOf(activeCount));
        adminsLabel.setText(String.valueOf(adminCount));
        sellersLabel.setText(String.valueOf(sellerCount));

        // Mettre à jour les labels du footer
        totalLabel.setText(String.format("Total: %d utilisateur%s", total, total > 1 ? "s" : ""));
        filteredLabel.setText(String.format("Affichés: %d", usersTable.getItems().size()));
    }

    /**
     * Gère l'ajout d'un nouvel utilisateur
     */
    @FXML
    private void handleAddUser() {
        log.info("Ouverture du dialogue d'ajout d'utilisateur");
        createUserDialog(null);
    }

    /**
     * Gère la modification d'un utilisateur
     */
    private void handleEditUser(User user) {
        log.info("Ouverture du dialogue d'édition pour: {}", user.getUsername());
        createUserDialog(user);
    }

    /**
     * Crée et affiche le dialogue utilisateur (ajout ou édition)
     */
    private void createUserDialog(User userToEdit) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/user-dialog.fxml"));
            VBox dialogContent = loader.load();

            // Récupérer le contrôleur
            UserDialogController dialogController = loader.getController();

            // Récupération des composants via le contrôleur
            TextField usernameField = dialogController.getUsernameField();
            ComboBox<Role> roleComboBox = dialogController.getRoleComboBox();
            TextField firstNameField = dialogController.getFirstNameField();
            TextField lastNameField = dialogController.getLastNameField();
            TextField phoneField = dialogController.getPhoneField();
            CheckBox activeCheckBox = dialogController.getActiveCheckBox();
            VBox passwordBox = dialogController.getPasswordBox();
            VBox confirmPasswordBox = dialogController.getConfirmPasswordBox();
            PasswordField passwordField = dialogController.getPasswordField();
            PasswordField confirmPasswordField = dialogController.getConfirmPasswordField();
            HBox editModeInfo = dialogController.getEditModeInfo();

            // Container d'erreur
            HBox errorContainer = dialogController.getErrorContainer();
            Label errorLabel = dialogController.getErrorLabel();

            // Boutons
            Button cancelButton = dialogController.getCancelButton();
            Button saveButton = dialogController.getSaveButton();

            // Titre du dialogue
            Label dialogTitle = dialogController.getDialogTitle();
            Label dialogSubtitle = dialogController.getDialogSubtitle();

            // Configurer le ComboBox des rôles
            roleComboBox.setItems(FXCollections.observableArrayList(Role.values()));
            roleComboBox.setConverter(new StringConverter<Role>() {
                @Override
                public String toString(Role role) {
                    if (role == null) return "";
                    return role == Role.ADMIN ? "Administrateur" : "Vendeur";
                }

                @Override
                public Role fromString(String string) {
                    return string.equals("Administrateur") ? Role.ADMIN : Role.SELLER;
                }
            });

            // Configuration du mode (ajout ou édition)
            boolean isEditMode = (userToEdit != null);
            if (isEditMode) {
                dialogTitle.setText("Modifier l'Utilisateur");
                dialogSubtitle.setText("Modifiez les informations de l'utilisateur");

                // Cacher les champs de mot de passe en mode édition
                passwordBox.setVisible(false);
                passwordBox.setManaged(false);
                confirmPasswordBox.setVisible(false);
                confirmPasswordBox.setManaged(false);
                editModeInfo.setVisible(true);
                editModeInfo.setManaged(true);

                // Remplir les champs
                usernameField.setText(userToEdit.getUsername());
                usernameField.setDisable(true); // Le nom d'utilisateur ne peut pas être modifié
                roleComboBox.setValue(userToEdit.getRole());
                firstNameField.setText(userToEdit.getFirstName());
                lastNameField.setText(userToEdit.getLastName());
                if (userToEdit.getPhone() != null) {
                    phoneField.setText(userToEdit.getPhone());
                }
                activeCheckBox.setSelected(userToEdit.getIsActive());
            } else {
                dialogTitle.setText("Nouvel Utilisateur");
                dialogSubtitle.setText("Remplissez les informations ci-dessous");

                // Afficher les champs de mot de passe en mode création
                passwordBox.setVisible(true);
                passwordBox.setManaged(true);
                confirmPasswordBox.setVisible(true);
                confirmPasswordBox.setManaged(true);
                editModeInfo.setVisible(false);
                editModeInfo.setManaged(false);
            }

            // Validation en temps réel
            Runnable validateFields = () -> {
                boolean isValid = true;
                StringBuilder errors = new StringBuilder();

                // Validation des champs obligatoires
                if (usernameField.getText().trim().isEmpty()) {
                    isValid = false;
                    errors.append("Le nom d'utilisateur est obligatoire. ");
                }

                if (roleComboBox.getValue() == null) {
                    isValid = false;
                    errors.append("Le rôle est obligatoire. ");
                }

                if (firstNameField.getText().trim().isEmpty()) {
                    isValid = false;
                    errors.append("Le prénom est obligatoire. ");
                }

                if (lastNameField.getText().trim().isEmpty()) {
                    isValid = false;
                    errors.append("Le nom est obligatoire. ");
                }

                // Validation du mot de passe uniquement en mode création
                if (!isEditMode) {
                    // Vérifier que les champs de mot de passe ne sont pas null
                    if (passwordField == null || confirmPasswordField == null) {
                        isValid = false;
                        errors.append("Erreur: champs de mot de passe non initialisés. ");
                        log.error("Password fields are null!");
                    } else {
                        // Récupérer le mot de passe depuis le champ visible s'il est affiché, sinon depuis le PasswordField
                        TextField passwordVisibleField = dialogController.getPasswordVisibleField();
                        TextField confirmPasswordVisibleField = dialogController.getConfirmPasswordVisibleField();

                        String password = (passwordVisibleField != null && passwordVisibleField.isVisible())
                            ? passwordVisibleField.getText()
                            : passwordField.getText();
                        String confirmPassword = (confirmPasswordVisibleField != null && confirmPasswordVisibleField.isVisible())
                            ? confirmPasswordVisibleField.getText()
                            : confirmPasswordField.getText();

                        // Debug logs
                        log.info("Password value: '{}' (length: {})", password, password != null ? password.length() : 0);
                        log.info("Confirm password value: '{}' (length: {})", confirmPassword, confirmPassword != null ? confirmPassword.length() : 0);
                        log.info("Are they equal? {}", password != null && password.equals(confirmPassword));

                        if (password == null || password.trim().isEmpty()) {
                            isValid = false;
                            errors.append("Le mot de passe est obligatoire. ");
                        } else if (password.length() < 8) {
                            isValid = false;
                            errors.append("Le mot de passe doit contenir au moins 8 caractères. ");
                        }

                        if (confirmPassword == null || !password.equals(confirmPassword)) {
                            isValid = false;
                            errors.append("Les mots de passe ne correspondent pas. ");
                        }
                    }
                }

                // Afficher/masquer les erreurs
                if (isValid) {
                    errorContainer.setVisible(false);
                    errorContainer.setManaged(false);
                } else {
                    errorLabel.setText(errors.toString().trim());
                    errorContainer.setVisible(true);
                    errorContainer.setManaged(true);
                }

                saveButton.setDisable(!isValid);
            };

            // Ajouter les listeners
            usernameField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
            roleComboBox.valueProperty().addListener((obs, old, newVal) -> validateFields.run());
            firstNameField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
            lastNameField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
            if (!isEditMode) {
                passwordField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
                confirmPasswordField.textProperty().addListener((obs, old, newVal) -> validateFields.run());

                // Ajouter aussi les listeners pour les champs visibles (toggle)
                TextField passwordVisibleField = dialogController.getPasswordVisibleField();
                TextField confirmPasswordVisibleField = dialogController.getConfirmPasswordVisibleField();
                if (passwordVisibleField != null) {
                    passwordVisibleField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
                }
                if (confirmPasswordVisibleField != null) {
                    confirmPasswordVisibleField.textProperty().addListener((obs, old, newVal) -> validateFields.run());
                }
            }

            // Validation initiale
            validateFields.run();

            // Créer le dialogue
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle(isEditMode ? "Modifier l'Utilisateur" : "Nouvel Utilisateur");
            dialog.getDialogPane().setContent(dialogContent);

            // Ajouter les types de boutons
            ButtonType cancelButtonType = new ButtonType("Annuler", ButtonBar.ButtonData.CANCEL_CLOSE);
            ButtonType saveButtonType = new ButtonType(isEditMode ? "Mettre à jour" : "Enregistrer", ButtonBar.ButtonData.OK_DONE);
            dialog.getDialogPane().getButtonTypes().addAll(cancelButtonType, saveButtonType);

            // Masquer les boutons par défaut et utiliser les nôtres
            dialog.getDialogPane().lookupButton(cancelButtonType).setVisible(false);
            dialog.getDialogPane().lookupButton(saveButtonType).setVisible(false);

            // Gestion des boutons personnalisés
            cancelButton.setOnAction(e -> dialog.setResult(cancelButtonType));
            saveButton.setOnAction(e -> {
                if (validateAndSaveUser(isEditMode, userToEdit, usernameField, roleComboBox, firstNameField,
                                       lastNameField, phoneField, passwordField, activeCheckBox, errorContainer, errorLabel)) {
                    dialog.setResult(saveButtonType);
                }
            });

            // Appliquer les styles CSS
            dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/oussama/pararx/css/admin-styles.css").toExternalForm());
            dialog.getDialogPane().getStyleClass().add("dialog-pane");

            // Afficher le dialogue
            dialog.showAndWait();

        } catch (Exception e) {
            log.error("Erreur lors de l'ouverture du dialogue utilisateur", e);
            DialogUtils.showError("Erreur", "Impossible d'ouvrir le dialogue: " + e.getMessage());
        }
    }

    /**
     * Valide et sauvegarde l'utilisateur
     */
    private boolean validateAndSaveUser(boolean isEditMode, User userToEdit, TextField usernameField,
                                       ComboBox<Role> roleComboBox, TextField firstNameField,
                                       TextField lastNameField, TextField phoneField,
                                       PasswordField passwordField, CheckBox activeCheckBox,
                                       HBox errorContainer, Label errorLabel) {
        try {
            String username = usernameField.getText().trim();

            // Vérifier l'unicité du nom d'utilisateur
            if (!isEditMode && userService.existsByUsername(username)) {
                errorLabel.setText("Ce nom d'utilisateur existe déjà.");
                errorContainer.setVisible(true);
                errorContainer.setManaged(true);
                return false;
            }

            String currentUser = userSession.getCurrentUserFullName();

            if (isEditMode) {
                // Mise à jour
                UpdateUserRequest request = new UpdateUserRequest();
                request.setId(userToEdit.getId());
                request.setFirstName(firstNameField.getText().trim());
                request.setLastName(lastNameField.getText().trim());
                request.setRole(roleComboBox.getValue());
                request.setPhone(phoneField.getText().trim().isEmpty() ? null : phoneField.getText().trim());
                request.setIsActive(activeCheckBox.isSelected());
                request.setUpdatedBy(currentUser);

                User updatedUser = userService.updateUser(request);

                // Mettre à jour la liste locale
                int index = allUsers.indexOf(userToEdit);
                if (index >= 0) {
                    allUsers.set(index, updatedUser);
                }
                index = users.indexOf(userToEdit);
                if (index >= 0) {
                    users.set(index, updatedUser);
                }

                Platform.runLater(() -> {
                    refreshPagination();
                    updateStats();
                });

                log.info("Utilisateur modifié: {}", updatedUser.getUsername());
                DialogUtils.showSuccess("Modification réussie", "L'utilisateur '" + updatedUser.getUsername() + "' a été modifié avec succès !");
            } else {
                // Création
                CreateUserRequest request = new CreateUserRequest();
                request.setUsername(username);
                request.setPassword(passwordField.getText());
                request.setFirstName(firstNameField.getText().trim());
                request.setLastName(lastNameField.getText().trim());
                request.setRole(roleComboBox.getValue());
                request.setPhone(phoneField.getText().trim().isEmpty() ? null : phoneField.getText().trim());
                request.setCreatedBy(currentUser);

                User newUser = userService.createUser(request);

                // Ajouter à la liste locale
                Platform.runLater(() -> {
                    allUsers.add(newUser);
                    users.add(newUser);
                    refreshPagination();
                    updateStats();
                });

                log.info("Utilisateur créé: {}", newUser.getUsername());
                DialogUtils.showSuccess("Création réussie", "L'utilisateur '" + newUser.getUsername() + "' a été créé avec succès !");
            }

            return true;
        } catch (Exception e) {
            log.error("Erreur lors de la sauvegarde de l'utilisateur", e);
            errorLabel.setText("Erreur: " + e.getMessage());
            errorContainer.setVisible(true);
            errorContainer.setManaged(true);
            return false;
        }
    }

    /**
     * Gère l'activation/désactivation d'un utilisateur
     */
    private void handleToggleUserStatus(User user) {
        String action = user.getIsActive() ? "désactiver" : "activer";
        String message = String.format("Êtes-vous sûr de vouloir %s l'utilisateur '%s' ?", action, user.getUsername());

        if (DialogUtils.showConfirmation("Confirmation", message)) {
            try {
                String currentUser = userSession.getCurrentUserFullName();

                UpdateUserRequest request = new UpdateUserRequest();
                request.setId(user.getId());
                request.setIsActive(!user.getIsActive());
                request.setUpdatedBy(currentUser);

                User updatedUser = userService.updateUser(request);

                // Mettre à jour la liste locale
                int index = allUsers.indexOf(user);
                if (index >= 0) {
                    allUsers.set(index, updatedUser);
                }
                index = users.indexOf(user);
                if (index >= 0) {
                    users.set(index, updatedUser);
                }

                Platform.runLater(() -> {
                    usersTable.refresh();
                    updateTableData();
                    updateStats();
                });

                String statusText = updatedUser.getIsActive() ? "activé" : "désactivé";
                DialogUtils.showSuccess("État modifié", "L'utilisateur '" + user.getUsername() + "' a été " + statusText + " avec succès !");
                log.info("État de l'utilisateur modifié: {} -> {}", user.getUsername(), updatedUser.getIsActive());
            } catch (Exception e) {
                log.error("Erreur lors de la modification de l'état de l'utilisateur", e);
                DialogUtils.showError("Erreur", "Une erreur est survenue lors de la modification de l'état : " + e.getMessage());
            }
        }
    }

    /**
     * Gère la validation d'un code de récupération
     */
    @FXML
    private void handleValidateRecoveryCode() {
        log.info("Ouverture du dialogue de validation de code de récupération");
        openValidateRecoveryCodeDialog();
    }

    /**
     * Ouvre le dialogue de validation de code de récupération
     */
    private void openValidateRecoveryCodeDialog() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/oussama/pararx/fxml/validate-recovery-code-dialog.fxml"));
            VBox dialogContent = loader.load();

            // Récupérer le contrôleur
            ValidateRecoveryCodeDialogController dialogController = loader.getController();

            // Créer le dialogue
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("Valider Code de Récupération");
            dialog.getDialogPane().setContent(dialogContent);

            // Ajouter les types de boutons (masqués car on utilise les boutons personnalisés)
            ButtonType closeButtonType = new ButtonType("Fermer", ButtonBar.ButtonData.CANCEL_CLOSE);
            dialog.getDialogPane().getButtonTypes().add(closeButtonType);

            // Masquer le bouton par défaut
            dialog.getDialogPane().lookupButton(closeButtonType).setVisible(false);

            // Passer le dialogue au contrôleur
            dialogController.setParentDialog(dialog);

            // Appliquer les styles CSS
            dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/oussama/pararx/css/admin-styles.css").toExternalForm());
            dialog.getDialogPane().getStyleClass().add("dialog-pane");

            // Afficher le dialogue
            Optional<ButtonType> result = dialog.showAndWait();

            // Si le mot de passe a été réinitialisé, on peut recharger les données si nécessaire
            if (result.isPresent() && result.get() == ButtonType.OK) {
                log.info("Mot de passe réinitialisé via code de récupération");
            }

        } catch (Exception e) {
            log.error("Erreur lors de l'ouverture du dialogue de validation", e);
            DialogUtils.showError("Erreur", "Impossible d'ouvrir le dialogue: " + e.getMessage());
        }
    }

    /**
     * Gère la réinitialisation du mot de passe
     */
    private void handleResetPassword(User user) {
        log.info("Réinitialisation du mot de passe pour: {}", user.getUsername());

        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Réinitialiser le mot de passe");
        dialog.setHeaderText("Réinitialiser le mot de passe de " + user.getUsername());
        dialog.setContentText("Nouveau mot de passe (min. 8 caractères):");

        // Appliquer le style CSS
        dialog.getDialogPane().getStylesheets().add(
            getClass().getResource("/oussama/pararx/css/admin-styles.css").toExternalForm());

        Optional<String> result = dialog.showAndWait();
        result.ifPresent(newPassword -> {
            if (newPassword.length() < 8) {
                DialogUtils.showWarning("Mot de passe invalide", "Le mot de passe doit contenir au moins 8 caractères.");
                return;
            }

            try {
                String currentUser = userSession.getCurrentUserFullName();
                userService.resetUserPassword(user.getId(), newPassword, currentUser);

                DialogUtils.showSuccess("Réinitialisation réussie", "Le mot de passe de '" + user.getUsername() + "' a été réinitialisé avec succès !");
                log.info("Mot de passe réinitialisé pour: {}", user.getUsername());
            } catch (Exception e) {
                log.error("Erreur lors de la réinitialisation du mot de passe", e);
                DialogUtils.showError("Erreur", "Une erreur est survenue lors de la réinitialisation : " + e.getMessage());
            }
        });
    }
}
