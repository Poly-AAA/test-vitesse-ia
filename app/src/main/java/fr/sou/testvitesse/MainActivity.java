package fr.sou.testvitesse;

import android.Manifest;
import android.app.Activity;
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
import android.graphics.ImageDecoder;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int ENCRE = Color.rgb(28, 28, 26), PAPIER = Color.rgb(242, 239, 231),
        GRIS = Color.rgb(112, 108, 98), CHOISI = Color.rgb(221, 214, 197);
    private static final double TEMP_MAX = 43;
    private static final String QUESTION =
        "Donne trois idées pour transformer un vieil iPod en lecteur portable avec enceinte. Réponds en français.";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService fond = Executors.newSingleThreadExecutor();
    private final Moteur moteur = new Moteur();
    private SharedPreferences prefs;
    private DownloadManager dm;
    private File dossier;
    private int choix = 0;
    private boolean gpu = false, occupe = false, chaud = false;
    private String image, nomImage = "", charge;
    private TextView etat, sortie;
    private Button bMode, bImage, bTest, bParler;
    private BaseAdapter liste;
    private SpeechRecognizer micro;
    private TextToSpeech voix;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("tests", MODE_PRIVATE);
        dm = getSystemService(DownloadManager.class);
        dossier = getExternalFilesDir("modeles");
        voix = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) voix.setLanguage(Locale.FRANCE); });
        construire();
        relancerBloques();
        boucle.run();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView texte(String s, int taille, int couleur) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(taille); t.setTextColor(couleur);
        return t;
    }

    private Button bouton(LinearLayout l, String s, View.OnClickListener c) {
        Button x = new Button(this);
        x.setText(s); x.setAllCaps(false); x.setTextSize(14); x.setOnClickListener(c);
        l.addView(x, new LinearLayout.LayoutParams(0, dp(52), 1));
        return x;
    }

    /** Écran fixe : seules la liste et la réponse défilent, chacune dans son cadre. */
    private void construire() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setBackgroundColor(PAPIER);
        r.setOnApplyWindowInsetsListener((v, i) -> {
            Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(dp(14), s.top + dp(8), dp(14), s.bottom + dp(8));
            return i;
        });
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        TextView titre = texte("Test vitesse IA", 24, ENCRE);
        titre.setTypeface(Typeface.DEFAULT_BOLD);
        r.addView(titre);
        etat = texte("", 13, GRIS);
        r.addView(etat);

        ListView lv = new ListView(this);
        liste = new Adaptateur();
        lv.setAdapter(liste);
        lv.setOnItemClickListener((a, v, i, id) -> { if (!occupe) { choix = i; liste.notifyDataSetChanged(); } });
        lv.setOnItemLongClickListener((a, v, i, id) -> { supprimer(Modele.LISTE[i]); return true; });
        r.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout l1 = new LinearLayout(this), l2 = new LinearLayout(this), l3 = new LinearLayout(this);
        bMode = bouton(l1, "Puce : processeur", v -> {
            gpu = !gpu; bMode.setText(gpu ? "Puce : graphique" : "Puce : processeur");
        });
        bImage = bouton(l1, "Choisir une image", v -> {
            if (image == null) { choisirImage(); return; }
            new AlertDialog.Builder(this).setMessage("Image : " + nomImage)
                .setPositiveButton("Changer", (d, w) -> choisirImage())
                .setNegativeButton("Enlever", (d, w) -> { image = null; bImage.setText("Choisir une image"); }).show();
        });
        bTest = bouton(l2, "Tester", v -> tester());
        bParler = bouton(l2, "Parler", v -> parler());
        bouton(l3, "Copier tout", v -> {
            String tout = prefs.getString("resultats", "Aucun test.");
            copier(tout);
            dire("Tous les tests sont copiés :\n\n" + tout);
        });
        bouton(l3, "Copier journal", v -> copier(moteur.journal()));
        bouton(l3, "Stop", v -> { voix.stop(); charge = null; moteur.arreter(); });
        r.addView(l1); r.addView(l2); r.addView(l3);

        sortie = texte("Choisis un modèle, puis Tester : il se télécharge en 5G ou Wi-Fi.\nAppui long sur un modèle : le supprimer.", 14, ENCRE);
        sortie.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(sortie);
        r.addView(sv, new LinearLayout.LayoutParams(-1, dp(230)));
        setContentView(r);
    }

    private final class Adaptateur extends BaseAdapter {
        @Override public int getCount() { return Modele.LISTE.length; }
        @Override public Object getItem(int i) { return Modele.LISTE[i]; }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View v, ViewGroup g) {
            Modele m = Modele.LISTE[i];
            TextView t = texte(m.nom + "\n" + statut(m), 16, ENCRE);
            t.setPadding(dp(12), dp(10), dp(12), dp(10));
            t.setBackgroundColor(i == choix ? CHOISI : Color.TRANSPARENT);
            return t;
        }
    }

    // --- Téléchargements ---

    private String cleDl(Modele m, String f) { return "dl:" + m.local(f); }
    private boolean pret(Modele m) {
        return prefs.getBoolean("ok:" + m.local(m.fichier), false) && m.fPrincipal(dossier).exists()
            && prefs.getBoolean("ok:" + m.local(m.yeux), false) && m.fYeux(dossier).exists();
    }

    private String statut(Modele m) {
        String r = prefs.getString("dernier:" + m.nom, "");
        if (pret(m)) return r.isEmpty() ? "Prêt, pas encore testé" : r;
        long fait = 0; boolean enCours = false, rate = false, attend = false;
        for (String f : new String[]{m.fichier, m.yeux}) {
            long id = prefs.getLong(cleDl(m, f), -1);
            if (id < 0) continue;
            try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                if (c == null || !c.moveToFirst()) { rate = true; continue; }
                int s = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                fait += Math.max(0, c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)));
                if (s == DownloadManager.STATUS_SUCCESSFUL) prefs.edit().putBoolean("ok:" + m.local(f), true).apply();
                else if (s == DownloadManager.STATUS_FAILED) rate = true;
                else { enCours = true; attend |= s == DownloadManager.STATUS_PAUSED; }
            }
        }
        if (rate) return "Téléchargement raté : appuie sur Tester pour recommencer";
        if (enCours) return String.format(Locale.FRANCE, "Téléchargement %.2f / %.2f Go%s", fait / 1e9, m.go,
            attend ? " (attend le réseau)" : "");
        return String.format(Locale.FRANCE, "À télécharger : %.2f Go", m.go);
    }

    private void telecharger(Modele m) {
        if (statut(m).startsWith("Téléchargement ") && !statut(m).contains("raté")) { dire("Téléchargement déjà en cours."); return; }
        if (dossier.getUsableSpace() < (m.go + 2) * 1e9) { dire("Pas assez de place : il faut " + Math.ceil(m.go + 2) + " Go libres."); return; }
        effacer(m);
        SharedPreferences.Editor e = prefs.edit();
        for (String f : new String[]{m.fichier, m.yeux}) {
            DownloadManager.Request q = new DownloadManager.Request(Uri.parse(m.url(f)))
                .setTitle(m.nom).setAllowedOverMetered(true)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationUri(Uri.fromFile(new File(dossier, m.local(f))));
            e.putLong(cleDl(m, f), dm.enqueue(q));
        }
        e.apply();
        dire("Téléchargement lancé, en 5G ou Wi-Fi. Tu peux quitter l'appli.");
    }

    /** Une seule fois : les téléchargements lancés par la version 0.1 attendaient le Wi-Fi, on les relance. */
    private void relancerBloques() {
        if (prefs.getBoolean("5g", false)) return;
        prefs.edit().putBoolean("5g", true).apply();
        for (Modele m : Modele.LISTE) {
            boolean demande = prefs.contains(cleDl(m, m.fichier));
            statut(m);   // note les fichiers déjà terminés
            if (demande && !pret(m)) { effacer(m); telecharger(m); }
        }
    }

    private void effacer(Modele m) {
        SharedPreferences.Editor e = prefs.edit();
        for (String f : new String[]{m.fichier, m.yeux}) {
            long id = prefs.getLong(cleDl(m, f), -1);
            if (id >= 0) dm.remove(id);
            new File(dossier, m.local(f)).delete();
            e.remove(cleDl(m, f)).remove("ok:" + m.local(f));
        }
        e.apply();
    }

    private void supprimer(Modele m) {
        if (occupe) return;
        new AlertDialog.Builder(this).setMessage("Supprimer " + m.nom + " du téléphone ?")
            .setPositiveButton("Supprimer", (d, w) -> { charge = null; moteur.arreter(); effacer(m); liste.notifyDataSetChanged(); })
            .setNegativeButton("Garder", null).show();
    }

    // --- Tests ---

    private void charger(Modele m, boolean surGpu) throws Exception {
        String cle = m.nom + surGpu;
        if (cle.equals(charge) && moteur.actif()) return;
        charge = null;
        dire("Chargement de " + m.nom + "…");
        moteur.demarrer(getApplicationInfo().nativeLibraryDir, m.fPrincipal(dossier), m.fYeux(dossier), surGpu, getCacheDir());
        charge = cle;
    }

    private void tester() {
        final Modele m = Modele.LISTE[choix];
        if (occupe) return;
        if (!pret(m)) { telecharger(m); return; }
        final boolean g = gpu; final String img = image, nImg = nomImage;
        lancer(() -> {
            enCours = m.nom + ", puce " + (g ? "graphique" : "processeur");
            double t0 = temperature();
            String avant = conditions();
            charge = null;                       // on recharge pour mesurer le vrai temps de départ
            charger(m, g);
            dire("Test texte en cours…");
            Moteur.Reponse a = moteur.demander(QUESTION, null, 160);
            Moteur.Reponse im = null;
            if (img != null) {
                dire("Test image en cours…");
                im = moteur.demander("Décris cette image : sujet, style, couleurs, matériaux. En français, court.", img, 160);
            }
            String puce = !g ? "processeur" : moteur.gpuUtilise() ? "graphique" : "graphique demandée, usage non confirmé";
            String verdict = a.motsSec >= 10 ? "rapide" : a.motsSec >= 5 ? "utilisable" : "trop lent pour discuter";
            StringBuilder s = new StringBuilder();
            s.append(String.format(Locale.FRANCE,
                "%s, puce %s\nÉcriture : %.1f tokens/s (%s)\nLecture : %.1f tokens/s\nChargement : %.1f s\nRéponse texte : %.1f s\n",
                m.nom, puce, a.motsSec, verdict, a.lectureSec, moteur.chargementSec, a.totalSec));
            if (im != null) s.append(String.format(Locale.FRANCE, "Image : %.1f s au total, %.1f tokens/s\n", im.totalSec, im.motsSec));
            s.append(String.format(Locale.FRANCE, "RAM max du moteur : %.1f Go\nBatterie : %.1f → %.1f °C\n",
                moteur.ramMaxGo(), t0, temperature()));
            s.append("Avant : ").append(avant).append("\nAprès : ").append(conditions()).append('\n');
            String res = s + "\nTexte : " + a.texte + (im == null ? "" : "\n\nImage (" + nImg + ") : " + im.texte);
            if (g && !moteur.gpuUtilise()) res += "\n\n--- Diagnostic puce graphique ---\n" + moteur.journalGpu()
                + Moteur.diagnostic(getApplicationInfo().nativeLibraryDir, getCacheDir());
            garder(res);
            enCours = null;
            prefs.edit().putString("dernier:" + m.nom, String.format(Locale.FRANCE, "%.1f tokens/s, %s", a.motsSec, puce)).apply();
            final String fin = res;
            dire(fin);
        });
    }

    private void lancer(Tache t) {
        if (temperature() > TEMP_MAX - 2) { dire("Téléphone déjà trop chaud. Laisse-le refroidir un peu."); return; }
        occupe = true; chaud = false; boutons();
        fond.execute(() -> {
            try { t.faire(); }
            catch (Exception e) {
                charge = null;
                String j = moteur.journal();
                String cause = chaud ? "arrêté, batterie trop chaude" : "raté, " + e.getMessage();
                if (enCours != null) garder(enCours + "\n" + cause + "\n" + j.substring(Math.max(0, j.length() - 800)));
                enCours = null;
                dire(chaud ? "Arrêté : batterie à plus de " + (int) TEMP_MAX + " °C."
                    : "Raté : " + e.getMessage() + "\n\nFin du journal :\n" + j.substring(Math.max(0, j.length() - 1200)));
                moteur.arreter();
            }
            ui.post(() -> { occupe = false; boutons(); liste.notifyDataSetChanged(); });
        });
    }

    private volatile String enCours;   // test en cours, pour noter aussi les ratés

    /** Ajoute un test à l'historique, jamais effacé sauf si l'appli est désinstallée. */
    private void garder(String res) {
        String h = new SimpleDateFormat("dd/MM HH:mm", Locale.FRANCE).format(new Date());
        prefs.edit().putString("resultats", prefs.getString("resultats", "") + "=== " + h + " ===\n" + res + "\n\n").commit();
    }

    private void choisirImage() {
        startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), 1);
    }

    private interface Tache { void faire() throws Exception; }

    // --- Voix : micro et voix du système, pas encore les IA locales ---

    private void parler() {
        if (occupe) return;
        if (!pret(Modele.LISTE[choix])) { dire("Télécharge d'abord ce modèle avec Tester."); return; }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 2); return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { dire("Pas de reconnaissance vocale sur ce téléphone."); return; }
        voix.stop();
        if (micro != null) micro.destroy();
        micro = SpeechRecognizer.createSpeechRecognizer(this);
        micro.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle p) { dire("Je t'écoute…"); }
            @Override public void onResults(Bundle r) {
                ArrayList<String> l = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (l == null || l.isEmpty()) dire("Rien entendu."); else repondre(l.get(0));
            }
            @Override public void onError(int e) { dire("Micro : rien compris (erreur " + e + "). Réessaie."); }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float v) { }
            @Override public void onBufferReceived(byte[] b) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onPartialResults(Bundle b) { }
            @Override public void onEvent(int t, Bundle b) { }
        });
        micro.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true));
    }

    private void repondre(String q) {
        if (occupe) return;
        final Modele m = Modele.LISTE[choix]; final boolean g = gpu; final String img = image;
        lancer(() -> {
            charger(m, g);
            dire("Toi : " + q + "\n\nElle réfléchit…");
            Moteur.Reponse r = moteur.demander(q + "\nRéponds en français, en deux ou trois phrases.", img, 200);
            dire(String.format(Locale.FRANCE, "Toi : %s\n\nElle : %s\n\n%.1f s, %.1f tokens/s", q, r.texte, r.totalSec, r.motsSec));
            voix.speak(r.texte, TextToSpeech.QUEUE_FLUSH, null, "r");
        });
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (c == 2 && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) parler();
        else dire("Sans micro, tu peux quand même utiliser Tester.");
    }

    // --- Image, capteurs, divers ---

    @Override protected void onActivityResult(int c, int code, Intent d) {
        super.onActivityResult(c, code, d);
        if (c != 1 || code != RESULT_OK || d == null || d.getData() == null) return;
        try {
            Bitmap bm = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), d.getData()), (dec, info, s) -> {
                int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                float k = Math.min(1f, 768f / Math.max(w, h));
                dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                dec.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
            });
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            bm.compress(Bitmap.CompressFormat.JPEG, 88, o);
            image = Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
            nomImage = "image";
            try (Cursor q = getContentResolver().query(d.getData(), new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (q != null && q.moveToFirst() && q.getString(0) != null) nomImage = q.getString(0);
            }
            bImage.setText("Image prête ✓");
        } catch (Exception e) { dire("Image illisible : " + e.getMessage()); }
    }

    private volatile boolean visible;
    @Override protected void onResume() { super.onResume(); visible = true; }
    @Override protected void onPause() { visible = false; super.onPause(); }

    /** Ce qui peut ralentir le téléphone pendant un test. */
    private String conditions() {
        PowerManager pm = getSystemService(PowerManager.class);
        BatteryManager bm = getSystemService(BatteryManager.class);
        boolean dl = false;
        try (Cursor c = dm.query(new DownloadManager.Query().setFilterByStatus(DownloadManager.STATUS_RUNNING))) {
            dl = c != null && c.getCount() > 0;
        }
        return "batterie " + bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + " %"
            + (bm.isCharging() ? ", en charge" : "")
            + ", éco " + (pm.isPowerSaveMode() ? "OUI" : "non")
            + ", chauffe " + pm.getCurrentThermalStatus() + "/6"
            + (visible ? "" : ", appli en arrière-plan")
            + (dl ? ", téléchargement en cours" : "");
    }

    private double temperature() {
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0;
    }

    private final Runnable boucle = new Runnable() {
        @Override public void run() {
            double t = temperature();
            int b = getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            etat.setText(String.format(Locale.FRANCE, "Batterie %d %%, %.1f °C   RAM moteur %.1f Go", b, t, moteur.ramMaxGo()));
            if (t >= TEMP_MAX && moteur.actif()) { chaud = true; charge = null; moteur.arreter(); }
            liste.notifyDataSetChanged();
            ui.postDelayed(this, 1500);
        }
    };

    private void boutons() {
        for (Button x : new Button[]{bMode, bImage, bTest, bParler}) x.setEnabled(!occupe);
    }
    private void dire(String s) { ui.post(() -> sortie.setText(s)); }
    private void copier(String s) {
        getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("test", s));
    }

    @Override protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        moteur.arreter();
        if (micro != null) micro.destroy();
        voix.shutdown();
        fond.shutdownNow();
        super.onDestroy();
    }
}
