package fr.sou.testvitesse;

/** Transforme le choix de l'IA en règle CSS propre. */
final class Style {
    static String regle(String element, String css) {
        String s;
        switch (element) {
            case "menu": s = "#menu button"; break;
            case "haut": s = "#haut"; break;
            case "notification": s = "#note"; break;
            case "boule": s = "#orbe"; break;
            case "fiche": s = "#fiche"; break;
            case "titres": s = "#tete h1,#corps h2"; break;
            case "boutons": s = "button"; break;
            case "verre": s = ".ve"; break;
            default: s = "body";
        }
        StringBuilder o = new StringBuilder();
        for (String l : css.replaceAll("[{}<>]", "").split("[;\n]")) {
            String[] d = l.replace("!important", "").split(":", 2);
            if (d.length == 2 && d[0].trim().matches("[a-z-]+") && !d[1].trim().isEmpty()) o.append(d[0].trim()).append(':').append(d[1].trim()).append("!important;");
        }
        return o.length() == 0 ? "" : s + "{" + o + "}";
    }
}
