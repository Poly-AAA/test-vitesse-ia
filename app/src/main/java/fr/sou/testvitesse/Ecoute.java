package fr.sou.testvitesse;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

/** Micro vers fichier WAV, puis transcription locale par transcribe.cpp. Rien ne sort du téléphone. */
final class Ecoute {
    interface Suivi { void niveau(double v); void pause(File wav, int jeton); void fini(File wav, boolean parole, int jeton); void erreur(String e); }
    private static final int HZ = 16000;
    private static final int[] ENTREES = {MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.VOICE_RECOGNITION,
        MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.CAMCORDER};
    private static final String[] NOMS = {"micro normal", "micro reconnaissance vocale", "micro d'appel", "micro caméra"};
    private static volatile int bonne;          // l'entrée qui a donné du son la dernière fois
    static volatile String bilan = "";

    @SuppressWarnings("MissingPermission")
    private static AudioRecord ouvrir(int entree) throws IOException {
        int n = Math.max(4096, AudioRecord.getMinBufferSize(HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT));
        AudioRecord r = new AudioRecord(entree, HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, n * 2);
        if (r.getState() != AudioRecord.STATE_INITIALIZED) { r.release(); throw new IOException("Micro indisponible."); }
        r.startRecording();
        return r;
    }
    private static void fermer(AudioRecord r) {
        try { r.stop(); } catch (IllegalStateException deja) { /* pas démarré */ }
        r.release();
    }

    private volatile Thread fil;
    private volatile boolean garder;
    /** Vrai : la phrase se termine toute seule après un silence. Faux tant que la boule est tenue. */
    volatile boolean seul;

    /** auto : s'arrête tout seul après un silence qui suit de la parole. */
    void commencer(File wav, boolean auto, Suivi s) {
        arreter(false);
        Thread t = new Thread(() -> enregistrer(wav, auto, s), "micro");
        garder = true; seul = false; dits = 0; debut = System.currentTimeMillis(); fil = t; t.start();
    }

    /** garde = false : jette l'enregistrement. */
    void arreter(boolean garde) { garder = garde; fil = null; }
    boolean active() { return fil != null; }
    private volatile int dits; private volatile long debut;
    /** Boule relâchée. Rien dit encore et appui court : on continue d'écouter au lieu de jeter. Vrai si ça continue. */
    boolean lacher() {
        if (fil != null && dits < 3 && System.currentTimeMillis() - debut < 1500) { seul = true; return true; }
        arreter(true); return false;
    }

