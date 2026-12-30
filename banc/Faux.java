package fr.sou.testvitesse;
/** Essai sur téléphone virtuel seulement, jamais dans l'APK publié : la voix vient d'un fichier. */
final class Faux {
    private static final java.io.File F = new java.io.File("/data/local/tmp/micro.raw");
    private static byte[] d = new byte[0]; private static int i; private static long quand;
    static int lire(android.media.AudioRecord r, short[] b) {
        int k = r.read(b, 0, b.length);
        try { if (F.lastModified() != quand) { d = java.nio.file.Files.readAllBytes(F.toPath()); quand = F.lastModified(); i = 0; } } catch (Exception absent) { android.util.Log.w("page", "faux micro", absent); }
        for (int n = 0; n < k; n++) { int v = (int) (Math.random() * 12 - 6); if (i + 1 < d.length) { v += (short) ((d[i] & 255) | d[i + 1] << 8); i += 2; } b[n] = (short) v; }
        return k;
    }
}
