# Muscu – suivi de musculation (Android 13+)

Application Android (Kotlin, Jetpack Compose, Room) pour suivre ses séances semaine par semaine (lundi → dimanche).

## Fonctionnalités

- **Ma semaine** : navigation par semaine (n° ISO), sélection du jour, coche verte sur les jours entraînés, liste des exercices du jour avec la performance précédente.
- **Hausse du poids** : un indicateur 💪 apparaît sur chaque entrée dont le poids est strictement supérieur à celui de la séance précédente du même exercice, ainsi qu'à côté de la coche du jour si au moins une entrée de ce jour est concernée. La comparaison suit les dates des séances (puis leur ordre de création pour un même jour), y compris les semaines précédentes. Une première saisie, un poids identique ou une baisse ne déclenchent pas l'indicateur. Les indicateurs sont recalculés après modification ou suppression.
- **Série de semaines** : badge flamme à côté du numéro de semaine, sans progression affichée. Une semaine (lundi → dimanche) est validée avec au moins **3 exercices différents** ; répéter le même exercice ne compte qu'une fois. Le badge indique le nombre de semaines validées consécutives à la semaine consultée. La semaine en cours conserve la série précédente jusqu'au dimanche si elle n'est pas encore validée ; une semaine terminée non validée remet le compteur à zéro. Les entrées datées dans le futur ne comptent pas et le compteur des semaines futures reste à zéro.
- **Ajouter à la séance** : choix de l'exercice, séries / répétitions / poids (pas de 0,25 kg, appui prolongé sur + pour augmenter le poids en continu jusqu'au relâchement, saisie libre possible), **pré-remplissage automatique avec la dernière valeur saisie pour cet exercice**. Un appui sur une entrée permet de la modifier ou la supprimer.
- **Ancienneté des exercices** : visible dans la liste de choix et sous l'exercice sélectionné avant l'ajout : « Utilisé cette semaine », « Dernière utilisation : la semaine dernière », « Dernière utilisation : il y a N semaines » ou « Jamais utilisé ». Le calcul compare les semaines du lundi au dimanche par rapport à la date de la séance choisie ; les séances postérieures à cette date et l'entrée en cours de modification sont exclues. « Jamais utilisé » signifie donc aucune utilisation dans l'historique retenu à cette date. Le préremplissage des performances reste inchangé.
- **Mensurations** : onglet « Mesures » pour suivre le **tour de biceps gauche**, le **tour de biceps droit** (mesurés séparément) et le **tour d'épaules**, avec l'unité (cm) toujours affichée. Chaque prise de mesures est datée (date modifiable, jamais dans le futur) et peut ne contenir qu'une ou deux des trois valeurs ; les champs laissés vides ne sont pas enregistrés. Saisie libre ou par pas de 0,1 cm (appui prolongé sur +), avec contrôle des valeurs plausibles (biceps 10–100 cm, épaules 50–250 cm). Pour chaque mesure : dernière valeur, variation depuis la mesure précédente et depuis la toute première, et courbe d'évolution dont l'axe horizontal est proportionnel au temps réel. Si plusieurs saisies ont lieu le même jour, la plus récente est retenue pour la courbe. L'historique permet de modifier ou supprimer une prise de mesures.
- **Mes exercices** : bibliothèque avec recherche (insensible aux accents), dernière performance et ancienneté.
- **Catalogue intégré** : 20 exercices illustrés prêts à sélectionner, avec 40 images Départ / Fin embarquées dans l'APK et disponibles hors ligne. Les planches fournies sont séparées, leurs titres retirés et les deux phases gardent la même échelle, sans agrandissement.
- **Nouvel exercice** : nom, couleur, deux images facultatives **Départ / Fin** depuis la galerie ou l'appareil photo ; remplacement, retrait indépendant et inversion des phases.
- **Images** : les deux phases s'affichent côte à côte dans l'édition et la saisie d'une séance, sans recadrage. La liste « Ma semaine » garde sa vignette de **72 × 72 dp**, avec l'image de fin en priorité, puis celle de départ, sinon l'haltère colorée.
- **Import optimisé** : orientation corrigée, proportions et transparence conservées, côté le plus long limité à **1 600 pixels**, sans agrandissement. Stockage en JPEG (qualité 90) ou PNG si l'image possède un canal alpha. Les images déjà enregistrées sont conservées comme images de départ, sans recompression.
- **Exporter les données** : depuis « Ma semaine », crée un fichier `muscu-sauvegarde.json` contenant les exercices, toutes les séances, les mensurations et les images, pour transférer l'historique vers une autre application.
- Données stockées localement (base Room `muscu.db`, version 5), aucune connexion requise. La mise à jour depuis une version précédente conserve exercices, historique et photos ; les anciennes mesures de biceps (sans côté) sont reprises comme biceps droit.

### Exercices illustrés inclus

Développé militaire, développé couché, curl haltère incliné, curl à la barre,
élévations latérales, barre au front, rowing barre, curl concentré,
développé incliné avec haltères, curl haltère debout sur banc incliné, curl Spider,
tractions, dips sur banc, curl marteau, croix de fer avec haltères, kickback,
waiter curl, curl inversé à la barre, tirage bûcheron et élévation frontale avec un haltère.

À la première installation, le catalogue complète les exercices par défaut. Lors
de la mise à jour, les exercices de même nom sont réutilisés, les images manquantes
sont ajoutées et les photos personnalisées, identifiants et historiques sont conservés.
Le catalogue est ajouté une seule fois : les suppressions et modifications ultérieures
restent respectées. Ses images sont des ressources intégrées, distinctes des photos importées.