    @SuppressWarnings("MissingPermission")
    private void enregistrer(File wav, boolean auto, Suivi s) {
        Thread moi = Thread.currentThread();
        AudioRecord r = null;
        try {
            int essai = 0; File brouillon = new File(wav.getParentFile(), "brouillon.wav");
            r = ouvrir(ENTREES[(bonne + essai) % ENTREES.length]);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            short[] b = new short[800];                 // 50 ms
            double bruit = 0.002, fort = 0; int parole = 0, silence = 0, total = 0, muets = 0;
            while (fil == moi && total < 20 * 180) {    // 3 minutes au plus
                int k = r.read(b, 0, b.length);
                if (k <= 0) throw new IOException("Micro coupé.");
                double q = 0;
                ByteBuffer bb = ByteBuffer.allocate(k * 2).order(ByteOrder.LITTLE_ENDIAN);
                for (int i = 0; i < k; i++) { double v = b[i] / 32768.0; q += v * v; bb.putShort(b[i]); }
                q = Math.sqrt(q / k);
                boolean voix = q > Math.max(0.004, bruit * 3);
                fort = Math.max(fort, q);
                // Un vrai micro a toujours un petit souffle. Rien du tout : cette entrée est muette, on passe à la suivante.
                muets = q < 0.00004 ? muets + 1 : 0;
                if (muets == 8 && fort < 0.0002) {
                    android.media.AudioRecordingConfiguration c = r.getActiveRecordingConfiguration();
                    boolean coupe = c != null && c.isClientSilenced();
                    if (++essai >= ENTREES.length) throw new IOException(coupe ? "Android coupe le micro : une autre appli l'utilise, ou l'accès au micro est bloqué dans les raccourcis du haut."
                        : "Les " + ENTREES.length + " entrées micro du téléphone ne donnent aucun son.");
                    fermer(r); r = ouvrir(ENTREES[(bonne + essai) % ENTREES.length]);
                    muets = 0; fort = 0; continue;
                }
                if (!voix) bruit = bruit * 0.95 + q * 0.05;
                if (voix) { parole++; silence = 0; } else silence++;
                dits = parole;
                total++;
                // Écoute continue : on ne garde qu'une demi-seconde avant la parole.
                if (auto && parole < 3 && o.size() > HZ) { byte[] a = o.toByteArray(); o.reset(); o.write(a, a.length - HZ, HZ); }
                o.write(bb.array());
                if (auto && parole < 3) { total = 0; if (silence > 10) parole = 0; }
                s.niveau(Math.min(1, 0.7 * q / Math.max(0.006, fort)));
                if ((auto || seul) && parole >= 3) {
                    // Première petite pause : on transcrit déjà. Si la voix reprend, ce brouillon est jeté.
                    if (silence == 6) { ecrire(brouillon, monter(o.toByteArray())); s.pause(brouillon, parole); }
                    if (silence >= 17 && fil == moi) { fil = null; garder = true; }
                }
            }
            if (fil == moi) fil = null;
            if (!garder) return;
            bonne = (bonne + essai) % ENTREES.length;
            bilan = NOMS[bonne] + String.format(java.util.Locale.FRANCE, ", force %.4f", fort);
            // Appui manuel : on transcrit dès qu'il y a du son. Voix faible : on la remonte.
            ecrire(wav, monter(o.toByteArray()));
            s.fini(wav, auto ? parole >= 3 : fort > 0.0012, parole);
        } catch (Exception e) { if (fil == moi) fil = null; s.erreur(e.getMessage()); }
        finally { if (r != null) fermer(r); }
    }

    private static byte[] monter(byte[] d) {
        ByteBuffer b = ByteBuffer.wrap(d).order(ByteOrder.LITTLE_ENDIAN);
        int haut = 1;
        for (int i = 0; i + 1 < d.length; i += 2) haut = Math.max(haut, Math.abs((int) b.getShort(i)));
        double k = Math.min(40, 23000.0 / haut);
        if (k > 1.2) for (int i = 0; i + 1 < d.length; i += 2) b.putShort(i, (short) Math.max(-32768, Math.min(32767, b.getShort(i) * k)));
        return d;
    }

    private static void ecrire(File f, byte[] d) throws IOException {
        ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes()).putInt(36 + d.length).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
            .putInt(HZ).putInt(HZ * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(d.length);
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(h.array()); o.write(d); }
    }

    static String transcrire(String libs, File modele, File wav, File tmp) throws Exception {
        File txt = new File(tmp, "entendu.txt"), log = new File(tmp, "ecoute.log");
        txt.delete();
        ProcessBuilder b = new ProcessBuilder(libs + "/libtranscribe_cli.so", "-m", modele.getPath(), "-l", "fr",
            "--timestamps", "none", "--threads", "6", "--backend", "cpu", "-q", "-o", txt.getPath(), wav.getPath())
            .redirectErrorStream(true).redirectOutput(log).directory(tmp);
        b.environment().put("LD_LIBRARY_PATH", libs);
        Process p = b.start();
        if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroyForcibly(); throw new IOException("Transcription trop longue."); }
        if (!txt.exists()) {
            String l = new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8);
            throw new IOException("Écoute ratée (code " + p.exitValue() + ") : " + l.substring(Math.max(0, l.length() - 400)));
        }
        return new String(Files.readAllBytes(txt.toPath()), StandardCharsets.UTF_8).trim();
    }
}
