
import java.io.Serializable;

public class Commande implements Serializable{
    
    // Type de commande:
    public static final String COMPILATION = "compilation";
    public static final String CHARGEMENT = "chargement";
    public static final String CREATION = "creation";
    public static final String LECTURE = "lecture";
    public static final String ECRITURE = "ecriture";
    public static final String FONCTION = "fonction";

    // Attributs:
    private String type;
    private String[] parametres;
    private Object resultat;

    public Commande() {}

    public Commande(String type, String[] parametres) {
        this.type = type;
        this.parametres = parametres;
    }

    /*
     * Crée une commande à partir d'une ligne txt
     */
    public static Commande parseCommande(String ligneCommande) {
        if (ligneCommande == null ||ligneCommande.trim().isEmpty()) {
            return null;
        }

        String[] parties = ligneCommande.split("#");
        if (parties.length < 1) {
            return null;
        }

        String type = parties[0];
        String[] parametres = new String[parties.length - 1];
        System.arraycopy(parties, 1, parametres, 0, parametres.length);
        
        return new Commande(type, parametres);
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String[] getParametres() {
        return parametres;
    }

    public void setParametres(String[] parametres) {
        this.parametres = parametres;
    }

    public Object getResultat() {
        return resultat;
    }

    public void setResultat(Object resultat) {
        this.resultat = resultat;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(type);
        if (parametres != null) {
            for (String param : parametres) {
                sb.append("#").append(param);
            }
        }
        return sb.toString();
    }
}
