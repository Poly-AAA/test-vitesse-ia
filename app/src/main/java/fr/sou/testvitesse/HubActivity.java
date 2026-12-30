package fr.sou.testvitesse;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.WindowInsets;
import android.webkit.ConsoleMessage;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** L'appli : l'écran est une page locale, ce fichier fait le vrai travail (IA, micro, voix, téléchargements). */
public class HubActivity extends Activity {
    private static final String SITE = "https://appli.local/";
    private static final double TEMP_MAX = 43;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService travail = Executors.newSingleThreadExecutor(), reseau = Executors.newFixedThreadPool(3);
    private final Moteur cerveau = new Moteur(18101), expert = new Moteur(18102), bouche = new Moteur(18103);
    private final Oreille oreille = new Oreille();
    /** La bouche parle pendant que le cerveau travaille ; l'oreille a son propre fil. */
    private final java.util.concurrent.ExecutorService aCote = java.util.concurrent.Executors.newSingleThreadExecutor(), ouie = java.util.concurrent.Executors.newSingleThreadExecutor(),
        reveil = java.util.concurrent.Executors.newSingleThreadExecutor(), attente = java.util.concurrent.Executors.newSingleThreadExecutor();
    private String chargeB;
    private volatile long finParole;
    private final Ecoute ecoute = new Ecoute();
    private String chargeC, chargeE;
    private WebView web;
    private FrameLayout cadre;
    private SharedPreferences prefs, anciens;
    private DownloadManager dm;
    private File dossier, fRoles;
    private JSONArray roles;
    private JSONObject consignes;
    private Idees idees;
    private TextToSpeech voix;
    private volatile boolean voixPrete, vivante, continu, tri;
    private volatile int tour, mien;     // un « stop » change de tour : tout travail d'un ancien tour s'arrête
    private volatile int restePhrases;
    private volatile String bitmapQuestion;
    private final List<JSONObject> fil = new ArrayList<>();
    private JSONObject attenteMicro;

