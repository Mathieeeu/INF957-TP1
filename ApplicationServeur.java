
import java.io.FileWriter;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;

public class ApplicationServeur {

    private ServerSocket serverSocket;
    private int port;
    private String repertoireSource;
    private String repertoireClasses;
    private PrintWriter tracesWriter;//logger

    // sotckage des classes chargées et objets crees
    private Map<String, Class<?>> classesChargees;
    private Map<String, Object> objetsCrees;

    //flux avec le client
    private ObjectOutputStream out;
    private ObjectInputStream in;

    /**
     * prend le numéro de port, crée un SocketServer sur le port
     */
    public ApplicationServeur(int port) {
        this.port = port;
        this.classesChargees = new HashMap<>();
        this.objetsCrees = new HashMap<>();

        try {
            this.serverSocket = new ServerSocket(port);
            System.out.println("Serveur demarré sur le port " + port);
        } catch (IOException e) {
            System.err.println("Erreur lors de la création du serveur sur le port " + port + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    /*
     * Intialise les repertoires et le fichier de logs
     */
    public void initialiser(String repertoireSource, String repertoireClasses, String fichierTraces) {
        this.repertoireSource = repertoireSource;
        this.repertoireClasses = repertoireClasses;
        try {
            this.tracesWriter = new PrintWriter(new FileWriter(fichierTraces));
        } catch (IOException e) {
            System.err.println("Erreur lors de l'ouverture du fichier de logs: " + e.getMessage());
        }
    }

    /**
     * Se met en attente de connexions des clients. Suite aux connexions, elle
     * lit ce qui est envoyé à travers la Socket, recrée l’objet Commande envoyé
     * par le client, et appellera traiterCommande(Commande uneCommande)
     */
    public void aVosOrdres() {
        System.out.println("Serveur de attente de connexions :");

        while (true) { 
            Socket clientSocket = null;
            try {
                // accepter une connexion client
                clientSocket = serverSocket.accept();
                System.out.println("Nouvelle connexion acceptée de " + clientSocket.getInetAddress());

                out = new ObjectOutputStream(clientSocket.getOutputStream());
                in = new ObjectInputStream(clientSocket.getInputStream());

                // lire la commande envoyée par client
                Commande commande = (Commande) in.readObject();
                System.out.println("Commande reçue : " + commande);

                traiteCommande(commande);
            } catch (IOException e) {
                System.err.println("Erreur de communication: " + e.getMessage());
            } catch (ClassNotFoundException e) {
                System.err.println("Erreur de déserialisation: " + e.getMessage());
            } finally {
                try {
                    if (out != null) out.close();
                    if (in != null) in.close();
                    if (clientSocket != null) clientSocket.close();
                } catch (IOException e) {
                    System.err.println("Erreur lors de la fermeture de la connexion: " + e.getMessage());
                }
            }
        }
    }

    /**
     * prend uneCommande dument formattée, et la traite. Dépendant du type de
     * commande, elle appelle la méthode spécialisée
     */
    public void traiteCommande(Commande uneCommande) {
        try {
            String type = uneCommande.getType();
            String[] parametres = uneCommande.getParametres();

            if (tracesWriter != null) {
                tracesWriter.println("Traitement commande: " + uneCommande);
                tracesWriter.flush();
            }

            switch (type) {
                case Commande.COMPILATION:
                    traiterCompilation(parametres[0], parametres[1]);
                    break;

                case Commande.CHARGEMENT:
                    traiterChargement(parametres[0]);
                    break;

                case Commande.CREATION:
                    traiterCreation(parametres[0], parametres[1]);
                    break;

                case Commande.ECRITURE:
                    traiterEcriture(parametres[0], parametres[2], parametres[2]);
                    break;

                case Commande.LECTURE:
                    traiterLecture(parametres[0], parametres[1]);
                    break;

                case Commande.FONCTION:
                    traiterAppel(parametres[0], parametres[1], parametres.length > 2 ? parametres[2] : "");
                    break;
                
                default:
                    envoyerReponse("ERREUR: Type de commande inconnu: "+ type);
            }
        } catch (Exception e) {
            envoyerReponse("ERREUR: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /* 
     * répond au client
     */
    private void envoyerReponse(Object reponse) {
        try {
            out.writeObject(reponse);
            out.flush();
        } catch (IOException e) {
            System.err.println("Erreur lors de l'envoi de la reponse: " + e.getMessage());
        }
    }

    /**
     * traiterLecture : traite la lecture d’un attribut. Renvoies le résultat
     * par le socket
     */
    public void traiterLecture(Object pointeurObjet, String attribut) {
        try {
            Class<?> clazz = pointeurObjet.getClass();

            // Récupère le Field correspondant à l'attribut si il est visible
            java.lang.reflect.Field champ = clazz.getDeclaredField(attribut);

            Object valeur = champ.get(pointeurObjet);
            System.out.println("Valeur de l'attribut : " + valeur);

            envoyerReponse(valeur);
        } catch (Exception e ) {
            System.err.println("Erreur lors de la lecture de l'attribut : " + e.getMessage());
            envoyerReponse("ERREUR: " + e.getMessage());
        }
    }

    /**
     * traiterEcriture : traite l’écriture d’un attribut. Confirmes au client
     * que l’écriture s’est faite correctement.
     */
    public void traiterEcriture(Object pointeurObjet, String attribut, Object valeur) {
        try {
            Class<?> clazz = pointeurObjet.getClass();

            // Récupère le Field correspondant à l'attribut (attention à la visibilité)
            java.lang.reflect.Field champ = clazz.getDeclaredField(attribut);

            champ.set(pointeurObjet, valeur);

            System.out.println("Nouvelle valeur de l'attribut : " + valeur);
            envoyerReponse("L'écriture de " + pointeurObjet.toString() + "." + attribut + " = " + valeur + " a été effectuée.");
        } catch (Exception e ) {
            System.err.println("Erreur lors de l'écriture de l'attribut : " + e.getMessage());
            envoyerReponse("ERREUR: " + e.getMessage());
        }
    }

    /**
     * traiterCreation : traite la création d’un objet. Confirme au client que
     * la création s’est faite correctement.
     */
    public void traiterCreation(Class classeDeLobjet, String identificateur) {
        try {
            Class<?> clazz = classeDeLobjet;
            Object = new clazz();
            // Récupère le Field correspondant à l'attribut (attention à la visibilité)
            java.lang.reflect.Field champ = clazz.getDeclaredField(attribut);

            champ.set(pointeurObjet, valeur);

            System.out.println("Nouvelle valeur de l'attribut : " + valeur);
            envoyerReponse(valeur);
        } catch (Exception e ) {
            System.err.println("Erreur lors de l'écriture de l'attribut : " + e.getMessage());
            envoyerReponse("ERREUR: " + e.getMessage());
        }
    }

    /**
     * traiterChargement : traite le chargement d’une classe. Confirmes au
     * client que la création s’est faite correctement.
     */
    public void traiterChargement(String nomQualifie) {
    }

    /**
     * traiterCompilation : traite la compilation d’un fichier source java.
     * Confirme au client que la compilation s’est faite correctement. Le
     * fichier source est donné par son chemin relatif par rapport au chemin des
     * fichiers sources.
     */
    public void traiterCompilation(String cheminRelatifFichierSource, String repertoireDestination) {
    }

    /**
     * traiterAppel : traite l’appel d’une méthode, en prenant comme argument
     * l’objet sur lequel on effectue l’appel, le nom de la fonction à appeler,
     * un tableau de nom de types des arguments, et un tableau d’arguments pour
     * la fonction. Le résultat de la fonction est renvoyé par le serveur au
     * client (ou le message que tout s’est bien passé)
     */
    public void traiterAppel(Object pointeurObjet, String nomFonction, String[] types,
            Object[] valeurs) {

    }

    /**
     * programme principal. Prend 4 arguments: 1) numéro de port, 2) répertoire
     * source, 3) répertoire classes, et 4) nom du fichier de traces (sortie)
     * Cette méthode doit créer une instance de la classe ApplicationServeur,
     * l’initialiser puis appeler aVosOrdres sur cet objet
     */
    public static void main(String[] args) {

    }

}
