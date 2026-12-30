# Mon IA

Appli Android personnelle pour Poco F8 Pro. Tout tourne sur le téléphone, rien n'est envoyé.

- **Équipe d'IA** : un cerveau parle et choisit le bon spécialiste. Chaque membre a sa place dans `app/src/main/assets/roles.json`, et on lui met l'IA qu'on veut (nom ou lien Hugging Face, format GGUF).
- **Voix** : Cohere Transcribe 2 écoute, la voix du téléphone répond.
- **Idées** : on partage une photo, une vidéo ou un lien vers l'appli, « Voir » décrit et range.
- **Se modifie elle-même** : « mets le fond plus sombre », « ajoute un bouton… ». Chaque changement se garde, se coupe ou s'enlève. Si un changement bloque l'écran, l'appli repart sans.
- **S'accorde au téléphone** : elle essaie plusieurs réglages (cœurs, puce graphique) et garde le plus rapide pour chaque IA.
- **Se juge elle-même** : même examen pour chaque IA (`examen.json`), notes comparées, la meilleure garde la place, l'ancienne reste en secours.
- **Test de vitesse** : l'ancien écran, dans Réglages.

## Ce que l'IA doit savoir du téléphone

Root, KernelSU, Shizuku, puce Snapdragon : voir [`savoir.md`](app/src/main/assets/savoir.md). L'appli donne ce texte à l'IA quand la question en parle.

## Dossiers

- `web/` : l'écran. `python3 web/monte.py` l'assemble.
- `app/` : la partie Android (moteur, micro, téléchargements).
- `banc/` : les essais, écran et cerveau.

Moteurs : llama.cpp de PrismML (MIT), transcribe.cpp (MIT).
