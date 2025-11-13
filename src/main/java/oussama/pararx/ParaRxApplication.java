package oussama.pararx;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;
import oussama.pararx.utils.DatabaseManager;
import java.io.IOException;

@Slf4j
public class ParaRxApplication extends Application {

    @Override
    public void start(Stage primaryStage) throws IOException {
        try {
            // Initialisation de la base de données
            System.out.println("=== DÉBUT DU DÉMARRAGE DE PARARX ===");
            System.out.println("Initialisation de la base de données...");
            DatabaseManager.getInstance().initialize();
            System.out.println("Base de données initialisée avec succès");

            // Chargement de l'interface de connexion moderne
            System.out.println("Chargement du fichier FXML...");
            FXMLLoader fxmlLoader = new FXMLLoader(
                ParaRxApplication.class.getResource("fxml/auth-view.fxml")
            );
            System.out.println("Chargement de la scène...");
            Scene loginScene = new Scene(fxmlLoader.load());
            System.out.println("Scène chargée avec succès");

            // Configuration de la fenêtre principale
            primaryStage.setTitle("ParaRx - Système de Gestion Pharmaceutique");
            primaryStage.setScene(loginScene);
            primaryStage.setResizable(true);

            // Icône de l'application (optionnel)
            // primaryStage.getIcons().add(new Image("path/to/icon.png"));

            // Gestion de la fermeture propre de l'application
            primaryStage.setOnCloseRequest(event -> {
                log.info("Fermeture de l'application ParaRx");
                DatabaseManager.getInstance().closeConnection();
                System.exit(0);
            });

            // Afficher la fenêtre d'abord
            primaryStage.show();

            // Puis maximiser après l'affichage pour une meilleure compatibilité
            primaryStage.setMaximized(true);
            log.info("Interface de connexion ParaRx chargée avec succès");

        } catch (Exception e) {
            System.err.println("ERREUR CRITIQUE LORS DU DÉMARRAGE:");
            e.printStackTrace();
            // Affichage d'une alerte en cas d'erreur critique
            showErrorAlert("Erreur de démarrage",
                "Impossible de démarrer l'application ParaRx.\n\n" +
                "Erreur: " + e.getMessage() + "\n\n" +
                "Vérifiez que PostgreSQL est démarré et accessible.");
            System.exit(1);
        }
    }

    /**
     * Affichage d'une alerte d'erreur critique
     */
    private void showErrorAlert(String title, String message) {
        try {
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(
                javafx.scene.control.Alert.AlertType.ERROR
            );
            alert.setTitle(title);
            alert.setHeaderText("Erreur critique");
            alert.setContentText(message);
            alert.showAndWait();
        } catch (Exception e) {
            // Fallback si même l'alerte ne peut pas s'afficher
            log.error("Impossible d'afficher l'alerte d'erreur", e);
        }
    }

    public static void main(String[] args) {
        // Configuration des logs au démarrage
        System.out.println("=== MAIN() - DÉBUT ===");
        System.out.println("Version Java: " + System.getProperty("java.version"));
        System.out.println("Version JavaFX: " + System.getProperty("javafx.version"));
        System.out.println("Lancement de JavaFX Application...");

        try {
            launch(args);
        } catch (Exception e) {
            System.err.println("ERREUR DANS MAIN:");
            e.printStackTrace();
        }
        System.out.println("=== MAIN() - FIN ===");
    }
}