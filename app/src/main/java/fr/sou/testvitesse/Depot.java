package fr.sou.testvitesse;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Cherche des modèles sur Hugging Face et choisit le bon fichier pour un téléphone. */
final class Depot {
    static final String HF = "https://huggingface.co/";
    private static final Pattern NOM = Pattern.compile("^(?:https?://)?(?:huggingface\\.co/|hf\\.co/)?([\\w.-]+/[\\w.-]+?)(?:[/?#:].*)?$");

    /** « auteur/modèle » si le texte est un lien ou un nom de dépôt, sinon null. */
    static String nom(String t) {
        Matcher m = NOM.matcher(t.trim());
        return t.trim().contains(" ") || !m.matches() ? null : m.group(1);
    }

    static JSONArray chercher(String q) throws Exception {
        JSONArray a = new JSONArray(lire(HF + "api/models?filter=gguf&sort=downloads&direction=-1&limit=25&search="
            + URLEncoder.encode(q, "UTF-8"))), l = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.getJSONObject(i);
            l.put(new JSONObject().put("repo", m.optString("id")).put("dl", m.optLong("downloads")).put("aime", m.optInt("likes")));
        }
        return l;
    }

    /** Fichiers utilisables, le conseillé en premier, plus les « yeux » s'il y en a. */
    static JSONObject fichiers(String repo, boolean voix) throws Exception {
        JSONArray a = new JSONArray(lire(HF + "api/models/" + repo + "/tree/main?recursive=true")), l = new JSONArray();
        JSONObject yeux = null, choix = null;
        int ny = 99, nc = 99;
        for (int i = 0; i < a.length(); i++) {
            JSONObject f = a.getJSONObject(i);
            String p = f.optString("path"), b = p.toLowerCase(Locale.ROOT);
            if (!b.endsWith(".gguf") || b.matches(".*-\\d{5}-of-\\d{5}.*") || b.contains("imatrix.gguf")) continue;
            JSONObject o = new JSONObject().put("f", p).put("go", f.optLong("size") / 1e9);
            if (b.contains("mmproj")) {
                int n = b.contains("q8") ? 0 : b.contains("bf16") ? 2 : b.contains("f16") ? 1 : 3;
                if (n < ny) { ny = n; yeux = o; }
                continue;
            }
            int n = rang(b, voix);
            if (n < nc) { nc = n; choix = o; }
            l.put(o);
        }
        if (l.length() == 0) throw new IOException("Aucun fichier GGUF utilisable ici.");
        return new JSONObject().put("repo", repo).put("l", l).put("choix", choix).put("yeux", yeux == null ? JSONObject.NULL : yeux);
    }

    private static int rang(String b, boolean voix) {
        String[] o = voix ? new String[]{"q8_0", "q6_k", "q5_k_m", "q4_k_m"}
            : new String[]{"pq2_0", "q4_k_m", "q4_k_s", "q4_0", "iq4", "q5_k_m", "q5", "q6", "q8_0"};
        for (int i = 0; i < o.length; i++) if (b.contains(o[i])) return i;
        return 50;
    }

    static String lire(String u) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
        h.setConnectTimeout(12000); h.setReadTimeout(20000);
        h.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36 Chrome Mobile");
        h.setRequestProperty("Accept-Language", "fr");
        int c = h.getResponseCode();
        if (c != 200) throw new IOException(c == 401 || c == 403 ? "Accès refusé par le site (" + c + ")." : c == 404 ? "Introuvable." : "Le site répond " + c + ".");
        try (InputStream in = h.getInputStream()) { return new String(in.readNBytes(6_000_000), StandardCharsets.UTF_8); }
        finally { h.disconnect(); }
    }
}
