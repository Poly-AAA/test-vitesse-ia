package fr.sou.testvitesse;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lance llama-server en local. Accessible seulement depuis le téléphone, avec une clé aléatoire. */
final class Moteur {
    private final int port;
    private volatile HttpURLConnection flux;
    Moteur() { this(18099); }
    Moteur(int port) { this.port = port; }
    private final String cle = UUID.randomUUID().toString();
    private final StringBuilder journal = new StringBuilder();
    private volatile Process p;
    double chargementSec;

    static final class Reponse { String texte; double motsSec, lectureSec, totalSec; int lus, ecrits; }

    void demarrer(String dossierLibs, File modele, File yeux, boolean gpu, File tmp) throws Exception {
        demarrer(dossierLibs, modele, yeux, gpu ? "" : null, 6, null, tmp);
    }

    /** devin : petit modèle qui propose les mots, le gros les valide. puce : null = processeur, "" = au choix du moteur, sinon le nom d'une puce graphique. */
    void demarrer(String dossierLibs, File modele, File yeux, String puce, int fils, File devin, File tmp) throws Exception {
        final boolean gpu = puce != null;
        arreter();
        synchronized (journal) { journal.setLength(0); }
        List<String> c = new ArrayList<>(Arrays.asList(
            dossierLibs + "/libllama_server.so", "-m", modele.getPath(),
            "-c", "" + 8192 * places, "-np", "" + places, "-t", "" + fils, "--host", "127.0.0.1", "--port", "" + port, "--api-key", cle, "--jinja"));
        if (yeux != null) c.addAll(Arrays.asList("--mmproj", yeux.getPath()));
        if (gpu) { c.addAll(Arrays.asList("-ngl", "99")); if (!puce.isEmpty()) c.addAll(Arrays.asList("--device", puce)); }
        else c.addAll(Arrays.asList("--device", "none", "-ngl", "0"));
        if (!gpu && yeux != null) c.add("--no-mmproj-offload");
        if (devin != null) c.addAll(Arrays.asList("-md", devin.getPath(), "-devd", "none", "-ngld", "0", "--spec-draft-n-max", "6"));
        ProcessBuilder b = new ProcessBuilder(c).redirectErrorStream(true).directory(tmp);
        b.environment().put("LD_LIBRARY_PATH", dossierLibs + ":/vendor/lib64");
        b.environment().put("TMPDIR", tmp.getPath());
        b.environment().put("HOME", tmp.getPath());
        long t0 = System.nanoTime();
        final Process q = b.start();
        p = q;
        new Thread(() -> lire(q)).start();
        while (true) {
            if (!q.isAlive()) throw new IOException("Le moteur s'est arrêté (code " + q.exitValue() + ").");
            if (p != q) throw new IOException("Arrêté.");
            if (System.nanoTime() - t0 > 240e9) { arreter(); throw new IOException("Chargement trop long (4 min)."); }
            try {
                HttpURLConnection h = ouvrir("/health", 2000);
                if (h.getResponseCode() == 200) break;
            } catch (IOException attendre) { /* pas encore prêt */ }
            Thread.sleep(250);
        }
        chargementSec = (System.nanoTime() - t0) / 1e9;
    }