    // ------------------------------------------------------------------ départ

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setDecorFitsSystemWindows(false);
        prefs = getSharedPreferences("hub", MODE_PRIVATE);
        anciens = getSharedPreferences("tests", MODE_PRIVATE);
        dm = getSystemService(DownloadManager.class);
        dossier = getExternalFilesDir("modeles");
        fRoles = new File(getFilesDir(), "roles.json");
        idees = new Idees(this);
        try { consignes = new JSONObject(actif("consignes.json")); chargerRoles(); }
        catch (Exception e) { throw new IllegalStateException(e); }
        voix = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) { voix.setLanguage(Locale.FRANCE); voixPrete = voixHorsLigne(); if (!voixPrete) ui.post(() -> android.widget.Toast.makeText(this, "Aucune voix française installée dans le téléphone : je réponds par écrit, rien ne passe par internet.", android.widget.Toast.LENGTH_LONG).show()); } });
        voix.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String i) { }
            @Override public void onDone(String i) { phraseFinie(); }
            @Override public void onError(String i) { phraseFinie(); }
        });
        construire();
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::retour);
        recevoir(getIntent());
    }

    /** Une voix française installée dans le téléphone, jamais une voix qui passe par internet. */
    private boolean voixHorsLigne() {
        try {
            if (locale(voix.getVoice())) return true;
            for (android.speech.tts.Voice x : voix.getVoices()) if (locale(x) && voix.setVoice(x) == TextToSpeech.SUCCESS) return true;
        } catch (RuntimeException sansListe) { /* le moteur vocal ne donne pas sa liste : on se tait */ }
        return false;
    }
    private static boolean locale(android.speech.tts.Voice v) {
        return v != null && "fr".equals(new Locale(v.getLocale().getLanguage()).getLanguage().replace("fra", "fr")) && !v.isNetworkConnectionRequired()
            && !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED);
    }

    private String actif(String nom) throws IOException {
        try (InputStream i = getAssets().open(nom)) { return new String(i.readAllBytes(), StandardCharsets.UTF_8); }
    }

    /** Les rôles livrés avec l'appli, plus les choix et les membres ajoutés par l'utilisateur. */
    private void chargerRoles() throws Exception {
        roles = new JSONArray(actif("roles.json"));
        JSONObject perso = fRoles.exists() ? new JSONObject(Idees.texte(fRoles)) : new JSONObject();
        JSONArray plus = perso.optJSONArray("ajoutes");
        for (int i = 0; plus != null && i < plus.length(); i++) roles.put(plus.getJSONObject(i));
        for (int i = 0; i < roles.length(); i++) {
            JSONObject r = roles.getJSONObject(i), c = perso.optJSONObject(r.getString("id"));
            if (c != null && c.has("modele")) r.put("modele", c.get("modele"));
            else if (r.optJSONArray("conseils") != null) r.put("modele", new JSONObject(r.getJSONArray("conseils").getJSONObject(0).toString()));
            if (c != null) for (String k : new String[]{"consigne", "precedent", "fixe"}) if (c.has(k)) r.put(k, c.get(k));
        }
    }

    private synchronized void garderRoles() throws Exception {
        JSONObject p = new JSONObject(); JSONArray plus = new JSONArray();
        for (int i = 0; i < roles.length(); i++) {
            JSONObject r = roles.getJSONObject(i), c = new JSONObject();
            if (r.has("modele")) c.put("modele", r.get("modele"));
            for (String k : new String[]{"consigne", "precedent", "fixe"}) if (r.has(k)) c.put(k, r.get(k));
            p.put(r.getString("id"), c);
            if (r.optBoolean("ajoute")) plus.put(r);
        }
        Idees.ecrire(fRoles, p.put("ajoutes", plus).toString());
    }

    private JSONObject role(String id) {
        for (int i = 0; i < roles.length(); i++) if (roles.optJSONObject(i).optString("id").equals(id)) return roles.optJSONObject(i);
        return null;
    }

    private void construire() {
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        web.getSettings().setTextZoom(100);
        web.setOverScrollMode(android.view.View.OVER_SCROLL_NEVER);
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void dire(String s) { ui.post(() -> { try { ordre(new JSONObject(s)); } catch (Exception e) { erreur(e); } }); }
        }, "Pont");
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onConsoleMessage(ConsoleMessage m) {
                android.util.Log.i("page", m.message() + " l." + m.lineNumber()); return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return !r.getUrl().toString().startsWith(SITE); }
            /** Si l'écran plante (mémoire, puce graphique), on le reconstruit au lieu de fermer l'appli. */
            @Override public boolean onRenderProcessGone(WebView v, android.webkit.RenderProcessGoneDetail d) {
                android.util.Log.w("page", "écran perdu, plantage : " + d.didCrash());
                if (v == web && !isDestroyed()) { toutStopper(); ui.post(() -> { WebView vieux = web; construire(); vieux.destroy(); }); }
                return true;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return servir(r.getUrl()); }
        });
        FrameLayout f = cadre = new FrameLayout(this);
        f.addView(web);
        f.setOnApplyWindowInsetsListener((v, i) -> {
            Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(s.left, s.top, s.right, s.bottom);
            return WindowInsets.CONSUMED;
        });
        setContentView(f);
        ouvrirPage(false);
    }

    /** Si une modification faite par l'IA empêche l'écran de démarrer, on repart sans elles. */
    private void ouvrirPage(boolean secours) {
        vivante = false;
        web.loadUrl(SITE + "index.html" + (secours ? "?secours" : ""));
        if (!secours) ui.postDelayed(() -> { if (!vivante && !isDestroyed()) ouvrirPage(true); }, 9000);
    }

    private WebResourceResponse servir(Uri u) {
        Map<String, String> h = new HashMap<>();
        // La page, même modifiée par une IA, ne peut rien envoyer sur internet.
        h.put("Content-Security-Policy", "default-src 'self' 'unsafe-inline' 'unsafe-eval' data: blob:; connect-src 'none'; form-action 'none'; frame-src 'none'");
        h.put("Cache-Control", "no-store");
        try {
            if ("appli.local".equals(u.getHost())) {
                String p = u.getPath() == null ? "" : u.getPath();
                if (p.equals("/index.html")) return new WebResourceResponse("text/html", "utf-8", 200, "OK", h, getAssets().open("index.html"));
                if (p.matches("/idees/\\d+\\.jpg")) return new WebResourceResponse("image/jpeg", null, 200, "OK", h, new FileInputStream(new File(idees.dossier, p.substring(7))));
            }
        } catch (IOException absent) { /* 404 */ }
        return new WebResourceResponse("text/plain", "utf-8", 404, "Absent", h, new ByteArrayInputStream(new byte[0]));
    }

    private static JSONObject j(Object... kv) {
        JSONObject o = new JSONObject();
        try { for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], kv[i + 1]); } catch (JSONException e) { throw new IllegalArgumentException(e); }
        return o;
    }
    private void envoyer(JSONObject o) {
        String s = o.toString().replace("\u2028", " ").replace("\u2029", " ");
        ui.post(() -> { if (!isDestroyed()) web.evaluateJavascript("window.__pont&&__pont(" + s + ")", null); });
    }
    /** Une mesure de performance, gardée par l'écran (Réglages, Performances). */
    private void mesure(String quoi, String qui, long t0, double vit, String note) {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(m);
        envoyer(j("e", "mesure", "quoi", quoi, "qui", qui, "sec", (System.nanoTime() - t0) / 1e9, "vit", vit, "note", note, "temp", temperature(), "libre", m.availMem / 1e9));
    }
    private static String nomIA(JSONObject r) { JSONObject m = r == null ? null : r.optJSONObject("modele"); return m == null ? "" : m.optString("nom"); }

    private void erreur(Exception e) { envoyer(j("e", "erreur", "t", e.getMessage() == null ? e.toString() : e.getMessage())); }

    // ------------------------------------------------------------------ ordres venus de l'écran

    private void ordre(JSONObject o) throws Exception {
        switch (o.getString("a")) {
            case "pret": vivante = true; envoyer(j("e", "idees", "l", idees.liste())); etat(); if (enAttente != null) { Intent i = enAttente; enAttente = null; recevoir(i); } reveiller(); proposerBouche(); trier(); break;
            case "etat": etat(); break;
            case "fond": cadre.setBackgroundColor(Color.argb((int) Math.round(255 * Math.max(0, Math.min(0.96, o.getDouble("v")))), 11, 14, 16)); break;
            case "ecoute": ecouter(o); break;
            case "seul": ecoute.seul = true; break;
            case "finEcoute": if (ecoute.lacher()) envoyer(j("e", "ecoute")); break;
            case "stop": toutStopper(); break;
            case "ecrire": poser(o); break;
            case "chercher": enReseau(() -> {
                String q = o.getString("q"), n = Depot.nom(q);
                if (n != null) envoyer(Depot.fichiers(n, o.optBoolean("voix")).put("e", "fichiers"));
                else envoyer(j("e", "resultats", "q", q, "l", Depot.chercher(q)));
            }, "recherche"); break;
            case "fichiers": enReseau(() -> envoyer(Depot.fichiers(o.getString("repo"), o.optBoolean("voix")).put("e", "fichiers")), "recherche"); break;
            case "choisir": choisir(o); break;
            case "telecharger": telecharger(role(o.getString("role"))); break;
            case "enlever": enlever(role(o.getString("role"))); break;
            case "examen": examens(o.optString("role")); break;
            case "autoIA": prefs.edit().putBoolean(o.getString("k"), o.getBoolean("v")).apply(); etat(); break;
            case "revenir": { JSONObject r = role(o.getString("role")), p = r.optJSONObject("precedent"); if (p != null) { r.put("precedent", r.get("modele")).put("modele", p).put("fixe", true); garderRoles(); etat(); } break; }
            case "accorder": { String id = o.getString("role"); toutStopper(); envoyer(j("e", "pense")); auTravail(() -> {
                try { accorder(role(id)); } catch (Exception e) { if (!coupe()) { erreur(e); envoyer(j("e", "pause")); } } }); break; }
            case "consigne": role(o.getString("role")).put("consigne", o.getString("t")); garderRoles(); break;
            case "membre": roles.put(j("id", "m" + System.currentTimeMillis(), "nom", o.getString("nom"), "sert", o.getString("quand"), "quand", o.getString("quand"),
                "consigne", "Tu es le spécialiste suivant : " + o.getString("quand") + ". Réponds en français, concrètement.", "moteur", "chat", "ajoute", true)); garderRoles(); etat(); break;
            case "retirerMembre": retirerMembre(o.getString("role")); break;
            case "ajouter": startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*").putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, Math.min(50, MediaStore.getPickImagesMaxLimit())), 1); break;
            case "joindre": startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), 2); break;
            case "detacher": bitmapQuestion = null; break;
            case "changerIdee": idees.changer(o.getLong("id"), o); break;
            case "supprimerIdee": confirmer("Supprimer cette idée ?", () -> { idees.supprimer(o.getLong("id")); envoyer(j("e", "enlevee", "id", o.getLong("id"))); }); break;
            case "trier": trier(); break;
            case "ouvrir": { Uri u = Uri.parse(o.getString("u")); if ("https".equals(u.getScheme()) || "http".equals(u.getScheme())) startActivity(new Intent(Intent.ACTION_VIEW, u)); break; }
            case "copier": getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("IA", o.getString("t"))); break;
            case "partager": startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, o.getString("t")), "Envoyer à Claude")); break;
            case "vibre": vibrer(o.getJSONArray("m")); break;
            case "test": toutEteindre(); startActivity(new Intent(this, MainActivity.class)); break;
            case "recharger": ouvrirPage(false); break;
            case "oublier": synchronized (fil) { fil.clear(); } break;
            default: throw new IllegalArgumentException("Ordre inconnu : " + o.getString("a"));
        }
    }

    private void vibrer(JSONArray m) {
        android.os.Vibrator v = getSystemService(android.os.Vibrator.class);
        long[] t = new long[m.length() + 1];
        for (int i = 0; i < m.length(); i++) t[i + 1] = Math.min(400, m.optLong(i));
        v.vibrate(android.os.VibrationEffect.createWaveform(t, -1));
    }

    private boolean coupe() { return mien != tour; }
    /** Une seule IA travaille à la fois. */
    private void auTravail(Runnable r) { final int t = tour; travail.execute(() -> { mien = t; if (t == tour) r.run(); }); }

    private interface Tache { void faire() throws Exception; }
    private void enReseau(Tache t, String quoi) {
        reseau.execute(() -> { try { t.faire(); } catch (Exception e) {
            boolean coupe = e instanceof java.net.UnknownHostException || e instanceof java.net.SocketTimeoutException;
            envoyer(j("e", "rate", "quoi", quoi, "t", coupe ? "Pas de réseau." : String.valueOf(e.getMessage())));
        } });
    }
    private void confirmer(String q, Tache t) {
        new AlertDialog.Builder(this).setMessage(q).setNegativeButton("Non", null)
            .setPositiveButton("Oui", (d, w) -> { try { t.faire(); } catch (Exception e) { erreur(e); } }).show();
    }

    // ------------------------------------------------------------------ modèles

    private static String local(String repo, String f) { return repo.replace('/', '_') + "__" + f.replace('/', '_'); }
    private List<String> pieces(JSONObject m) {
        List<String> l = new ArrayList<>();
        if (m == null || m.optString("fichier").isEmpty()) return l;
        l.add(m.optString("fichier"));
        if (!m.isNull("yeux") && !m.optString("yeux").isEmpty()) l.add(m.optString("yeux"));
        return l;
    }
    private boolean fini(String n) { return (prefs.getBoolean("ok:" + n, false) || anciens.getBoolean("ok:" + n, false)) && new File(dossier, n).exists(); }
    private boolean pret(JSONObject r) {
        JSONObject m = r == null ? null : r.optJSONObject("modele");
        List<String> p = pieces(m);
        if (p.isEmpty()) return false;
        for (String f : p) if (!fini(local(m.optString("repo"), f))) return false;
        return true;
    }

    private JSONObject statut(JSONObject r) {
        JSONObject m = r.optJSONObject("modele");
        String mo = r.optString("moteur");
        if (!mo.equals("chat") && !mo.equals("voix")) return j("etat", mo);
        if (pret(r)) {
            double go = 0;
            for (String f : pieces(m)) go += new File(dossier, local(m.optString("repo"), f)).length() / 1e9;
            return j("etat", "pret", "go", go);
        }
        double fait = 0, total = 0; boolean cours = false, rate = false, attend = false;
        for (String f : pieces(m)) {
            String n = local(m.optString("repo"), f);
            if (fini(n)) { fait += new File(dossier, n).length() / 1e9; continue; }
            long id = prefs.getLong("dl:" + n, -1);
            if (id < 0) continue;
            try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                if (c == null || !c.moveToFirst()) { rate = true; continue; }
                int s = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                fait += Math.max(0, c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))) / 1e9;
                total += Math.max(0, c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))) / 1e9;
                if (s == DownloadManager.STATUS_SUCCESSFUL) prefs.edit().putBoolean("ok:" + n, true).apply();
                else if (s == DownloadManager.STATUS_FAILED) rate = true;
                else { cours = true; attend |= s == DownloadManager.STATUS_PAUSED; }
            }
        }
        if (pret(r)) return j("etat", "pret", "go", fait);
        return j("etat", rate ? "rate" : cours ? attend ? "attend" : "charge" : "absent", "fait", fait, "go", m == null ? 0 : Math.max(total, m.optDouble("go", 0)));
    }

    private void etat() {
        JSONArray l = new JSONArray();
        try {
            for (int i = 0; i < roles.length(); i++) {
                JSONObject r = new JSONObject(roles.getJSONObject(i).toString());
                JSONObject m = r.optJSONObject("modele");
                if (m != null && note(r.getString("id"), m) != null) r.put("note", note(r.getString("id"), m));
                if (m != null && examenPour(r)) { JSONArray v = new JSONArray(); for (JSONObject x : candidates(roles.getJSONObject(i))) { JSONObject n = note(r.getString("id"), x); if (n != null) v.put(n); } r.put("notes", v); r.put("examen", true); }
                if (m != null) { JSONObject a = accord(m.optString("repo") + "/" + m.optString("fichier")); if (a.has("vit")) r.put("accord", a); }
                l.put(r.put("s", statut(r)));
            }
        } catch (JSONException e) { erreur(e); return; }
        envoyer(j("e", "etat", "roles", l, "libre", dossier.getUsableSpace() / 1e9, "temp", temperature(), "autoIA", prefs.getBoolean("autoIA", true), "autoExamen", prefs.getBoolean("autoExamen", true)));
    }
    private boolean examenPour(JSONObject r) { try { return sujets().has(r.getString("id")); } catch (Exception e) { return false; } }

    private void choisir(JSONObject o) throws Exception {
        JSONObject r = role(o.getString("role"));
        if (pret(r)) r.put("precedent", r.get("modele"));
        r.remove("fixe");
        r.put("modele", j("nom", o.getString("nom"), "repo", o.getString("repo"), "fichier", o.optString("fichier"), "yeux", o.isNull("yeux") ? "" : o.optString("yeux"), "go", o.optDouble("go", 0)));
        garderRoles();
        if (o.optBoolean("prendre", true)) telecharger(r); else etat();
    }

    private void telecharger(JSONObject r) {
        if (pret(r)) { etat(); return; }
        enReseau(() -> {
            JSONObject m = r.getJSONObject("modele");
            boolean aVoix = r.optString("moteur").equals("voix");
            if (m.optString("fichier").isEmpty() || !m.has("go")) {     // on demande au dépôt quel fichier prendre
                JSONObject f = Depot.fichiers(m.getString("repo"), aVoix);
                if (m.optString("fichier").isEmpty()) {
                    m.put("fichier", f.getJSONObject("choix").getString("f"));
                    if (!f.isNull("yeux")) m.put("yeux", f.getJSONObject("yeux").getString("f"));
                    m.put("go", f.getJSONObject("choix").getDouble("go") + (f.isNull("yeux") ? 0 : f.getJSONObject("yeux").getDouble("go")));
                }
                garderRoles();
            }
            double go = m.optDouble("go", 3.2);
            if (go > 8) throw new IOException(String.format(Locale.FRANCE, "Trop gros pour ce téléphone (%.1f Go). Prends moins de 7 Go.", go));
            if (dossier.getUsableSpace() / 1e9 < go + 2) throw new IOException(String.format(Locale.FRANCE, "Pas assez de place : il faut %.0f Go libres.", Math.ceil(go + 2)));
            for (String f : pieces(m)) {
                String n = local(m.getString("repo"), f);
                if (fini(n)) continue;
                long id = prefs.getLong("dl:" + n, -1);
                if (id >= 0) { if (enCours(id)) continue; dm.remove(id); }
                new File(dossier, n).delete();
                id = dm.enqueue(new DownloadManager.Request(Uri.parse(Depot.HF + m.getString("repo") + "/resolve/main/" + Uri.encode(f, "/")))
                    .setTitle(r.getString("nom") + " · " + m.optString("nom")).setAllowedOverMetered(true)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setDestinationUri(Uri.fromFile(new File(dossier, n))));
                prefs.edit().putLong("dl:" + n, id).remove("ok:" + n).apply();
            }
            ui.post(this::etat);
        }, "telechargement");
    }
    private boolean enCours(long id) {
        try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
            return c != null && c.moveToFirst() && (c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                & (DownloadManager.STATUS_PENDING | DownloadManager.STATUS_RUNNING | DownloadManager.STATUS_PAUSED)) != 0;
        }
    }

    private void enlever(JSONObject r) {
        JSONObject m = r.optJSONObject("modele");
        if (m == null) return;
        String autre = "";
        for (int i = 0; i < roles.length(); i++) {
            JSONObject x = roles.optJSONObject(i), y = x.optJSONObject("modele");
            if (x != r && y != null && y.optString("repo").equals(m.optString("repo")) && y.optString("fichier").equals(m.optString("fichier"))) autre = x.optString("nom");
        }
        confirmer("Effacer " + m.optString("nom") + " du téléphone ?" + (autre.isEmpty() ? "" : " « " + autre + " » s'en sert aussi."), () -> {
            toutEteindre();
            for (String f : pieces(m)) {
                String n = local(m.optString("repo"), f);
                long id = prefs.getLong("dl:" + n, -1);
                if (id >= 0) dm.remove(id);
                new File(dossier, n).delete();
                prefs.edit().remove("dl:" + n).remove("ok:" + n).apply();
                anciens.edit().remove("ok:" + n).remove("dl:" + n).apply();
            }
            etat();
        });
    }

    private void retirerMembre(String id) {
        JSONObject r = role(id);
        if (r == null || !r.optBoolean("ajoute")) return;
        confirmer("Retirer « " + r.optString("nom") + " » de l'équipe ? Son IA reste sur le téléphone.", () -> {
            for (int i = 0; i < roles.length(); i++) if (roles.getJSONObject(i) == r) { roles.remove(i); break; }
            garderRoles(); envoyer(j("e", "membreRetire")); etat();
        });
    }

    // ------------------------------------------------------------------ faire tourner une IA

    /** Le cerveau reste en mémoire ; un seul spécialiste à la fois à côté. */
    private Moteur charger(JSONObject r) throws Exception {
        // La bouche ne fait jamais la queue derrière le cerveau.
        synchronized (r.getString("id").equals("bouche") ? bouche : cerveau) { return charger0(r); }
    }
    /** La bouche et le cerveau calculent en même temps : ils se partagent les cœurs au lieu de se gêner. */
    private int fils(int n, boolean b, boolean c) {
        int k = Runtime.getRuntime().availableProcessors();
        // Plus de calculs que de cœurs, et tout devient dix fois plus lent : à deux, 3 cœurs chacun sur 8.
        if (b || c && pret(role("bouche"))) n = Math.min(n, k * 3 / 8);
        return Math.max(1, Math.min(n, k - 1));
    }
    private Moteur charger0(JSONObject r) throws Exception {
        if (temperature() > TEMP_MAX - 1) throw new IOException("Téléphone trop chaud, laisse-le refroidir un peu.");
        JSONObject m = r.getJSONObject("modele");
        String cle = m.getString("repo") + "/" + m.getString("fichier");
        boolean b = r.getString("id").equals("bouche");
        if (b && cle.equals(chargeB) && bouche.actif()) return bouche;
        if (cle.equals(chargeC) && cerveau.actif()) return cerveau;
        if (cle.equals(chargeE) && expert.actif()) return expert;
        boolean c = r.getString("id").equals("cerveau");
        File f = new File(dossier, local(m.getString("repo"), m.getString("fichier")));
        String y = m.isNull("yeux") ? "" : m.optString("yeux");
        File fy = y.isEmpty() ? null : new File(dossier, local(m.getString("repo"), y));
        if (b) { bouche.arreter(); chargeB = null; } else if (c) { cerveau.arreter(); chargeC = null; } else { expert.arreter(); chargeE = null; }
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(mi);
        if (mi.availMem < f.length() * 1.35 + 1.2e9) { if (c || b) { expert.arreter(); chargeE = null; } else { cerveau.arreter(); chargeC = null; } }
        if (!b) envoyer(j("e", "charge", "nom", r.getString("nom")));
        File tmp = new File(getCacheDir(), b ? "b" : c ? "c" : "x"); tmp.mkdirs();
        Moteur q = b ? bouche : c ? cerveau : expert;
        q.places = c ? 2 : 1;
        JSONObject a = accord(cle);
        File devin = a.optBoolean("devin") && pret(role("cerveau")) ? fichierCerveau() : null;
        long t0 = System.nanoTime();
        try { q.demarrer(getApplicationInfo().nativeLibraryDir, f, devin == null ? fy : null, a.isNull("puce") ? null : a.optString("puce"), fils(a.optInt("fils", 6), b, c), devin, tmp); }
        catch (Exception e) {
            String l = q.journal();
            throw new IOException(m.optString("nom") + " ne démarre pas : " + e.getMessage() + "\n" + l.substring(Math.max(0, l.length() - 500)));
        }
        if (b) chargeB = cle; else if (c) chargeC = cle; else chargeE = cle;
        mesure("réveil", nomIA(r), t0, 0, "");
        // Les consignes fixes sont lues d'avance : la première phrase n'attend pas.
        try {
            if (b) q.discuter(new JSONArray().put(j("role", "system", "content", caractere(prefs.getInt("humour", 50), prefs.getInt("franchise", 90), prefs.getString("repris", "")))).put(j("role", "user", "content", "Salut")), 1, 0, null, null);
            if (c) aiguiller(q, "Salut");
        } catch (Exception tantPis) { /* seulement une avance */ }
        return q;
    }

    private static JSONObject schema(Object... kv) throws JSONException {
        JSONObject p = new JSONObject(); JSONArray q = new JSONArray();
        for (int i = 0; i < kv.length; i += 2) { p.put((String) kv[i], kv[i + 1]); q.put(kv[i]); }
        return j("type", "object", "properties", p, "required", q, "additionalProperties", false);
    }
    private JSONObject remplir(Moteur m, String consigne, Object message, JSONObject schema, int max) throws Exception { return remplir(m, consigne, message, schema, max, 0); }
    private JSONObject remplir(Moteur m, String consigne, Object message, JSONObject schema, int max, int place) throws Exception {
        JSONArray a = new JSONArray().put(j("role", "system", "content", consigne)).put(j("role", "user", "content", message));
        String s = m.discuter(a, max, 0.1, schema, null, place).texte;
        if (coupe()) throw new Coupe();
        int i = s.indexOf('{'), k = s.lastIndexOf('}');
        if (i < 0 || k < i) throw new IOException("L'IA n'a pas répondu dans le bon format.");
        return new JSONObject(s.substring(i, k + 1));
    }
    private static final class Coupe extends IOException { }
    private static final JSONObject TXT = j("type", "string"), NB = j("type", "integer");

    /** Choisit le membre. Même méthode que le banc d'essai (banc/essai.py). */
    private String evident(String t) throws JSONException {
        String b = t.trim().toLowerCase(Locale.FRANCE).replace('’', '\'');
        JSONArray e = consignes.getJSONArray("evident");
        for (int i = 0; i < e.length(); i++) if (java.util.regex.Pattern.compile(e.getJSONArray(i).getString(0)).matcher(b).find()) return e.getJSONArray(i).getString(1);
        return "";
    }

    /** « Comment on dit X en Y » : la langue et le texte se lisent sans IA. Null si ce n'est pas clair. */
    private JSONObject aTraduire(String t) throws JSONException {
        JSONObject l = consignes.getJSONObject("langues");
        t = t.replace('’', '\'');
        for (java.util.Iterator<String> i = l.keys(); i.hasNext(); ) {
            String k = i.next();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\\s*(,\\s*)?\\b(en|vers l'|vers le|dans la langue)\\s*" + k + "\\b").matcher(t);
            if (!m.find()) continue;
            String x = (t.substring(0, m.start()) + " " + t.substring(m.end())).trim();
            x = java.util.regex.Pattern.compile("(?i)" + consignes.getString("trad")).matcher(x).replaceFirst("").replaceAll("^[\\s:,«\"]+|[\\s»\"]+$", "");
            if (t.toLowerCase(Locale.FRANCE).matches("(?s).*(comment|on dit|se dit).*")) x = x.replaceAll("\\s*\\?+$", "");
            return x.isEmpty() ? null : j("langue", l.getString(k), "texte", x);
        }
        return null;
    }

    private String aiguiller(Moteur m, String t) throws Exception {
        StringBuilder s = new StringBuilder(); JSONArray ids = new JSONArray();
        for (int i = 0; i < roles.length(); i++) {
            JSONObject r = roles.getJSONObject(i);
            if (!r.has("quand")) continue;
            s.append("- ").append(r.getString("id")).append(" : ").append(r.getString("quand")).append('\n');
            ids.put(r.getString("id"));
        }
        ids.put("tache").put("idee").put("modifier").put("accorder");
        return remplir(m, consignes.getString("aiguillage").replace("{membres}", s.toString().trim()), "Message : " + t,
            schema("membre", j("type", "string", "enum", ids)), 30, 1).getString("membre");
    }

    // ------------------------------------------------------------------ conversation

    private void poser(JSONObject o) {
        String t = o.optString("t").trim();
        if (t.isEmpty()) return;
        toutStopper(); continu = o.optBoolean("continu"); parle = o.optBoolean("parle", true);
        final String image = bitmapQuestion; bitmapQuestion = null;
        prefs.edit().putInt("humour", o.optInt("humour", 50)).putInt("franchise", o.optInt("franchise", 90)).putString("repris", repris(o)).apply();
        envoyer(j("e", "toi", "t", t));
        auTravail(() -> {
            try { repondre(t, o, image); }
            catch (Exception e) { if (!coupe()) { continu = false; erreur(e); envoyer(j("e", "pause")); } }
        });
    }

    private void repondre(String t, JSONObject o, String image) throws Exception {
        envoyer(j("e", "pense"));
        JSONObject c = role("cerveau");
        String qui = o.optString("role");
        String b = t.toLowerCase(Locale.FRANCE);
        if (qui.isEmpty() && image != null) qui = pret(role("voir")) ? "voir" : "cerveau";
        if (qui.isEmpty()) qui = evident(t);
        if (!pret(c) && qui.isEmpty()) throw new IOException("Il me faut un cerveau. Ouvre IA, Cerveau, puis Télécharger.");
        if (qui.equals("bouche")) qui = "cerveau";
        if (image == null && b.matches("(?s)^\\W*(dis[- ]moi )?(il est quelle heure|quelle heure (il est|est-il)|on est quel jour|quel jour (on est|sommes-nous)|on est le combien).{0,12}$")) {
            dire(new SimpleDateFormat(b.contains("heure") ? "'Il est' H 'h' mm" : "'On est' EEEE d MMMM", Locale.FRANCE).format(new Date()) + ".", "bouche"); return;
        }
        boolean rapide = image == null && pret(role("bouche"));
        if (qui.isEmpty()) {
            // La bouche prépare sa réponse pendant que le cerveau décide qui travaille.
            Feu feu = null; java.util.concurrent.Future<?> f = null;
            if (rapide) { final Feu x = feu = new Feu(); f = aCote.submit(() -> { bavarder(t, o, x); return null; }); }
            try { Moteur k = charger(c); long t0 = System.nanoTime(); qui = aiguiller(k, t); mesure("choix", nomIA(c), t0, 0, qui); }
            catch (Exception e) { if (feu == null || coupe()) { if (feu != null) feu.etat = 2; throw e; } qui = "cerveau"; }
            if (feu != null) {
                feu.etat = qui.equals("cerveau") ? 1 : 2;
                if (feu.etat == 1) { try { f.get(); } catch (java.util.concurrent.ExecutionException e) { throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e; } return; }
                bouche.couper();
                if (feu.parle) { voix.stop(); restePhrases = 0; }
            }
        } else if (rapide && qui.equals("cerveau")) { bavarder(t, o, null); return; }
        if (coupe()) throw new Coupe();

        if (qui.equals("tache")) {
            JSONObject a = remplir(charger(c), consignes.getString("tache"), "Message : " + t, schema("titre", TXT, "jour", NB, "heure", NB), 80);
            dater(a, b);
            envoyer(a.put("e", "tache")); dire("C'est noté : " + a.optString("titre") + ".", "cerveau"); return;
        }
        if (qui.equals("idee")) {
            JSONObject a = remplir(charger(c), consignes.getString("idee").replace("{cats}", idees.categories()), "Idée : " + t, schema("nom", TXT, "categorie", TXT, "description", TXT), 200);
            envoyer(j("e", "idee", "i", idees.ajouter(a.optString("nom"), a.optString("categorie"), t, "", null)));
            dire("Gardée dans " + a.optString("categorie") + " : " + a.optString("nom") + ".", "cerveau"); return;
        }
        if (qui.equals("accorder")) { accorder(null); return; }
        if (qui.equals("modifier")) { modifier(t, o.optString("reglages", "{}")); return; }

        JSONObject r = role(qui);
        if (r == null || !pret(r)) {
            if (r != null) envoyer(j("e", "manque", "role", qui, "nom", r.optString("nom")));
            if (!pret(c)) throw new IOException("« " + (r == null ? qui : r.optString("nom")) + " » n'a pas encore d'IA. Ouvre IA pour la télécharger.");
            if (o.optString("role").equals(qui) && !qui.isEmpty() || qui.equals("libre"))
                throw new IOException("« " + r.optString("nom") + " » n'a pas encore d'IA. Ouvre IA pour la télécharger.");
            r = c;
        }
        Moteur m;
        if (r.getString("id").equals("traduire")) {
            JSONObject a = aTraduire(t);
            if (a == null) a = pret(c) ? remplir(charger(c), consignes.getString("traduire"), "Message : " + t, schema("langue", TXT, "texte", TXT), 600) : j("langue", "English", "texte", t);
            m = charger(r);
            JSONArray l = new JSONArray().put(j("role", "user", "content", consignes.getString("traduction").replace("{langue}", a.optString("langue")).replace("{texte}", a.optString("texte"))));
            parole(m, l, r, t, 900, 0.3);
            return;
        }
        // Une phrase toute prête, dite tout de suite, pendant que l'expert se réveille et réfléchit.
        String avant = "";
        JSONArray am = consignes.getJSONObject("amorces").optJSONArray(qui);
        if (r != c && am != null) {
            avant = am.getString((int) (Math.random() * am.length()));
            restePhrases = 1; lire(avant); envoyer(j("e", "mot", "t", avant, "qui", r.optString("nom")));
        }
        m = charger(r);
        JSONArray l = new JSONArray();
        String s = consignes.getString("cerveau") + "\n" + consignes.getString("caractere").replace("{h}", "" + o.optInt("humour", 50)).replace("{f}", "" + o.optInt("franchise", 90))
            + "\nNous sommes le " + new SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", Locale.FRANCE).format(new Date()) + ".";
        if (!r.optString("consigne").isEmpty()) s = r.optString("consigne") + "\nParle français, tutoie. N'invente ni chiffre ni prix : dis quand c'est une estimation."
            + (r == c ? "\n" + s : "");
        // Ce que l'appli sait du téléphone, donné seulement quand la question en parle.
        if (b.matches("(?s).*(\\broot|kernel ?su|shizuku|débogage|debogage|bootloader|termux|snapdragon|adreno|hexagon|\\bnpu\\b|\\bgpu\\b|\\bpuce\\b|vulkan|opencl).*")) s += "\n\n" + actif("savoir.md");
        if (!o.optString("contexte").isEmpty()) s += "\n\nCe que tu sais de lui :\n" + o.optString("contexte");
        if (!avant.isEmpty()) s += "\n\n" + consignes.getString("suite").replace("{dit}", avant);
        l.put(j("role", "system", "content", s));
        synchronized (fil) { for (int i = r == c ? 0 : Math.max(0, fil.size() - 6); i < fil.size(); i++) l.put(fil.get(i)); }
        Object q = t;
        if (image != null) q = new JSONArray().put(j("type", "image_url", "image_url", j("url", "data:image/jpeg;base64," + image))).put(j("type", "text", "text", t));
        l.put(j("role", "user", "content", q));
        parole(m, l, r, t, r == c ? 350 : 1600, r == c ? 0.6 : 0.4, null, avant);
    }

    /** L'heure et le jour dits clairement se lisent sans IA : jamais d'erreur là-dessus. */
    private static void dater(JSONObject a, String b) throws JSONException {
        java.util.regex.Matcher h = java.util.regex.Pattern.compile("\\b(?:à|vers|pour) (\\d{1,2}) ?(?:h\\b|h\\d|heures?)").matcher(b);
        if (h.find() && Integer.parseInt(h.group(1)) < 24) { int n = Integer.parseInt(h.group(1)); a.put("heure", n < 12 && b.matches("(?s).*(ce soir|du soir|après-midi).*") ? n + 12 : n); }
        else if (b.contains("à midi")) a.put("heure", 12);
        if (b.matches("(?s).*(après-demain|la semaine prochaine|\\b(lundi|mardi|mercredi|jeudi|vendredi|samedi|dimanche)\\b).*")) a.put("jour", 2);
        else if (b.contains("demain")) a.put("jour", 1);
        else if (b.matches("(?s).*(aujourd|ce soir|ce matin|cet après-midi|tout à l'heure).*")) a.put("jour", 0);
        String t = a.optString("titre").replaceFirst("(?i)^(rappelle|fais)-moi (penser )?(de |d'|à )", "");
        if (!t.isEmpty()) a.put("titre", t.substring(0, 1).toUpperCase(Locale.FRANCE) + t.substring(1));
    }

    /** etat 0 : on attend le cerveau ; 1 : parle ; 2 : tais-toi, un autre s'en charge. */
    private static final class Feu { volatile int etat; volatile boolean parle; final long limite = System.nanoTime() + 1200000000L; }

    private String repris(JSONObject o) { for (String l : o.optString("contexte").split("\n")) if (l.startsWith("Il t'a déjà repris")) return l; return ""; }
    private String caractere(int humour, int franchise, String repris) throws JSONException {
        return consignes.getString("bouche") + (humour > 65 ? " Tu as de l'humour." : "") + (franchise > 60 ? " Tu dis franchement ce qui ne va pas." : "") + (repris.isEmpty() ? "" : "\n" + repris);
    }

    /** Du tac au tac. Les notes ne sont jointes que si la question en parle : moins à lire, plus vite dit. */
    private void bavarder(String t, JSONObject o, Feu feu) throws Exception {
        String b = t.toLowerCase(Locale.FRANCE);
        StringBuilder n = new StringBuilder();
        if (b.matches("(?s).*(à faire|tâche|aujourd|demain|ce soir|ce matin|journée|semaine|heure|date|quel jour|planning|agenda|liste|projet|rappel|prévu|avance).*")) {
            n.append(new SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", Locale.FRANCE).format(new Date()));
            for (String l : o.optString("contexte").split("\n")) if (l.startsWith("Tâches") || l.startsWith("Projets")) n.append(". Ses ").append(l.substring(0, 1).toLowerCase(Locale.FRANCE)).append(l.substring(1));
        }
        if (b.matches("(?s).*(\\bça\\b|cette|celle|celui|idée|\\bl[ae]\\b.{0,20}écran).*")) for (String l : o.optString("contexte").split("\n")) if (l.startsWith("Idée affichée")) n.append(n.length() > 0 ? ". " : "").append(l);
        String q = n.length() == 0 ? t : "[" + n + "]\n" + t;
        JSONObject r = role("bouche");
        Moteur m = charger(r);
        JSONArray l = new JSONArray().put(j("role", "system", "content", caractere(o.optInt("humour", 50), o.optInt("franchise", 90), repris(o))));
        synchronized (fil) { for (JSONObject x : fil) l.put(x); }
        parole(m, l.put(j("role", "user", "content", q)), r, q, 160, 0.4, feu, "");
    }

    /** Affiche au fil de l'eau et lit chaque phrase dès qu'elle est finie. */
    private void parole(Moteur m, JSONArray l, JSONObject r, String question, int max, double chaleur) throws Exception { parole(m, l, r, question, max, chaleur, null, ""); }
    private void parole(Moteur m, JSONArray l, JSONObject r, String question, int max, double chaleur, Feu feu, String avant) throws Exception {
        final int[] lu = {0};
        final long[] der = {0};
        final boolean code = r.optString("id").equals("coder");
        if (avant.isEmpty() && feu == null) restePhrases = 1;  // retenu jusqu'à la fin du texte
        final String tete = avant.isEmpty() ? "" : avant + "\n";
        String nom = r.optString("nom");
        final long debut = System.nanoTime();
        final double[] premier = {0};
        Moteur.Reponse x = m.discuter(l, max, chaleur, null, tout -> {
            if (premier[0] == 0) premier[0] = (System.nanoTime() - debut) / 1e9;
            if (coupe()) return;
            if (feu != null && !feu.parle) {
                if (feu.etat == 2) throw new Coupe();
                if (feu.etat == 0 && System.nanoTime() < feu.limite) return;
                feu.parle = true; restePhrases = 1;
            } else if (feu != null && feu.etat == 2) throw new Coupe();
            long t = System.nanoTime();
            if (t - der[0] > 60e6) { der[0] = t; envoyer(j("e", "mot", "t", tete + tout, "qui", nom)); }
            if (code) return;
            for (int i = lu[0] + (lu[0] == 0 ? 10 : 25); i < tout.length() - 1; i++)
                if (".!?\n".indexOf(tout.charAt(i)) >= 0 && Character.isWhitespace(tout.charAt(i + 1))) { lire(tout.substring(lu[0], i + 1)); lu[0] = i + 1; i = lu[0] + 25; }
        });
        if (coupe()) throw new Coupe();
        if (feu != null && !feu.parle) {                       // réponse prête avant la décision du cerveau
            while (feu.etat == 0 && System.nanoTime() < feu.limite && !coupe()) Thread.sleep(10);
            if (feu.etat == 2 || coupe()) throw new Coupe();
            feu.parle = true; restePhrases = 1;
        }
        if (x.texte.isEmpty()) throw new IOException(r.optString("nom") + " n'a rien répondu.");
        synchronized (fil) { fil.add(j("role", "user", "content", question)); fil.add(j("role", "assistant", "content", x.texte.length() > 1500 ? x.texte.substring(0, 1500) : x.texte)); if (fil.size() > 16) fil.subList(0, 8).clear(); }   // par paquets : sinon l'IA relit tout à chaque phrase
        mesure("réponse", nomIA(r), debut, x.motsSec, String.format(Locale.FRANCE, "1er mot %.1f s", premier[0]));
        envoyer(j("e", "fin", "t", tete + x.texte, "qui", nom, "sec", x.totalSec, "vit", x.motsSec));
        if (code) lire("C'est prêt, le code est à l'écran."); else if (lu[0] < x.texte.length()) lire(x.texte.substring(lu[0]));
        phraseFinie();
    }

    private void dire(String t, String qui) {
        restePhrases = 1;
        envoyer(j("e", "fin", "t", t, "qui", role(qui).optString("nom"), "sec", 0, "vit", 0));
        lire(t); phraseFinie();
    }

    private volatile boolean parle = true;
    private void lire(String s) {
        s = s.replaceAll("[*_#`>|]", "").trim();
        if (!parle || !voixPrete || s.isEmpty() || coupe() || !voixHorsLigne()) return;
        synchronized (this) { restePhrases++; }
        if (finParole > 0) { mesure("silence avant ma voix", "", finParole, 0, ""); finParole = 0; }
        if (voix.speak(s, TextToSpeech.QUEUE_ADD, null, "p" + System.nanoTime()) != TextToSpeech.SUCCESS) phraseFinie();
    }
    private void phraseFinie() {
        synchronized (this) { if (restePhrases <= 0 || --restePhrases > 0) return; }
        envoyer(j("e", "pause"));
        if (!continu) ui.post(this::trier);
        if (continu) ui.post(() -> { if (continu && attenteMicro != null) try { ecouter(attenteMicro); } catch (Exception e) { erreur(e); } });
    }

    private void toutEteindre() { cerveau.arreter(); expert.arreter(); bouche.arreter(); oreille.arreter(); chargeC = chargeE = chargeB = null; }

    private void toutStopper() {
        activite = System.currentTimeMillis();
        tri = false;
        tour++; continu = false; restePhrases = 0;
        ecoute.arreter(false); voix.stop(); cerveau.couper(); expert.couper(); bouche.couper();
    }

    /** L'IA change l'appli. Petites questions successives : les petits modèles s'y trompent bien moins. */
    private void modifier(String t, String reglages) throws Exception {
        JSONObject r = pret(role("coder")) ? role("coder") : role("cerveau");
        Moteur m = charger(r);
        String q = "Demande : " + t;
        JSONObject a = remplir(m, consignes.getString("modifier"), q, schema("genre", choix("reglage", "style", "bouton", "autre"), "nom", TXT), 80);
        JSONObject out = j("e", "module", "demande", t, "nom", a.optString("nom"), "reglages", new JSONObject(), "css", "", "js", "");
        switch (a.getString("genre")) {
            case "reglage": {
                JSONObject x = remplir(m, consignes.getString("mod_reglage").replace("{S}", reglages), q,
                    schema("cle", choix("taille", "fil", "glitch", "sombre", "humour", "franchise", "son", "vibre", "tele", "parle"), "valeur", j("type", "integer", "minimum", 0, "maximum", 100)), 50);
                out.put("reglages", j(x.getString("cle"), x.getInt("valeur"))); break; }
            case "style": {
                JSONObject x = remplir(m, consignes.getString("mod_style"), q, schema("element", choix("menu", "haut", "notification", "boule", "fiche", "titres", "texte", "boutons", "verre"), "css", TXT), 200);
                out.put("css", Style.regle(x.getString("element"), x.getString("css"))); break; }
            case "bouton": {
                JSONObject x = remplir(m, consignes.getString("mod_bouton"), q, schema("texte", TXT, "action", choix("page", "tache", "demander"),
                    "page", choix("projets", "faire", "planifier", "perso", "ia", "discussion", "reglages", "aucune"), "valeur", TXT), 120);
                boolean page = x.getString("action").equals("page") && !x.getString("page").equals("aucune");
                String f = page ? "page" : x.getString("action").equals("tache") ? "tache" : "demander", v = page ? x.getString("page") : x.getString("valeur").isEmpty() ? x.getString("texte") : x.getString("valeur");
                out.put("js", "Appli.bouton(" + JSONObject.quote(x.getString("texte")) + ",()=>Appli." + f + "(" + JSONObject.quote(v) + "))"); break; }
            default: out.put("js", remplir(m, consignes.getString("mod_autre"), q, schema("js", TXT), 900).getString("js"));
        }
        envoyer(out);
        envoyer(j("e", "pause"));
    }
    private static JSONObject choix(String... v) { return j("type", "string", "enum", new JSONArray(java.util.Arrays.asList(v))); }

    // ------------------------------------------------------------------ examen : la même épreuve pour chaque IA

    private JSONObject examen;
    private long activite = System.currentTimeMillis();     // dernière fois que l'utilisateur s'est servi de l'appli

    private JSONObject sujets() throws Exception { if (examen == null) examen = new JSONObject(actif("examen.json")); return examen; }
    private static String cleDe(JSONObject m) { return m.optString("repo") + "/" + m.optString("fichier"); }
    private int versionAppli() { try { return (int) getPackageManager().getPackageInfo(getPackageName(), 0).getLongVersionCode(); } catch (Exception e) { return 0; } }
    private JSONObject note(String role, JSONObject m) { try { return new JSONObject(prefs.getString("note:" + role + "|" + cleDe(m), "")); } catch (JSONException e) { return null; } }
    /** À refaire après une mise à jour de l'appli ou un changement de l'épreuve. */
    private boolean aJour(JSONObject n) throws Exception { return n != null && n.optInt("appli") == versionAppli() && n.optInt("epreuve") == sujets().optInt("version"); }

    /** Les IA déjà sur le téléphone qui pourraient tenir ce rôle, la titulaire en premier. */
    private List<JSONObject> candidates(JSONObject r) {
        List<JSONObject> l = new ArrayList<>(); List<String> vus = new ArrayList<>();
        String id = r.optString("id");
        List<JSONObject> tous = new ArrayList<>();
        tous.add(r.optJSONObject("modele")); tous.add(r.optJSONObject("precedent"));
        if (!id.equals("libre")) for (int i = 0; i < roles.length(); i++) { JSONObject x = roles.optJSONObject(i); if (x.optString("moteur").equals("chat") && !x.optString("id").equals("bouche")) { tous.add(x.optJSONObject("modele")); tous.add(x.optJSONObject("precedent")); } }
        for (JSONObject m : tous) {
            if (m == null || vus.contains(cleDe(m)) || !pret(j("modele", m))) continue;
            boolean titulaire = !l.isEmpty() ? false : m == r.optJSONObject("modele");
            if (!titulaire && id.equals("cerveau") && new File(dossier, local(m.optString("repo"), m.optString("fichier"))).length() > 2.2e9) continue;
            if (!titulaire && id.equals("voir") && (m.isNull("yeux") || m.optString("yeux").isEmpty())) continue;
            vus.add(cleDe(m)); l.add(m);
        }
        return l;
    }

    private JSONObject passer(JSONObject r, JSONObject m) throws Exception {
        String id = r.getString("id");
        JSONArray q = sujets().getJSONArray(id);
        Moteur k = charger(j("id", "examen", "nom", m.optString("nom"), "modele", m));
        int juste = 0; List<Double> temps = new ArrayList<>(); double vit = 0; int nv = 0; JSONArray rates = new JSONArray();
        for (int i = 0; i < q.length(); i++) {
            if (coupe()) throw new Coupe();
            if (temperature() > TEMP_MAX - 2) throw new IOException("Examen arrêté : téléphone chaud.");
            envoyer(j("e", "pas", "t", r.getString("nom") + ", " + m.optString("nom") + "\nquestion " + (i + 1) + " sur " + q.length()));
            JSONArray s = q.getJSONArray(i); String sujet = s.getString(0), rep; boolean ok;
            long t0 = System.nanoTime();
            if (id.equals("cerveau")) { rep = aiguiller(k, sujet); ok = rep.equals(s.getString(1)); }
            else {
                Object c = sujet; int max = 220;
                if (id.equals("traduire")) { String[] d = sujet.split("\\|", 2); c = consignes.getString("traduction").replace("{langue}", d[0]).replace("{texte}", d[1]); max = 60; }
                if (id.equals("voir")) { c = new JSONArray().put(j("type", "image_url", "image_url", j("url", "data:image/jpeg;base64," + Idees.jpeg64(dessin(sujet))))).put(j("type", "text", "text", "Quelle est la forme et quelle est sa couleur ? Réponds en français, en une phrase.")); max = 60; }
                Moteur.Reponse x = k.discuter(new JSONArray().put(j("role", "user", "content", c)), max, 0, null, null);
                if (coupe()) throw new Coupe();
                rep = x.texte; ok = true;
                for (int n = 1; n < s.length(); n++) ok &= java.util.regex.Pattern.compile("(?is)" + s.getString(n)).matcher(rep).find();
                if (x.motsSec > 0) { vit += x.motsSec; nv++; }
            }
            temps.add((System.nanoTime() - t0) / 1e9);
            if (ok) juste++; else rates.put(sujet.replace('|', ' '));
        }
        java.util.Collections.sort(temps);
        JSONObject n = j("ia", m.optString("nom"), "juste", juste, "total", q.length(), "sec", temps.get(temps.size() / 2), "vit", nv == 0 ? 0 : vit / nv, "temp", temperature(),
            "rates", rates, "appli", versionAppli(), "epreuve", sujets().optInt("version"), "le", System.currentTimeMillis());
        prefs.edit().putString("note:" + id + "|" + cleDe(m), n.toString()).apply();
        return n;
    }

    /** Une forme de couleur, dessinée sur place : la bonne réponse est connue d'avance. */
    private static Bitmap dessin(String s) {
        Bitmap b = Bitmap.createBitmap(448, 448, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas g = new android.graphics.Canvas(b); g.drawColor(Color.WHITE);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(s.startsWith("rouge") ? 0xFFD02020 : s.startsWith("bleu") ? 0xFF2040D0 : s.startsWith("vert") ? 0xFF20A040 : 0xFFF0C818);
        if (s.endsWith("rond")) g.drawCircle(224, 224, 130, p);
        else if (s.endsWith("carre")) g.drawRect(104, 104, 344, 344, p);
        else { android.graphics.Path t = new android.graphics.Path(); t.moveTo(224, 80); t.lineTo(364, 340); t.lineTo(84, 340); t.close(); g.drawPath(t, p); }
        return b;
    }

    private static double part(JSONObject n) { return n.optDouble("juste") / Math.max(1, n.optInt("total")); }
    /** Nettement plus juste sans être deux fois plus lente, ou aussi juste et nettement plus rapide. */
    private static boolean mieux(JSONObject n, JSONObject t) {
        double a = part(n), b = part(t), x = n.optDouble("sec"), y = t.optDouble("sec");
        return a >= b + 0.1 && x <= Math.max(3, y * 2) || a >= b && x <= y * 0.7;
    }

    /** Fait passer l'épreuve à toutes les candidates d'un rôle, garde la meilleure, et l'ancienne en secours. */
    private String examiner(JSONObject r, boolean refaire) throws Exception {
        List<JSONObject> l = candidates(r);
        if (l.isEmpty()) return r.getString("nom") + " : pas d'IA installée.\n";
        StringBuilder s = new StringBuilder(r.getString("nom")).append('\n');
        JSONObject tit = l.get(0), top = tit, nt = null;
        for (JSONObject m : l) {
            JSONObject n = note(r.getString("id"), m);
            if (refaire || !aJour(n)) n = passer(r, m);
            s.append(String.format(Locale.FRANCE, "%s : %d sur %d, %.1f s%s\n", m.optString("nom"), n.optInt("juste"), n.optInt("total"), n.optDouble("sec"), n.optDouble("vit") > 0 ? String.format(Locale.FRANCE, ", %.0f tokens/s", n.optDouble("vit")) : ""));
            if (nt == null || mieux(n, nt)) { nt = n; top = m; }
        }
        if (top != tit) {
            boolean seule = prefs.getBoolean("autoIA", true) && !r.optBoolean("fixe") && tit == r.optJSONObject("modele");
            if (seule) { r.put("precedent", tit).put("modele", top); garderRoles(); }
            s.append(seule ? "Je passe à " : "Meilleure : ").append(top.optString("nom")).append(seule ? ". L'ancienne reste en secours.\n" : ".\n");
            envoyer(j("e", "meilleure", "role", r.getString("id"), "nom", r.getString("nom"), "ia", top.optString("nom"), "fait", seule));
        } else s.append(part(nt) < 0.6 ? "Trop d'erreurs : essaie une autre IA pour ce rôle.\n" : l.size() > 1 ? "Je garde " + tit.optString("nom") + ".\n" : "Elle convient.\n");
        ui.post(this::etat);
        return s.toString();
    }

    private void examens(String id) {
        toutStopper(); envoyer(j("e", "pense"));
        auTravail(() -> {
            try {
                StringBuilder s = new StringBuilder("Examen, mêmes questions pour toutes\n\n");
                for (int i = 0; i < roles.length(); i++) {
                    JSONObject r = roles.getJSONObject(i);
                    if (sujets().has(r.getString("id")) && (id.isEmpty() ? pret(r) : id.equals(r.getString("id")))) s.append(examiner(r, !id.isEmpty())).append('\n');
                }
                envoyer(j("e", "fin", "t", s.toString().trim(), "qui", "Examen", "sec", 0, "vit", 0));
                restePhrases = 1; lire("Examen fini, les notes sont à l'écran."); phraseFinie();
            } catch (Exception e) { if (!coupe()) { erreur(e); envoyer(j("e", "pause")); } }
        });
    }

    /** Toute seule : téléphone branché, frais, et personne ne s'en sert depuis deux minutes. */
    private void examenDiscret() {
        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null || b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0 || temperature() > 37 || tri || ecoute.active() || continu || restePhrases > 0
            || System.currentTimeMillis() - activite < 120000 || !prefs.getBoolean("autoExamen", true)) return;
        try {
            for (int i = 0; i < roles.length(); i++) {
                JSONObject r = roles.getJSONObject(i);
                if (!sujets().has(r.getString("id"))) continue;
                boolean manque = false;
                for (JSONObject m : candidates(r)) manque |= !aJour(note(r.getString("id"), m));
                if (!manque) continue;
                activite = System.currentTimeMillis();       // un rôle à la fois, puis on laisse souffler
                auTravail(() -> { try { examiner(r, false); envoyer(j("e", "examenDiscret", "nom", r.optString("nom"))); } catch (Exception e) { if (!coupe()) android.util.Log.w("page", "examen", e); } });
                return;
            }
        } catch (Exception e) { android.util.Log.w("page", "examen", e); }
    }

    // ------------------------------------------------------------------ réglage automatique pour ce téléphone

    private File fichierCerveau() {
        JSONObject m = role("cerveau").optJSONObject("modele");
        return new File(dossier, local(m.optString("repo"), m.optString("fichier")));
    }

    private JSONObject accord(String cle) {
        try { return new JSONObject(prefs.getString("accord:" + cle, "{\"puce\":null,\"fils\":6}")); }
        catch (JSONException e) { return j("puce", JSONObject.NULL, "fils", 6); }
    }

    /** Essaie plusieurs réglages sur ce téléphone et garde le plus rapide. r null : toute l'équipe installée. */
    private void accorder(JSONObject r) throws Exception {
        List<JSONObject> l = new ArrayList<>(); List<String> vus = new ArrayList<>();
        for (int i = 0; i < roles.length(); i++) {
            JSONObject x = roles.getJSONObject(i);
            if (r != null && x != r || !x.optString("moteur").equals("chat") || !pret(x)) continue;
            String k = x.getJSONObject("modele").getString("repo") + "/" + x.getJSONObject("modele").getString("fichier");
            if (!vus.contains(k)) { vus.add(k); l.add(x); }
        }
        if (l.isEmpty()) throw new IOException("Aucune IA installée à régler.");
        String libs = getApplicationInfo().nativeLibraryDir;
        toutEteindre();
        StringBuilder bilan = new StringBuilder("Réglage pour ce téléphone\n");
        File tmp = new File(getCacheDir(), "x"); tmp.mkdirs();
        List<Object[]> essais = new ArrayList<>();
        for (int f : new int[]{2, 4, 6, 8}) essais.add(new Object[]{null, f});
        if (new File(libs, "libggml-opencl.so").exists()) essais.add(new Object[]{"GPUOpenCL", 4});
        for (int n = 0; n < l.size(); n++) {
            JSONObject m = l.get(n).getJSONObject("modele");
            String cle = vus.get(n), y = m.isNull("yeux") ? "" : m.optString("yeux");
            File f = new File(dossier, local(m.getString("repo"), m.getString("fichier"))), fy = y.isEmpty() ? null : new File(dossier, local(m.getString("repo"), y));
            double top = 0; Object[] choix = null;
            List<Object[]> ici = new ArrayList<>(essais);
            bilan.append("\n").append(m.optString("nom")).append('\n');
            for (Object[] e : ici) {
                boolean devin = e.length > 2;
                if (coupe()) throw new Coupe();
                if (temperature() > TEMP_MAX - 3) { bilan.append("Arrêté : téléphone chaud.\n"); break; }
                String nom = devin ? "à deux, le cerveau devine" : e[0] == null ? "processeur, " + e[1] + " cœurs" : "puce graphique";
                envoyer(j("e", "pas", "t", m.optString("nom") + "\n" + nom));
                try {
                    expert.demarrer(libs, f, devin ? null : fy, (String) e[0], (Integer) e[1], devin ? fichierCerveau() : null, tmp);
                    JSONArray q = new JSONArray().put(j("role", "user", "content", "Explique en français comment marche une enceinte."));
                    expert.discuter(q, 24, 0, null, null);                       // tour de chauffe
                    Moteur.Reponse a = expert.discuter(q, 72, 0, null, null);
                    boolean lisible = a.texte.length() > 80 && a.texte.toLowerCase(Locale.FRANCE).matches("(?s).*(son|enceinte|membrane|haut-parleur|vibr).*");
                    bilan.append(String.format(Locale.FRANCE, "%s : %.1f tokens par seconde%s\n", nom, a.motsSec, lisible ? "" : ", mais réponse abîmée"));
                    if (lisible && a.motsSec > top * 1.03) { top = a.motsSec; choix = e; }
                } catch (Coupe c) { throw c; }
                catch (Exception x) { if (coupe()) throw new Coupe(); bilan.append(nom).append(" : ne marche pas\n"); }
                finally { expert.arreter(); chargeE = null; }
            }
            if (choix != null) {
                prefs.edit().putString("accord:" + cle, j("puce", choix[0] == null ? JSONObject.NULL : choix[0], "fils", choix[1], "devin", choix.length > 2, "vit", top).toString()).apply();
                bilan.append("Gardé : ").append(choix.length > 2 ? "à deux, le cerveau devine" : choix[0] == null ? "processeur, " + choix[1] + " cœurs" : "puce graphique").append('\n');
            }
        }
        envoyer(j("e", "fin", "t", bilan.toString().trim(), "qui", "Réglage", "sec", 0, "vit", 0));
        restePhrases = 1; lire("Réglage fini. J'ai gardé le plus rapide pour ton téléphone."); phraseFinie();
    }

    // ------------------------------------------------------------------ micro

    private void ecouter(JSONObject o) throws Exception {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            envoyer(j("e", "pause")); requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 5); return;
        }
        JSONObject r = role("ecouter");
        if (!pret(r)) { envoyer(j("e", "manque", "role", "ecouter", "nom", "Écouter")); envoyer(j("e", "pause")); return; }
        toutStopper();
        attenteMicro = o;
        boolean auto = o.optBoolean("continu");
        envoyer(j("e", "ecoute"));
        // Le cerveau se réveille pendant que l'utilisateur parle.
        reveiller();
        final Object[] brouillon = {-1, null};                 // jeton de la pause, et sa transcription en cours
        ecoute.commencer(new File(getCacheDir(), "dit.wav"), auto, new Ecoute.Suivi() {
            @Override public void niveau(double v) { envoyer(j("e", "niveau", "v", v)); }
            @Override public void erreur(String e) { HubActivity.this.erreur(new IOException(e)); envoyer(j("e", "pause")); }
            @Override public void pause(File w, int jeton) { brouillon[0] = jeton; brouillon[1] = ouie.submit(() -> transcrire(w)); }
            @SuppressWarnings("unchecked")
            @Override public void fini(File w, boolean parole, int jeton) {
                finParole = System.nanoTime();
                if (!parole) { mesure("écoute", "rien entendu", System.nanoTime(), 0, Ecoute.bilan); envoyer(j("e", "muet")); envoyer(j("e", "pause")); return; }
                envoyer(j("e", "pense"));
                final int moi = tour;
                attente.execute(() -> {
                    try {
                        long t0 = System.nanoTime(); double dit = Math.max(0, w.length() - 44) / 32000.0;
                        boolean avance = brouillon[1] != null && (Integer) brouillon[0] == jeton;
                        String t = (avance ? (java.util.concurrent.Future<String>) brouillon[1] : ouie.submit(() -> transcrire(w))).get();
                        w.delete(); new File(getCacheDir(), "brouillon.wav").delete();
                        mesure("écoute", nomIA(role("ecouter")), t0, 0, String.format(Locale.FRANCE, "%.0f s de voix, %s", dit, avance ? "prise d'avance, " : "") + Ecoute.bilan);
                        if (moi != tour) return;
                        if (t.isEmpty()) { envoyer(j("e", "muet")); envoyer(j("e", "pause")); return; }
                        envoyer(j("e", "entendu", "t", t, "continu", auto));   // l'écran ajoute le contexte et renvoie « ecrire »
                    } catch (Exception e) { if (moi != tour) return; HubActivity.this.erreur(e); envoyer(j("e", "pause")); }
                });
            }
        });
    }

    /** Tout ce qui sert à parler se charge pendant que l'utilisateur ouvre l'appli ou parle. */
    private void reveiller() {
        if (temperature() > TEMP_MAX - 2) return;
        // L'un après l'autre, le plus pressé d'abord : ensemble ils se battraient pour le processeur.
        reveil.execute(() -> {
            if (pret(role("ecouter"))) try { ouie.submit(() -> { oreille.reveiller(getApplicationInfo().nativeLibraryDir, fichier(role("ecouter")), getCacheDir()); return null; }).get(); } catch (Exception plusTard) { /* redemandé à l'usage */ }
            for (String n : new String[]{"bouche", "cerveau"}) if (pret(role(n))) try { charger(role(n)); } catch (Exception plusTard) { /* idem */ }
        });
    }
    private File fichier(JSONObject r) { JSONObject m = r.optJSONObject("modele"); return new File(dossier, local(m.optString("repo"), m.optString("fichier"))); }
    private String transcrire(File w) throws Exception {
        String libs = getApplicationInfo().nativeLibraryDir;
        try { return oreille.transcrire(libs, fichier(role("ecouter")), w, getCacheDir()); }
        catch (IOException tombee) { android.util.Log.w("page", "oreille", tombee); return Ecoute.transcrire(libs, fichier(role("ecouter")), w, getCacheDir()); }
    }

    /** Le nouveau membre rapide : proposé une fois, jamais téléchargé tout seul. */
    private void proposerBouche() {
        JSONObject r = role("bouche");
        if (r == null || pret(r) || !pret(role("cerveau")) || prefs.getBoolean("bouche", false) || !statut(r).optString("etat").equals("absent")) return;
        prefs.edit().putBoolean("bouche", true).apply();
        confirmer("Pour que je réponde du tac au tac : télécharger « Discuter », l'IA rapide qui parle pendant que le cerveau travaille ? (0,7 Go)", () -> telecharger(r));
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (c == 5) envoyer(j("e", "micro", "ok", r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED));
    }

    // ------------------------------------------------------------------ idées

    private Intent enAttente;
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); if (vivante) recevoir(i); else enAttente = i; }

    @SuppressWarnings("deprecation")
    private void recevoir(Intent i) {
        if (i == null || i.getAction() == null || !i.getAction().startsWith(Intent.ACTION_SEND)) return;
        if (!vivante) { enAttente = i; return; }
        List<Uri> l = new ArrayList<>();
        if (i.getAction().equals(Intent.ACTION_SEND_MULTIPLE)) { ArrayList<Uri> a = i.getParcelableArrayListExtra(Intent.EXTRA_STREAM); if (a != null) l.addAll(a); }
        else { Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM); if (u != null) l.add(u); }
        String t = i.getStringExtra(Intent.EXTRA_TEXT);
        i.setAction(Intent.ACTION_MAIN);           // ne pas la recevoir deux fois
        if (!l.isEmpty()) importer(l, t == null ? "" : t); else if (t != null) lien(t);
    }

    private void importer(List<Uri> l, String note) {
        reseau.execute(() -> {
            int ok = 0;
            for (Uri u : l) try {
                String type = getContentResolver().getType(u);
                Bitmap b = type != null && type.startsWith("video") ? Idees.video(this, u) : Idees.image(this, u, 1200);
                envoyer(j("e", "idee", "i", idees.ajouter("Nouvelle idée", "À trier", note, "", b))); ok++;
            } catch (Exception e) { erreur(new IOException("Fichier illisible : " + e.getMessage())); }
            if (ok > 0) { envoyer(j("e", "ajoutees", "n", ok)); trier(); }
        });
    }

    private void lien(String t) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("https?://\\S+").matcher(t);
        if (!m.find()) { reseau.execute(() -> { try { envoyer(j("e", "idee", "i", idees.ajouter(t.length() > 24 ? t.substring(0, 24) : t, "Notes", t, "", null))); envoyer(j("e", "ajoutees", "n", 1)); } catch (Exception e) { erreur(e); } }); return; }
        String u = m.group();
        reseau.execute(() -> {
            String nom = "", desc = t.replace(u, "").trim(); Bitmap b = null;
            try {
                String h = Depot.lire(u);
                nom = Idees.balise(h, "og:title");
                if (desc.isEmpty()) desc = Idees.balise(h, "og:description");
                String img = Idees.balise(h, "og:image");
                if (!img.isEmpty()) {
                    File f = File.createTempFile("lien", ".img", getCacheDir());
                    try (InputStream in = new java.net.URL(new java.net.URL(u), img).openStream()) { java.nio.file.Files.copy(in, f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
                    b = Idees.image(f, 1200); f.delete();
                }
            } catch (Exception ferme) { /* site fermé : on garde quand même le lien */ }
            if (nom.isEmpty()) nom = String.valueOf(Uri.parse(u).getHost()).replace("www.", "");
            try { envoyer(j("e", "idee", "i", idees.ajouter(nom.length() > 40 ? nom.substring(0, 40) : nom, b == null ? "Liens" : "À trier", desc, u, b))); envoyer(j("e", "ajoutees", "n", 1)); trier(); }
            catch (Exception e) { erreur(e); }
        });
    }

    /** Les images nouvelles sont regardées une par une, quand personne ne parle. */
    private void trier() {
        if (tri) return;
        JSONObject r = pret(role("voir")) ? role("voir") : null;
        JSONArray a = idees.aTrier();
        if (a.length() == 0) return;
        if (r == null) { envoyer(j("e", "aTrier", "n", a.length())); return; }
        final int moi = tour;
        tri = true;
        long id = a.optLong(0);
        auTravail(() -> {
            boolean suite = false;
            try {
                envoyer(j("e", "tri", "reste", a.length()));
                Object q = new JSONArray().put(j("type", "image_url", "image_url", j("url", "data:image/jpeg;base64," + Idees.jpeg64(Idees.image(new File(idees.dossier, id + ".jpg"), 768)))))
                    .put(j("type", "text", "text", "Décris et range cette image."));
                Moteur k = charger(r); long t0 = System.nanoTime();
                JSONObject x = remplir(k, consignes.getString("image").replace("{cats}", idees.categories()), q, schema("nom", TXT, "categorie", TXT, "description", TXT), 260);
                mesure("image", nomIA(r), t0, 0, "");
                JSONObject avant = null; JSONArray t = idees.liste();
                for (int i = 0; i < t.length(); i++) if (t.getJSONObject(i).getLong("id") == id) avant = t.getJSONObject(i);
                if (avant != null) {
                    String d = avant.optString("desc"), n = x.optString("description");
                    JSONObject c = j("vu", true, "cat", propre(x.optString("categorie"), "Divers"), "desc", d.isEmpty() ? n : d + "\n" + n);
                    if (avant.optString("nom").equals("Nouvelle idée")) c.put("nom", propre(x.optString("nom"), "Idée"));
                    envoyer(j("e", "rangee", "i", idees.changer(id, c), "reste", a.length() - 1));
                }
                suite = true;
            } catch (Exception e) { if (!coupe() && !(e instanceof Coupe)) erreur(e); }
            if (moi == tour) tri = false;
            if (suite && moi == tour) ui.post(this::trier); else envoyer(j("e", "triFini"));
        });
    }
    private static String propre(String s, String sinon) {
        s = s.trim().replaceAll("[.\"]", "");
        if (s.isEmpty()) return sinon;
        s = s.substring(0, 1).toUpperCase(Locale.FRANCE) + s.substring(1);
        return s.length() > 28 ? s.substring(0, 28) : s;
    }

    @Override protected void onActivityResult(int c, int code, Intent d) {
        super.onActivityResult(c, code, d);
        if (code != RESULT_OK || d == null) return;
        List<Uri> l = new ArrayList<>();
        if (d.getClipData() != null) for (int i = 0; i < d.getClipData().getItemCount(); i++) l.add(d.getClipData().getItemAt(i).getUri());
        else if (d.getData() != null) l.add(d.getData());
        if (l.isEmpty()) return;
        if (c == 1) importer(l, "");
        else reseau.execute(() -> {
            try { bitmapQuestion = Idees.jpeg64(Idees.image(this, l.get(0), 768)); envoyer(j("e", "jointe")); }
            catch (Exception e) { erreur(new IOException("Image illisible.")); }
        });
    }

    // ------------------------------------------------------------------ divers

    private double temperature() {
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0;
    }
    private final Runnable garde = new Runnable() {
        @Override public void run() {
            if (temperature() >= TEMP_MAX && (cerveau.actif() || expert.actif() || bouche.actif())) {
                toutStopper(); toutEteindre();
                erreur(new IOException("Téléphone trop chaud : j'ai tout mis en pause.")); envoyer(j("e", "pause"));
            }
            examenDiscret();
            ui.postDelayed(this, 5000);
        }
    };
    @Override protected void onStart() { super.onStart(); ui.post(garde); if (vivante) { etat(); trier(); } }
    @Override protected void onStop() { ui.removeCallbacks(garde); if (ecoute.active()) { toutStopper(); envoyer(j("e", "pause")); } super.onStop(); }
    private void retour() { web.evaluateJavascript("window.__retour?__retour():false", v -> { if (!"true".equals(v)) moveTaskToBack(true); }); }
    @Override protected void onDestroy() {
        tour++; ui.removeCallbacksAndMessages(null); ecoute.arreter(false);
        toutEteindre(); aCote.shutdownNow(); ouie.shutdownNow(); reveil.shutdownNow(); attente.shutdownNow(); voix.shutdown(); travail.shutdownNow(); reseau.shutdownNow(); web.destroy();
        super.onDestroy();
    }
}
