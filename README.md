<p align="center"><img src="docs/logo.png" width="128" alt="Logo Horamix"></p>

# Horamix

Lecteur de musique Android très simple, pensé pour un vieux téléphone dédié (Samsung GT-N7105, Android 4.4.2) branché en permanence sur une console audio : il lance une lecture aléatoire d'un dossier à une heure précise et l'arrête à une autre, les jours choisis.

## Fonctions

- Plage horaire (début / fin) et jours de la semaine, avec un interrupteur « Activer la programmation »
- Fonctionne téléphone verrouillé : réveil système exact à l'heure de début et de fin
- Reprise en cours de plage : si l'appli démarre pendant la plage, la lecture commence aussitôt
- Lecture aléatoire de tout le dossier choisi et de ses sous-dossiers ; chaque morceau passe une fois avant les répétitions
- Fondu au début et à la fin (3, 5 ou 10 s), désactivable
- Normalisation : chaque morceau est analysé une fois en arrière-plan, puis joué au même niveau sonore
- Volume forcé à 100 % à chaque démarrage de lecture
- Relance automatique après un redémarrage du téléphone
- Jaquette (intégrée au fichier, ou `cover.jpg` / `folder.jpg` dans le dossier)
- Thème neumorphique clair ou sombre

## Télécharger l'APK

Chaque envoi sur `main` compile l'APK automatiquement (GitHub Actions). Le fichier `Horamix.apk` est dans la release **« derniere »** du dépôt.

Sur le téléphone : Paramètres › Sécurité › cocher « Sources inconnues », puis ouvrir l'APK.

## Technique

- Java pur, sans bibliothèque externe, `minSdk 19` (Android 4.4)
- Interface construite en code ; ombres neumorphiques dessinées à la main (rendu logiciel)
- Formats lus : MP3, AAC / M4A, OGG, FLAC, WAV
