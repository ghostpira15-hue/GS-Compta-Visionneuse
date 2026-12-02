plugins {
    kotlin("jvm")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
}
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
sourceSets { main { kotlin.srcDir("../app/src/main/java/fr/gscompta/pulse/ui") } }
dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
}
tasks.register<JavaExec>("captures") {
    group = "verification"; description = "Rend chaque écran en PNG (build/captures)."
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("fr.gscompta.pulse.preview.CapturesKt")
    args(layout.buildDirectory.dir("captures").get().asFile.absolutePath)
    systemProperty("java.awt.headless", "true")
}

