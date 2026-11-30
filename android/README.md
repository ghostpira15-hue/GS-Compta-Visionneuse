# GS Compta PulseLock — application Android native (Jetpack Compose)

Cette application Android est entièrement native : affichage, navigation et chiffrement se font sans HTML ni vue web. C'est une lignée séparée : le prototype web `pulse/` et la visionneuse iPhone à la racine du dépôt ne sont pas modifiés.

## Modules

| Module | Contenu | Construit sans SDK Android |
|---|---|---|
| `core` | Moteur métier en Kotlin pur : modèle, commandes, invariants, stock au coût moyen pondéré, créances, statistiques, jeu d'essai. Contient 20 tests. | Oui |
| `app` | Application Android : `MainActivity` et coffre `AndroidVault` (Keystore). L'interface Compose se trouve dans `ui/`. | Non |
| `preview` | Compile **les mêmes fichiers** `app/.../ui/` avec Compose Multiplatform pour le bureau, et produit des captures PNG de chaque écran. | Oui (compilation) |

Le moteur est un portage à l'identique de `pulse/core.js` : mêmes règles, mêmes 20 scénarios de test, mêmes valeurs attendues.

## Construire

Le module `:app` n'est inclus que si un SDK Android est détecté, soit via `local.properties` (`sdk.dir=…`), soit via la variable `ANDROID_HOME`.

```bash
cd android
./gradlew :core:test               # 20 tests du moteur
./gradlew :preview:compileKotlin   # vérifie que toute l'interface compile
./gradlew :preview:captures        # captures dans preview/build/captures (dépôt Google requis)
./gradlew :app:assembleDebug       # APK : app/build/outputs/apk/debug/app-debug.apk
```

Le workflow `.github/workflows/pulselock-android.yml` exécute ces quatre étapes sur GitHub Actions. Il publie ensuite l'APK de debug, son empreinte SHA-256 et les captures en tant qu'artefacts du workflow.

## Navigation

- **Barre du bas native** : Accueil · Journal · **Ajouter** (bouton sphère) · Stocks · Stats.
- **Tiroir latéral** : Clients et créances, Fournisseurs et dettes, Dépenses, Trésorerie, Corbeille, Sauvegarde, Contrôle d'intégrité, À propos.
- **En haut** : Paramètres et Verrouiller, toujours accessibles.
- **Fiches** : les détails s'ouvrent en feuilles modales (*bottom sheets*). Le bouton retour d'Android ferme d'abord la boîte de dialogue, puis la feuille, puis le tiroir, puis revient à l'Accueil.

## Sécurité

- **Double clé** :
  - une clé de données aléatoire (AES-256-GCM) chiffre la comptabilité ;
  - cette clé est elle-même enveloppée par la phrase de passe (PBKDF2-HMAC-SHA256, 600 000 itérations) ;
  - le fichier entier est re-chiffré par une clé **Android Keystore**, non exportable et matérielle si l'appareil le permet.
- **Phrase de passe** de 12 caractères minimum. Blocage progressif à partir de 5 erreurs : 30 s, puis 60 s, et ainsi de suite.
- **Captures d'écran** et aperçu dans le sélecteur d'applications bloqués par défaut (`FLAG_SECURE`). On peut les réactiver dans les Paramètres.
- **Verrouillage automatique** après N minutes d'inactivité ou d'arrière-plan. La clé est alors effacée de la mémoire.
- **Aucune permission** : pas d'accès Internet, `allowBackup=false`, aucune sauvegarde cloud ni transfert d'appareil.
- **Sauvegarde exportable** chiffrée par une phrase de passe distincte, via le sélecteur de fichiers du système.

## État de vérification (honnête)

- ✔ **Moteur** : les 20 tests passent sur la JVM.
- ✔ **Interface Compose** : tous les écrans compilent, via le module `preview`.
- ✔ **`AndroidVault.kt`** : compile contre l'API du framework Android 14.
- ✘ **APK** : non compilé dans l'environnement de développement, faute d'accès au dépôt Google et au SDK. Le workflow GitHub Actions ou Android Studio le produisent.
- ✘ **`MainActivity.kt`** : jamais compilé ici, car il dépend d'`androidx.activity`.
- ✘ **Aucune recette sur un Redmi physique.** Le chiffrement n'a pas été audité de façon indépendante.
