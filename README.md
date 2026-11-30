# Mon Accueil TV 🕌

Écran d'accueil personnel pour Google TV (Sony) :
- Heure, date, **calendrier hégirien** et prochaine fête (Ramadan, Aïd…)
- **Heures de prière** calculées hors ligne + compte à rebours de la prochaine
- **Dou'a / adhkar après la salah** qui défilent
- **Hadith du jour**
- Tes **applications**
- **Photos d'Algérie** en fond d'écran (diaporama)

## 1. Réglages (avant de compiler)
Ouvre `app/src/main/java/com/monlauncher/tv/Config.kt` :
- `VILLE`, `LATITUDE`, `LONGITUDE` : ta ville (par défaut Montréal)
- `METHODE` : ISNA, ALGERIE, MWL, UOIF… compare avec les horaires de ta mosquée
- `CORRECTIONS_MINUTES` : pour ajuster une prière de quelques minutes
- `AJUSTEMENT_HIJRI` : -1 / +1 si le mois commence un jour différent chez toi

Textes (dou'a, hadiths) : `IslamicContent.kt` — tu peux en ajouter.

## 2. Photos d'Algérie
Mets tes photos (.jpg/.png/.webp) dans `app/src/main/assets/fonds/`.
Idées : Casbah d'Alger, Tassili n'Ajjer, Ghardaïa, Constantine, Timgad, Djurdjura.
Photos libres : unsplash.com ou commons.wikimedia.org (cherche « Algeria »).
Sans photo, un dégradé vert s'affiche.

## 3. Préparer la télé Sony
1. Paramètres → Système → À propos → clique 7 fois sur **Build** (mode développeur)
2. Paramètres → Système → Options pour les développeurs → active **Débogage USB** / **ADB réseau**
3. Note l'adresse IP de la télé (Paramètres → Réseau)

## 4. Compiler et installer
1. Installe **Android Studio**, puis *File → Open* → ce dossier
2. Attends la synchronisation Gradle
3. Dans un terminal : `adb connect IP_DE_LA_TV:5555` (accepte sur la télé)
4. Clique ▶ **Run** en choisissant la télé

## 5. Remplacer le bouton Home
Sur la télé, ouvre Mon Accueil → bouton **Activer Home** → active « Mon Accueil – bouton Home ».

Si la télé bloque (« paramètre restreint »), fais-le par ADB :
```
adb shell settings put secure enabled_accessibility_services com.monlauncher.tv/com.monlauncher.tv.HomeOverrideService
adb shell settings put secure accessibility_enabled 1
```
⚠️ Cette commande remplace les autres services d'accessibilité actifs.

Note : certaines mises à jour récentes de Google TV gênent ce remplacement.
Si Home ramène l'accueil Google, ouvre Mon Accueil depuis la liste des applis.
