package fr.sou.testvitesse;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Rect;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** La banque d'idées : une image et une fiche par idée, dans la mémoire privée de l'appli. */
final class Idees {
    final File dossier;
    private final File index;
    private JSONArray l = new JSONArray();

    Idees(Context c) {
        dossier = new File(c.getFilesDir(), "idees"); dossier.mkdirs();
        index = new File(dossier, "idees.json");
        try { if (index.exists()) l = new JSONArray(texte(index)); }
        catch (Exception abime) { index.renameTo(new File(dossier, "idees-abime-" + System.currentTimeMillis() + ".json")); }
    }

    static String texte(File f) throws IOException { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); }
    static void ecrire(File f, String s) throws IOException {   // jamais de fichier à moitié écrit
        File t = new File(f.getPath() + ".tmp");
        Files.write(t.toPath(), s.getBytes(StandardCharsets.UTF_8));
        Files.move(t.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    synchronized JSONArray liste() throws Exception { return new JSONArray(l.toString()); }
    private void garder() throws IOException { ecrire(index, l.toString()); }

    synchronized JSONObject ajouter(String nom, String cat, String desc, String lien, Bitmap image) throws Exception {
        long id = System.currentTimeMillis();
        while (trouver(id) >= 0) id++;
        JSONObject o = new JSONObject().put("id", id).put("nom", nom).put("cat", cat).put("desc", desc).put("lien", lien).put("image", image != null);
        if (image != null) try (FileOutputStream f = new FileOutputStream(new File(dossier, id + ".jpg"))) { image.compress(Bitmap.CompressFormat.JPEG, 86, f); }
        l.put(o); garder();
        return o;
    }

    private int trouver(long id) { for (int i = 0; i < l.length(); i++) if (l.optJSONObject(i).optLong("id") == id) return i; return -1; }

    synchronized JSONObject changer(long id, JSONObject n) throws Exception {
        int i = trouver(id);
        if (i < 0) return null;
        JSONObject o = l.getJSONObject(i);
        for (String k : new String[]{"nom", "cat", "desc", "vu"}) if (n.has(k)) o.put(k, n.get(k));
        garder();
        return new JSONObject(o.toString());
    }

    synchronized void supprimer(long id) throws Exception {
        int i = trouver(id);
        if (i >= 0) { l.remove(i); garder(); new File(dossier, id + ".jpg").delete(); }
    }

    synchronized String categories() {
        TreeSet<String> s = new TreeSet<>();
        for (int i = 0; i < l.length(); i++) { String c = l.optJSONObject(i).optString("cat"); if (!c.isEmpty() && !c.equals("À trier")) s.add(c); }
        return s.isEmpty() ? "aucune" : String.join(", ", s);
    }

    synchronized JSONArray aTrier() {
        JSONArray a = new JSONArray();
        for (int i = 0; i < l.length(); i++) { JSONObject o = l.optJSONObject(i); if (o.optBoolean("image") && !o.optBoolean("vu")) a.put(o.optLong("id")); }
        return a;
    }

    String base64(long id) throws IOException { return Base64.encodeToString(Files.readAllBytes(new File(dossier, id + ".jpg").toPath()), Base64.NO_WRAP); }

    // --- Images et vidéos ---

    static Bitmap image(Context c, Uri u, int max) throws IOException { return reduire(ImageDecoder.createSource(c.getContentResolver(), u), max); }
    static Bitmap image(File f, int max) throws IOException { return reduire(ImageDecoder.createSource(f), max); }
    private static Bitmap reduire(ImageDecoder.Source s, int max) throws IOException {
        return ImageDecoder.decodeBitmap(s, (d, info, src) -> {
            int w = info.getSize().getWidth(), h = info.getSize().getHeight();
            float k = Math.min(1f, (float) max / Math.max(w, h));
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            d.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
        });
    }

    static String jpeg64(Bitmap b) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 86, o);
        return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
    }

    /** Quatre moments d'une vidéo réunis en une planche. */
    static Bitmap video(Context c, Uri u) throws Exception {
        MediaMetadataRetriever m = new MediaMetadataRetriever();
        try {
            m.setDataSource(c, u);
            long d = Long.parseLong(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            Bitmap p = Bitmap.createBitmap(900, 900, Bitmap.Config.ARGB_8888);
            Canvas g = new Canvas(p);
            int n = 0;
            for (int i = 0; i < 4; i++) {
                Bitmap f = m.getScaledFrameAtTime(d * 1000 * (2 * i + 1) / 8, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 900, 900);
                if (f == null) continue;
                int q = Math.min(f.getWidth(), f.getHeight()), x = (f.getWidth() - q) / 2, y = (f.getHeight() - q) / 2;
                g.drawBitmap(f, new Rect(x, y, x + q, y + q), new Rect(i % 2 * 450, i / 2 * 450, i % 2 * 450 + 450, i / 2 * 450 + 450), null);
                n++;
            }
            if (n == 0) throw new IOException("Vidéo illisible.");
            return p;
        } finally { m.release(); }
    }

    // --- Liens ---

    static String balise(String html, String nom) {
        Matcher m = Pattern.compile("<meta[^>]+(?:property|name)=[\"']" + nom + "[\"'][^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
        if (!m.find()) return "";
        Matcher c = Pattern.compile("content=(?:\"([^\"]*)\"|'([^']*)')", Pattern.CASE_INSENSITIVE).matcher(m.group());
        if (!c.find()) return "";
        String v = c.group(1) != null ? c.group(1) : c.group(2);
        return android.text.Html.fromHtml(v, 0).toString().trim();
    }
}
