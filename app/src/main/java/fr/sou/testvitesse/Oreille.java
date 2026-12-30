package fr.sou.testvitesse;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** L'IA d'écoute reste chargée en mémoire : on ne la relit plus sur le disque à chaque phrase. */
final class Oreille {
    private Process p; private BufferedReader sortie; private String cle = "";
    private volatile long limite;

    /** Démarre si besoin. Lent la première fois, immédiat ensuite. */
    synchronized void reveiller(String libs, File modele, File tmp) throws IOException {
        if (p != null && p.isAlive() && cle.equals(modele.getPath())) return;
        arreter();
        ProcessBuilder b = new ProcessBuilder(libs + "/libecoute.so", modele.getPath(), "" + Math.max(1, Runtime.getRuntime().availableProcessors() / 2))
            .redirectError(new File(tmp, "oreille.log")).directory(tmp);
        b.environment().put("LD_LIBRARY_PATH", libs);
        final Process q = p = b.start();
        cle = modele.getPath();
        sortie = new BufferedReader(new InputStreamReader(q.getInputStream(), StandardCharsets.UTF_8));
        limite = System.currentTimeMillis() + 60000;
        Thread g = new Thread(() -> {                       // jamais bloqué pour toujours
            while (q.isAlive()) { if (limite > 0 && System.currentTimeMillis() > limite) q.destroyForcibly();
                try { Thread.sleep(500); } catch (InterruptedException fin) { return; } }
        }, "oreille"); g.setDaemon(true); g.start();
        lire("PRET");
    }

    synchronized String transcrire(String libs, File modele, File wav, File tmp) throws IOException {
        reveiller(libs, modele, tmp);
        limite = System.currentTimeMillis() + 90000;
        p.getOutputStream().write((wav.getPath() + "\n").getBytes(StandardCharsets.UTF_8)); p.getOutputStream().flush();
        return lire("TEXTE").trim();
    }

    private String lire(String attendu) throws IOException {
        String l;
        while ((l = sortie.readLine()) != null) {
            if (l.startsWith(attendu + " ")) { limite = 0; return l.substring(attendu.length() + 1); }
            if (l.startsWith("ERREUR ") || l.startsWith("MORT ")) { limite = 0; throw new IOException("Écoute : " + l); }
        }
        throw new IOException("L'écoute s'est arrêtée.");
    }

    void arreter() { Process q = p; if (q != null) q.destroyForcibly(); }
}
