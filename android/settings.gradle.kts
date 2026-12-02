pluginManagement {
    plugins {
        id("com.android.application") version "8.7.3"
        kotlin("android") version "2.0.21"
        kotlin("jvm") version "2.0.21"
        kotlin("plugin.serialization") version "2.0.21"
        kotlin("plugin.compose") version "2.0.21"
        id("org.jetbrains.compose") version "1.7.3"
    }
    repositories { google { content { includeGroupByRegex("com\\.android.*"); includeGroupByRegex("androidx.*"); includeGroupByRegex("com\\.google.*") } }; mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google { content { includeGroupByRegex("com\\.android.*"); includeGroupByRegex("androidx.*"); includeGroupByRegex("com\\.google.*") } }; mavenCentral() }
}
rootProject.name = "PulseLock"
include(":core")

// Le module Android n’est inclus que si un SDK Android est présent (local.properties ou ANDROID_HOME).
// Ainsi `./gradlew :core:test` fonctionne partout, y compris sans SDK.
val sdk = file("local.properties").takeIf { it.exists() }?.readLines()?.any { it.startsWith("sdk.dir=") } == true ||
    System.getenv("ANDROID_HOME") != null || System.getenv("ANDROID_SDK_ROOT") != null
if (sdk) include(":app") else println("PulseLock : SDK Android absent, module :app ignoré (seul :core est construit).")

// Aperçu de bureau : compile EXACTEMENT les sources d’interface de :app (dossier ui/) avec Compose Multiplatform
// et produit des captures sans appareil ni SDK. Sert de vérification de compilation et de recette visuelle.
include(":preview")
