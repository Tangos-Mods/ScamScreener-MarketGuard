plugins {
    id("dev.kikugie.stonecutter")
    id("net.fabricmc.fabric-loom") version "1.20.2" apply false
    id("me.modmuss50.mod-publish-plugin") version "2.2.1" apply false
}

stonecutter active "26.4.1"

// Make newer versions be published last
stonecutter tasks {
    order("publishModrinth")
    order("publishCurseforge")
}

stonecutter parameters {
    replacements {
        // Minecraft 26.2 moved the current screen from Minecraft to Gui. Runs in reverse for older versions,
        // so the right-hand side must not match anything else in the source.
        string(current.parsed < "26.2") {
            replace(".gui.setScreen(", ".setScreen(")
            replace("client.gui.screen()", "client.screen")
        }
    }
}

tasks.register("publishModrinthAll") {
    group = "publishing"
    description = "Publishes every configured Stonecutter version to Modrinth."
    dependsOn(stonecutter.tasks.named("publishModrinth").map { it.values })
}

tasks.register("publishCurseforgeAll") {
    group = "publishing"
    description = "Publishes every configured Stonecutter version to CurseForge."
    dependsOn(stonecutter.tasks.named("publishCurseforge").map { it.values })
}

tasks.register("publishAllUploads") {
    group = "publishing"
    description = "Publishes every configured Stonecutter version to Modrinth and CurseForge."
    dependsOn("publishModrinthAll", "publishCurseforgeAll")
}

tasks.register("buildDevJars") {
    group = "build"
    description = "Builds local-API development JARs for every configured Stonecutter version."
    dependsOn(stonecutter.tasks.named("devJar").map { it.values })
}
