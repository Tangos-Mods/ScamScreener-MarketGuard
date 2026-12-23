pluginManagement {
    repositories {
        mavenLocal()
        // Maven Central rate-limits builds, so it is asked last. Fabric comes before the portal, which would redirect Loom to Central.
        maven("https://maven.fabricmc.net/")
        maven("https://maven.kikugie.dev/snapshots") { name = "KikuGie Snapshots" }
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.9.8"
}

stonecutter {
    create(rootProject) {
        // See https://stonecutter.kikugie.dev/wiki/start/#choosing-minecraft-versions
        versions("26.1.2", "26.2", "26.3", "26.4.1")
        vcsVersion = "26.4.1"
    }
}

rootProject.name = "MarketGuard"
