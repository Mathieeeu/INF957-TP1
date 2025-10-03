
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.PrintWriter;
import java.lang.reflect.Method;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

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

    /**
     * traiterLecture : traite la lecture d’un attribut. Renvoies le résultat
     * par le socket
     */
    public void traiterLecture(String identificateur, String attribut) {
        try {
            Object objet = objetsCrees.get(identificateur);
            if (objet == null) {
                envoyerReponse("ERREUR: Objet non trouve: " + identificateur);
                return;
            }
            
            Class<?> classe = objet.getClass();
            Object valeur = null;
            
            String methodeName = "get" + Character.toUpperCase(attribut.charAt(0)) + attribut.substring(1);
            Method method = classe.getMethod(methodeName);
            valeur = method.invoke(objet);
            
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
    public void traiterEcriture(String identificateur, String attribut, String valeurStr) {
        try {
            Object objet = objetsCrees.get(identificateur);
            if (objet == null) {
                envoyerReponse("ERREUR: Objet non trouve: " + identificateur);
                return;
            }
            
            Class<?> classe = objet.getClass();

            String methodeName = "set" + Character.toUpperCase(attribut.charAt(0)) + attribut.substring(1);
                
            // determiner le type à partir des methodes disponibles
            Method setter = null;
            for (Method method : classe.getMethods()) {
                if (method.getName().equals(methodeName) && method.getParameterCount() == 1) {
                    setter = method;
                    break;
                }
            }

            if (setter != null) {
                Class<?> paramType = setter.getParameterTypes()[0];
                Object valeur = convertirValeur(valeurStr, paramType);
                setter.invoke(objet, valeur);
            } else {
                throw new NoSuchMethodException("Aucun setter trouve pour " + attribut);
            }

            envoyerReponse("L'écriture de " + identificateur + "." + attribut + " = " + valeurStr + " a été effectuée.");
        } catch (Exception e ) {
            System.err.println("Erreur lors de l'écriture de l'attribut : " + e.getMessage());
            envoyerReponse("ERREUR: " + e.getMessage());
        }
    }

    /**
     * traiterCreation : traite la création d’un objet. Confirme au client que
     * la création s’est faite correctement.
     */
    public void traiterCreation(String nomClasse, String identificateur) {
        try {
            Class<?> classe = classesChargees.get(nomClasse);
            if (classe == null) {
                envoyerReponse("ERREUR: Classe non chargee: " + nomClasse);
                return;
            }
            
            // instance crée avec le constructeur par defaut
            Object instance = classe.getDeclaredConstructor().newInstance();
            objetsCrees.put(identificateur, instance);
            
            envoyerReponse("Objet cree: " + identificateur);
        } catch (Exception e ) {
            System.err.println("Erreur lors de l'écriture de l'attribut : " + e.getMessage());
            envoyerReponse("ERREUR: " + e.getMessage());
        }
    }

    /**
     * traiterChargement : traite le chargement d’une classe. Confirmes au client que la création s’est faite correctement.
     */
    public void traiterChargement(String nomQualifie) {
        try {
            File classesDir = new File(repertoireClasses);
            URL[] urls = {classesDir.toURI().toURL()};
            URLClassLoader classLoader = new URLClassLoader(urls);
            
            Class<?> classe = classLoader.loadClass(nomQualifie);
            classesChargees.put(nomQualifie, classe);
            
            envoyerReponse("Classe chargee: " + nomQualifie);
            
        } catch (Exception e) {
            envoyerReponse("ERREUR chargement: " + e.getMessage());
        }
    }
    

    /**
     * traiterCompilation : traite la compilation d’un fichier source java.
     * Confirme au client que la compilation s’est faite correctement. Le
     * fichier source est donné par son chemin relatif par rapport au chemin des
     * fichiers sources.
     */
    public void traiterCompilation(String fichiersSource, String repertoireDestination) {
        try{
            // separer les fichiers sources s'il y en a plusieurs
            String[] fichiers = fichiersSource.split(",");

            // aAPI JavaCompiler
            JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) {
                envoyerReponse("ERREUR: Compilateur Java non disponible");
                return;
            }

            //arguments de compilation
            List<String> args = new ArrayList<>();
            args.add("-d");
            args.add(repertoireDestination.trim());
            
            for (String fichier : fichiers) {
                args.add(fichier.trim());
            }
            
            //compilation
            int result = compiler.run(null, null, null, args.toArray(new String[0]));
            
            if (result == 0) {
                envoyerReponse("Compilation reussie");
            } else {
                envoyerReponse("ERREUR: echec de la compilation");
            }
            
        } catch (Exception e) {
            envoyerReponse("ERREUR compilation: " + e.getMessage());
        }
    }

    /**
     * traiterAppel : traite l’appel d’une méthode, en prenant comme argument
     * l’objet sur lequel on effectue l’appel, le nom de la fonction à appeler,
     * un tableau de nom de types des arguments, et un tableau d’arguments pour
     * la fonction. Le résultat de la fonction est renvoyé par le serveur au
     * client (ou le message que tout s’est bien passé)
     */
    public void traiterAppel(String identificateur, String nomFonction, String parametresStr) {
        try  {
            Object objet = objetsCrees.get(identificateur);
            if (objet == null) {
                envoyerReponse("ERREUR: Objet non trouve: " + identificateur);
                return;
            }

            Class<?> classe = objet.getClass();
            Object[] parametres = null;
            Class<?>[] typesParametres = null;

            //on parse les paramètres s'ils existent
            if (parametresStr != null && !parametresStr.trim().isEmpty()) {
                parametres = parserParametresFonction(parametresStr);
                typesParametres = new Class[parametres.length];
                for (int i = 0; i < parametres.length; i++) {
                    typesParametres[i] = parametres[i].getClass();
                    // Gerer les types primitifs
                    if (typesParametres[i] == Integer.class) typesParametres[i] = int.class;
                    else if (typesParametres[i] == Float.class) typesParametres[i] = float.class;
                    else if (typesParametres[i] == Double.class) typesParametres[i] = double.class;
                    else if (typesParametres[i] == Boolean.class) typesParametres[i] = boolean.class;
                }
            } else {
                parametres = new Object[0];
                typesParametres = new Class[0];
            }

            //enfin on trouve et invoque la méthode
            Method method = classe.getMethod(nomFonction, typesParametres);
            Object resultat = method.invoke(objet, parametres);
            
            envoyerReponse(resultat);

        } catch(Exception e) {
            envoyerReponse("ERREUR appel fonction: " + e.getMessage());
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
     * Parse les paramètres d'une fonction selon le format: type1:val1,type2:val2,... -> 
     */
    private Object[] parserParametresFonction(String parametresStr) {
        if (parametresStr == null || parametresStr.trim().isEmpty()) {
            return new Object[0];
        }
        
        String[] params = parametresStr.split(",");
        Object[] valeurs = new Object[params.length];
        
        for (int i = 0; i < params.length; i++) {
            String param = params[i].trim();
            String[] typVal = param.split(":", 2);
            
            if (typVal.length == 2) {
                String type = typVal[0].trim();
                String valeur = typVal[1].trim();
                System.out.println("Valeur: " + valeur + "; type: " + type);
                
                //gestion des les references d'objets (format: type:ID(identificateur))
                if (valeur.startsWith("ID(") && valeur.endsWith(")")) {
                    String id = valeur.substring(3, valeur.length() - 1);
                    valeurs[i] = objetsCrees.get(id);
                } else {
                    // Convertir selon le type
                    valeurs[i] = convertirVlaeurAvecType(valeur, type);
                }
            }
        }
        
        return valeurs;
    }


    private Object convertirValeur(String valeur, Class<?> type) {
        if (type == String.class) {
            return valeur;
        } else if (type == int.class || type == Integer.class) {
            return Integer.parseInt(valeur);
        } else if (type == float.class || type == Float.class) {
            return Float.parseFloat(valeur);
        } else if (type == double.class || type == Double.class) {
            return Double.parseDouble(valeur);
        } else if (type == boolean.class || type == Boolean.class) {
            return Boolean.parseBoolean(valeur);
        } else {
            return valeur;
        }
    }

    private Object convertirVlaeurAvecType(String valeur, String type) {
        switch (type) {
            case "int":
            case "java.lang.Integer":
                return Integer.parseInt(valeur);
            case "float":
            case "java.lang.Float":
                return Float.parseFloat(valeur);
            case "double":
            case "java.lang.Double":
                return Double.parseDouble(valeur);
            case "boolean":
            case "java.lang.Boolean":
                return Boolean.parseBoolean(valeur);
            case "java.lang.String":
            default:
                return valeur;
        }
    }

    /**
     * programme principal. Prend 4 arguments: 1) numéro de port, 2) répertoire
     * source, 3) répertoire classes, et 4) nom du fichier de traces (sortie)
     * Cette méthode doit créer une instance de la classe ApplicationServeur,
     * l’initialiser puis appeler aVosOrdres sur cet objet
     */
    public static void main(String[] args) {
        if (args.length != 4) {
            System.err.println("Usage: java ApplicationServeur <port> <repertoire_source> <repertoire_classes> <fichier_traces>");
            System.exit(1);
        }
        
        int port;
        try {
            port = Integer.parseInt(args[0]);
        } catch (NumberFormatException e) {
            System.err.println("Erreur: Le port doit être un nombre entier");
            System.exit(1);
            return;
        }
        
        String repertoireSource = args[1];
        String repertoireClasses = args[2];
        String fichierTraces = args[3];

        ApplicationServeur serveur = new ApplicationServeur(port);
        serveur.initialiser(repertoireSource, repertoireClasses, fichierTraces);

        serveur.aVosOrdres();

    }
}
