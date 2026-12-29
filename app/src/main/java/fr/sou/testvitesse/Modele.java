package fr.sou.testvitesse;

import java.io.File;

/** Un modèle à tester : fichier principal + fichier « yeux » (mmproj). */
final class Modele {
    final String nom, repo, fichier, yeux;
    final double go;

    Modele(String nom, String repo, String fichier, String yeux, double go) {
        this.nom = nom; this.repo = repo; this.fichier = fichier; this.yeux = yeux; this.go = go;
    }

    static final Modele[] LISTE = {
        new Modele("Bonsai 2 · 2B", "prism-ml/Ternary-Bonsai-2-2B-gguf",
            "Ternary-Bonsai-2-2B-PQ2_0.gguf", "Ternary-Bonsai-2-2B-mmproj-Q8_0.gguf", 0.88),
        new Modele("Bonsai 2 · 4B", "prism-ml/Ternary-Bonsai-2-4B-gguf",
            "Ternary-Bonsai-2-4B-PQ2_0.gguf", "Ternary-Bonsai-2-4B-mmproj-Q8_0.gguf", 1.52),
        new Modele("Bonsai 2 · 9B", "prism-ml/Ternary-Bonsai-2-9B-gguf",
            "Ternary-Bonsai-2-9B-PQ2_0.gguf", "Ternary-Bonsai-2-9B-mmproj-Q8_0.gguf", 3.04),
        new Modele("Qwen3.5 · 2B classique", "unsloth/Qwen3.5-2B-GGUF",
            "Qwen3.5-2B-Q4_0.gguf", "mmproj-F16.gguf", 1.88),
    };

    /** Préfixe local : deux dépôts peuvent avoir un mmproj du même nom. */
    String local(String f) { return repo.replace('/', '_') + "__" + f; }
    File fPrincipal(File d) { return new File(d, local(fichier)); }
    File fYeux(File d) { return new File(d, local(yeux)); }
    String url(String f) { return "https://huggingface.co/" + repo + "/resolve/main/" + f; }
}