    private void lire(Process q) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(q.getInputStream()))) {
            String l;
            while ((l = r.readLine()) != null) synchronized (journal) {
                journal.append(l).append('\n');
                if (journal.length() > 60000) journal.delete(0, 20000);
            }
        } catch (IOException fin) { /* processus fermé */ }
    }

    Reponse demander(String question, String imageB64, int max) throws Exception {
        Object contenu = question;
        if (imageB64 != null) contenu = new JSONArray()
            .put(new JSONObject().put("type", "image_url").put("image_url",
                new JSONObject().put("url", "data:image/jpeg;base64," + imageB64)))
            .put(new JSONObject().put("type", "text").put("text", question));
        JSONObject corps = new JSONObject()
            .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", contenu)))
            .put("max_tokens", max).put("temperature", 0.7).put("top_p", 0.8).put("top_k", 20)
            .put("cache_prompt", false)
            .put("chat_template_kwargs", new JSONObject().put("enable_thinking", false));
        long t0 = System.nanoTime();
        HttpURLConnection h = ouvrir("/v1/chat/completions", 600000);
        h.setDoOutput(true);
        h.setRequestProperty("Content-Type", "application/json");
        h.getOutputStream().write(corps.toString().getBytes(StandardCharsets.UTF_8));
        int code = h.getResponseCode();
        String s;
        try (InputStream in = code == 200 ? h.getInputStream() : h.getErrorStream()) {
            s = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        if (code != 200) throw new IOException("Erreur moteur " + code + " : " + s);
        JSONObject j = new JSONObject(s), t = j.getJSONObject("timings");
        Reponse r = new Reponse();
        r.texte = j.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content").trim();
        r.motsSec = t.optDouble("predicted_per_second", 0);
        r.lectureSec = t.optDouble("prompt_per_second", 0);
        r.lus = t.optInt("prompt_n"); r.ecrits = t.optInt("predicted_n");
        r.totalSec = (System.nanoTime() - t0) / 1e9;
        return r;
    }

    interface Suite { void texte(String tout) throws IOException; }
    /** Chaque place garde ses consignes déjà lues : changer de travail ne fait pas tout relire. */
    int places = 1;

    /** Discussion au fil de l'eau. Avec un schéma, la réponse est forcément un JSON valide. */
    Reponse discuter(JSONArray messages, int max, double chaleur, JSONObject schema, Suite suite) throws Exception { return discuter(messages, max, chaleur, schema, suite, 0); }
    Reponse discuter(JSONArray messages, int max, double chaleur, JSONObject schema, Suite suite, int place) throws Exception {
        JSONObject corps = new JSONObject().put("messages", messages).put("max_tokens", max)
            .put("temperature", chaleur).put("top_p", 0.9).put("top_k", 20).put("stream", true)
            .put("cache_prompt", true).put("id_slot", Math.min(place, places - 1))
            .put("chat_template_kwargs", new JSONObject().put("enable_thinking", false));
        if (schema != null) corps.put("response_format", new JSONObject().put("type", "json_schema")
            .put("json_schema", new JSONObject().put("name", "r").put("strict", true).put("schema", schema)));
        long t0 = System.nanoTime();
        HttpURLConnection h = ouvrir("/v1/chat/completions", 600000);
        flux = h;
        Reponse r = new Reponse();
        StringBuilder tout = new StringBuilder();
        try {
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            h.getOutputStream().write(corps.toString().getBytes(StandardCharsets.UTF_8));
            if (h.getResponseCode() != 200) {
                InputStream e = h.getErrorStream();
                throw new IOException("Erreur moteur " + h.getResponseCode() + " : "
                    + (e == null ? "" : new String(e.readAllBytes(), StandardCharsets.UTF_8)));
            }
            try (BufferedReader b = new BufferedReader(new InputStreamReader(h.getInputStream(), StandardCharsets.UTF_8))) {
                String l;
                while ((l = b.readLine()) != null) {
                    if (!l.startsWith("data:")) continue;
                    l = l.substring(5).trim();
                    if (l.equals("[DONE]")) break;
                    JSONObject j = new JSONObject(l), t = j.optJSONObject("timings");
                    if (t != null) { r.motsSec = t.optDouble("predicted_per_second", 0); r.ecrits = t.optInt("predicted_n"); }
                    JSONArray c = j.optJSONArray("choices");
                    if (c == null || c.length() == 0) continue;
                    JSONObject d = c.getJSONObject(0).optJSONObject("delta");
                    if (d == null || d.isNull("content")) continue;
                    String m = d.optString("content");
                    if (m.isEmpty()) continue;
                    tout.append(m);
                    if (suite != null) suite.texte(tout.toString());
                }
            }
        } finally { flux = null; h.disconnect(); }
        r.texte = tout.toString().trim();
        r.totalSec = (System.nanoTime() - t0) / 1e9;
        return r;
    }

    /** Coupe la réponse en cours sans arrêter le moteur. */
    void couper() { HttpURLConnection h = flux; if (h != null) new Thread(h::disconnect).start(); }

    private HttpURLConnection ouvrir(String chemin, int delai) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL("http://127.0.0.1:" + port + chemin).openConnection();
        h.setConnectTimeout(2000); h.setReadTimeout(delai);
        h.setRequestProperty("Authorization", "Bearer " + cle);
        return h;
    }

    /** RAM maximale utilisée par le moteur, en Go. */
    double ramMaxGo() {
        Process q = p;
        if (q == null) return 0;
        Matcher m = Pattern.compile("pid=(\\d+)").matcher(q.toString());
        if (!m.find()) return 0;
        try {
            for (String l : Files.readAllLines(new File("/proc/" + m.group(1) + "/status").toPath()))
                if (l.startsWith("VmHWM")) return Long.parseLong(l.replaceAll("\\D", "")) / 1048576.0;
        } catch (Exception inconnu) { /* non lisible */ }
        return 0;
    }

    /** Vrai si le journal prouve que des couches sont parties sur la puce graphique. */
    boolean gpuUtilise() {
        Matcher m = Pattern.compile("offloaded (\\d+)/\\d+ layers").matcher(journal());
        return journal().contains("Vulkan0") && m.find() && !m.group(1).equals("0");
    }

    /** Demande au moteur quelles puces il voit, et garde ses messages. */
    static String diagnostic(String dossierLibs, File tmp) {
        StringBuilder s = new StringBuilder();
        try {
            ProcessBuilder b = new ProcessBuilder(dossierLibs + "/libllama_server.so", "--list-devices")
                .redirectErrorStream(true).directory(tmp);
            b.environment().put("LD_LIBRARY_PATH", dossierLibs + ":/vendor/lib64");
            b.environment().put("TMPDIR", tmp.getPath());
            b.environment().put("HOME", tmp.getPath());
            Process q = b.start();
            new Thread(() -> {
                try { if (!q.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) q.destroyForcibly(); }
                catch (InterruptedException fin) { q.destroyForcibly(); }
            }).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(q.getInputStream()))) {
                String l;
                while ((l = r.readLine()) != null && s.length() < 3000) s.append(l).append('\n');
            }
            s.append("code ").append(q.waitFor());
        } catch (Exception e) { s.append(e); }
        try { System.load(dossierLibs + "/libggml-vulkan.so"); s.append("\nmodule Vulkan : se charge"); }
        catch (Throwable t) { s.append("\nmodule Vulkan : ").append(t.getMessage()); }
        return s.toString();
    }

    /** Lignes du journal qui parlent de la puce graphique. */
    String journalGpu() {
        StringBuilder s = new StringBuilder();
        for (String l : journal().split("\n")) {
            String m = l.toLowerCase(java.util.Locale.ROOT);
            if (s.length() < 2500 && (m.contains("vulkan") || m.contains("gpu") || m.contains("offload") || m.contains("backend") || m.contains("adreno")))
                s.append(l).append('\n');
        }
        return s.toString();
    }

    String journal() { synchronized (journal) { return journal.toString(); } }
    boolean actif() { Process q = p; return q != null && q.isAlive(); }
    void arreter() { Process q = p; p = null; if (q != null) q.destroyForcibly(); }
}
