
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.PrintWriter;
import java.net.Socket;


public class ApplicationClient {
    private BufferedReader commandesReader;
    private PrintWriter sortieWriter;
    private String hostname;
    private int port;

    public ApplicationClient(String hostname, int port) {
        this.hostname = hostname;
        this.port = port;
    }

    /**
     * prend le fichier contenant la liste des commandes, et le charge dans une
     * variable du type Commande qui est retournée
     */
    public Commande saisisCommande(BufferedReader fichier) {
        try {
            String ligne = fichier.readLine();
            if (ligne == null || ligne.trim().isEmpty()) {
                return null;
            }
            return Commande.parseCommande(ligne.trim());

        } catch (IOException e) {
            System.err.println("Erreur lors de la lecture du fichier de commandes: " + e.getMessage());
            return null;
        }
    }

    /**
     * initialise : ouvre les différents fichiers de lecture et écriture
     */
    public void initialise(String fichCommandes, String fichSortie) {
        try {
            commandesReader = new BufferedReader(new FileReader(fichCommandes));
            sortieWriter = new PrintWriter(new FileWriter(fichSortie));
        } catch (IOException e) {
            System.err.println("Erreur lors de l'ouverture des fichiers " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * prend une Commande dûment formatée, et la fait exécuter par le serveur.
     * Le résultat de l’exécution est retournée. Si la commande ne retourne pas
     * de résultat, on retourne null. Chaque appel doit ouvrir une connexion,
     * exécuter, et fermer la connexion. Si vous le souhaitez, vous pourriez
     * écrire six fonctions spécialisées, une par type de commande décrit plus
     * haut, qui seront appelées par traiteCommande(Commande uneCommande)
     */
    public Object traiteCommande(Commande uneCommande) {
        Socket socket = null;
        ObjectOutputStream out = null;
        ObjectInputStream in = null;

        System.out.println("Commande traitée : " + uneCommande);

        try {
            // etablissement nvlle connexion avec server
            socket = new Socket(hostname, port);

            // I/O
            out = new ObjectOutputStream(socket.getOutputStream());
            in = new ObjectInputStream(socket.getInputStream());

            // envoi de la cmd au serv
            out.writeObject(uneCommande);
            out.flush();

            // recevoir réponse
            Object resultat = in.readObject();
            return resultat;

        }  catch (IOException e) {
            System.err.println("Erreur de communication avec le serveur: " + e.getMessage());
            return "ERREUR: " + e.getMessage();
        } catch (ClassNotFoundException e) {
            System.err.println("Erreur de deserialisation: " + e.getMessage());
            return "ERREUR: " + e.getMessage();
        } finally {
            try {
                // fermer les connexions
                if (in != null) in.close();
                if (out != null) out.close();
                if (socket != null) socket.close();
            } catch (IOException e) {
                System.err.println("Erreur lorq de la fermeture de la connexion " + e.getMessage());
            }
        }
    }

    /**
     * cette méthode vous sera fournie plus tard. Elle indiquera la séquence
     * d’étapes à exécuter pour le test. Elle fera des appels successifs à
     * saisisCommande(BufferedReader fichier) et traiteCommande(Commande
     * uneCommande).
     */
    public void scenario() {
        sortieWriter.println("DEBUT DES TRAITEMENTS:");
        Commande prochaine = saisisCommande(commandesReader);
        while (prochaine != null) {
            sortieWriter.println("\tTRAITEMENT DE LA COMMANDE " + prochaine + " ...");
            Object resultat = traiteCommande(prochaine);
            sortieWriter.println("\t\tResultat: " + resultat + "\n");
            prochaine = saisisCommande(commandesReader);
        }
        sortieWriter.println("FIN DES TRAITEMENTS");

        try {
            if (commandesReader != null) commandesReader.close();
        if (sortieWriter != null) {
                sortieWriter.flush();
                sortieWriter.close();
            }
        } catch (IOException e) {
            System.err.println("Erreur lors de la fermeture des fichiers: " + e.getMessage());
        }
    }

    /**
     * programme principal. Prend 4 arguments: 1) “hostname” du serveur, 2)
     * numéro de port, 3) nom fichier commandes, et 4) nom fichier sortie. Cette
     * méthode doit créer une instance de la classe ApplicationClient,
     * l’initialiser, puis exécuter le scénario
     */
    public static void main(String[] args) {
        
        if (args.length != 4) {
            System.err.println("Usage: java ApplicationClient <hostname> <port> <fichier_commandes> <fichier_sortie>");
            System.exit(1);
        }

        String hostname = args[0];
        int port;
        try {
            port = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            System.err.println("Erreur: Le port doit être un nombre entier");
            System.exit(1);
            return;
        }

        String fichCommande = args[2];
        String fichSortie = args[3];

        ApplicationClient client = new ApplicationClient(hostname, port);
        client.initialise(fichCommande, fichSortie);
        client.scenario();

        System.out.println("Client terminé : résultats dans " + fichSortie);
       
    }
}