## Structure

```
app/src/main/java/fr/muscu/app/
├── data/        Entités Room, DAO, base, dépôt, formatage
├── ui/week/     Écran « Ma semaine » + feuille « Nouvelle entrée »
├── ui/exercises/ Bibliothèque + création/édition d'exercice
├── ui/measurements/ Mensurations : synthèse, courbes, historique, saisie
├── ui/theme/    Couleurs et typographie
└── MainActivity.kt  Navigation + barre du bas
.github/workflows/build-apk.yml  Compilation de l'APK sur GitHub
```

---

## Générer l'APK avec GitHub Actions – pas à pas

### 1. Créer le dépôt GitHub
1. Sur <https://github.com/new>, nommez le dépôt (ex. `MuscuAndroid`), choisissez **Private** si vous le souhaitez, **ne cochez aucune** option d'initialisation (README, .gitignore…), puis **Create repository**.

### 2. Envoyer le code
Dans un terminal ouvert dans le dossier du projet :
```powershell
git init
git add .
git commit -m "Application Muscu"
git branch -M main
git remote add origin https://github.com/<VOTRE_COMPTE>/MuscuAndroid.git
git push -u origin main
```
(Ou dans IntelliJ : *VCS → Share Project on GitHub*.)

### 3. (Recommandé) Ajouter une clé de signature permanente
Sans cette étape, l'APK est signé avec une clé temporaire différente à chaque compilation : pour installer une nouvelle version, il faudrait **désinstaller l'application et perdre ses données**. À faire une seule fois :

1. Générer la clé (gardez précieusement le fichier et les mots de passe) :
   ```powershell
   keytool -genkeypair -v -keystore muscu.jks -alias muscu -keyalg RSA -keysize 2048 -validity 10000
   ```
   (`keytool` se trouve dans le dossier `bin` de votre JDK.)
2. Convertir le fichier en texte Base64 :
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("muscu.jks")) | Set-Clipboard
   ```
3. Sur GitHub : **Settings → Secrets and variables → Actions → New repository secret**, créer 4 secrets :

   | Nom | Valeur |
   |---|---|
   | `KEYSTORE_BASE64` | le texte copié à l'étape 2 |
   | `SIGNING_STORE_PASSWORD` | mot de passe du keystore |
   | `SIGNING_KEY_ALIAS` | `muscu` |
   | `SIGNING_KEY_PASSWORD` | mot de passe de la clé (souvent le même) |

   Le fichier `muscu.jks` ne doit **pas** être envoyé sur GitHub (il est exclu par `.gitignore`).

### 4. Lancer la compilation
- La compilation démarre automatiquement à chaque `git push` sur `main`.
- Pour la relancer manuellement : onglet **Actions → Build APK → Run workflow**.
- Si Actions est désactivé : onglet **Actions → « I understand my workflows, go ahead and enable them »**.

### 5. Recevoir l'APK directement sur Telegram (optionnel)

1. Dans Telegram, créez un bot avec [@BotFather](https://t.me/BotFather) (`/newbot`) puis gardez précieusement son jeton.
2. Ouvrez une discussion avec ce bot et envoyez-lui `/start`. Pour un groupe, ajoutez-y le bot puis envoyez un message dans le groupe.
3. Depuis un terminal local, récupérez l'identifiant de la discussion (sans publier le jeton) :

   ```bash
   curl "https://api.telegram.org/bot<VOTRE_JETON>/getUpdates"
   ```

   Relevez la valeur `chat.id` correspondant à votre message ou à votre groupe. Pour un groupe, cet identifiant est généralement négatif.
4. Sur GitHub : **Settings → Secrets and variables → Actions → New repository secret**, créez ces deux secrets :

   | Secret | Valeur |
   |---|---|
   | `TELEGRAM_BOT_TOKEN` | le jeton créé par BotFather |
   | `TELEGRAM_CHAT_ID` | la valeur `chat.id` relevée à l'étape précédente |

À chaque compilation lancée par un push, un tag ou **Run workflow**, le bot vous enverra le fichier APK comme document Telegram. Les exécutions de pull request ne l'envoient jamais, par sécurité. Si les deux secrets ne sont pas configurés, le workflow continue et conserve l'APK dans les artefacts GitHub.

### 6. Télécharger l'APK
1. Onglet **Actions** → cliquer sur la dernière exécution (coche verte, ~5 min).
2. En bas de la page, section **Artifacts** → **muscu-apk** (fichier `.zip` contenant `muscu-N.apk`).

Variante : créer un tag pour obtenir l'APK dans une *Release* téléchargeable directement depuis le téléphone :
```powershell
git tag v1.0
git push origin v1.0
```
→ onglet **Releases** du dépôt.

### 7. Installer sur le téléphone
1. Transférer `muscu-N.apk` sur le téléphone (câble, Drive, mail…) et l'ouvrir.
2. Autoriser « Installer des applications inconnues » pour l'application utilisée (Fichiers, Chrome…).
3. Si Play Protect affiche un avertissement : **Plus de détails → Installer quand même**.

Les mises à jour suivantes s'installent par-dessus (données conservées) si la clé de l'étape 3 est configurée.

## Compiler localement (optionnel)
Ouvrir le dossier dans Android Studio (JDK 17, SDK 34) puis *Build → Build APK(s)*, ou avec Gradle 8.9 : `gradle assembleRelease`.
