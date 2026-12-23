# Guide de Release & Mises à jour OTA — Apéro Club

## 1. Préparer une nouvelle version

Dans `app/build.gradle.kts`, incrémente toujours **`versionCode`** (entier strictement croissant) et **`versionName`** (`"2.x.x"`, ex. `"2.0.1"`) :

```kotlin
defaultConfig {
    applicationId = "com.partytv.app.v2"
    versionCode = 11
    versionName = "0.1.1"
}
```

## 2. Compiler l'APK Release signé

Depuis la racine du projet (`PowerShell`) :

```powershell
.\gradlew.bat testDebugUnitTest assembleRelease
```

> La signature utilise `keystore.properties` et `app/aperoclub-release.jks` (fichiers ignorés par Git via `.gitignore` — **conservez une copie de secours de `aperoclub-release.jks`**, sans quoi Android refusera les futures mises à jour OTA par-dessus l'app existante).

Copiez l'APK généré (`app\build\outputs\apk\release\app-release.apk`) sous le nom exact **`AperoClub.apk`** avant de le joindre à la release GitHub.

## 3. Publier la GitHub Release (`PureTV/AperoClub`)

1. Rendez-vous sur le dépôt public **`https://github.com/PureTV/AperoClub`** -> **Releases** -> **Draft a new release**.
2. **Tag** : `v0.1.1` (doit correspondre à `v` + `versionName`, sans cocher *pre-release* ni *draft*).
3. **Titre & Changelog** : décrivez les nouveautés (affichées directement sur l'écran TV d'Apéro Club).
4. **Asset attaché** : déposez le fichier renommé **`AperoClub.apk`**.
5. Publiez la release.

## 4. Shortcode Downloader (Fire Stick / Shield TV)

- **Code Downloader (AFTVnews)** : **`2252578`** (`https://aftv.news/2252578`)
- **URL cible permanente** :

```text
https://github.com/PureTV/AperoClub/releases/latest/download/AperoClub.apk
```

- Le code **`2252578`** ne change jamais : la toute dernière release stable (`AperoClub.apk`) est toujours servie automatiquement.
- Une fois installée sur Shield TV ou Fire Stick, l'application vérifie automatiquement GitHub au démarrage et propose aussi la vérification manuelle sur l'écran d'accueil TV (**Mises à jour**) et sur le téléphone de l'hôte (**Paramètres -> Mise à jour Apéro Club**).
