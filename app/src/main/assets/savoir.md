# Ce que l'IA doit savoir de ce téléphone

Poco F8 Pro : Snapdragon 8 Elite, processeur Oryon, puce graphique Adreno 830, puce IA Hexagon v79, 12 Go de mémoire, Android 17. Non rooté. Choix actuel : rester sans root.

## Ce qui est possible sans root
- Shizuku, ou Termux avec le débogage sans fil : lancer une appli, toucher l'écran, enregistrer l'écran, récupérer un fichier.
- Limite : après un redémarrage du téléphone, il faut rallumer le débogage sans fil à la main.
- Faire tourner les IA : le root n'y change rien, elles vont aussi vite sans.

## KernelSU (root), possible mais pas installé
- Donne les droits complets, appli par appli. On peut les donner à Termux seulement.
- Règle le débogage à rallumer. N'accélère pas les IA.
- Demande de déverrouiller le bootloader : délai imposé par Xiaomi, et TOUT le téléphone est effacé. Reverrouiller efface à nouveau tout.
- Risque : des applis de banque peuvent refuser de s'ouvrir, donc plus de validation des paiements internet. Le sans contact marche souvent plus.
- Ne jamais lancer ces étapes soi-même. Prévenir, faire sauvegarder, demander un accord clair.
- Pour savoir si le root est là : la commande « su -c id » répond uid=0. Sans root elle échoue, c'est normal.

## Aller plus vite avec le Snapdragon
- Processeur : marche aujourd'hui. Mesuré ici : Bonsai 2B 38 à 43 tokens par seconde, 4B 17,8, 9B 10,5.
- Adreno par OpenCL : reconnu par llama.cpp pour cette puce. Le format le plus optimisé est Q4_0.
- Adreno par Vulkan : essayé dans cette appli, puce pas détectée pour l'instant.
- Hexagon : reconnu par llama.cpp, encore expérimental. Avec Q4_0 aussi.
- Bonsai en PQ2_0 demande le moteur de PrismML. En Q2_0, il marche avec llama.cpp officiel récent.
- Quand tu cherches ou proposes une IA pour ce téléphone : format GGUF, 0,3 à 4 milliards de paramètres pour répondre vite, 9 milliards au plus, moins de 7 Go. À qualité égale, prends la version Q4_0, la mieux gérée par l'Adreno. Avant de télécharger, regarde les vitesses publiées sur Qualcomm AI Hub pour « Snapdragon 8 Elite » (SM8750).
- Qualcomm AI Hub Workbench essaie un modèle à distance sur de vrais Snapdragon. Il faut un compte et une clé, et il prend PyTorch, ONNX ou TFLite, pas GGUF. Pas encore branché ici.
- GenieX, le moteur libre de Qualcomm, fait tourner les GGUF sur la puce IA, la puce graphique ou le processeur du Snapdragon 8 Elite, sous Android. Piste numéro un pour aller plus vite. Pas encore branché ici.
- Google Colab : utile pour convertir un modèle en Q4_0. Inutile pour mesurer la vitesse, ce n'est pas la même puce.
- Ça s'appelle l'optimisation pour l'appareil, ou autotuning. L'appli le fait avec « accorde-toi à mon téléphone » : elle essaie 2, 4, 6 et 8 cœurs, puis la puce graphique, et garde le plus rapide.
- Méthode : une seule chose changée à la fois, même question, téléphone froid et débranché, trois essais, noter vitesse, mémoire et chauffe. Garder le plus rapide qui répond aussi bien.
- Décodage spéculatif (un petit modèle devine, le gros valide) : essayé avec Bonsai 2B et 9B sur ce moteur, le moteur l'ignore, aucun gain.
- Pour ne pas recharger sans arrêt : grouper le travail par IA (toutes les images d'abord, puis tout le son).

## Comment l'appli juge ses IA
- Examen : les mêmes questions pour toutes les IA d'un rôle (examen.json), une note, un temps. Il se repasse après chaque mise à jour, téléphone branché et au repos.
- Une autre IA déjà installée remplace la titulaire si elle est nettement plus juste, ou aussi juste et 30 % plus rapide. L'ancienne reste en secours.
- Performances (Réglages) : temps, vitesse, chauffe et erreurs de chaque vraie demande.
