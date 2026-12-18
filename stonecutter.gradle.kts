plugins {
    id("dev.kikugie.stonecutter")
    id("me.modmuss50.mod-publish-plugin") version "2.2.+" apply false
}

stonecutter active "26.4"

// See https://stonecutter.kikugie.dev/wiki/config/params
stonecutter parameters {
    swaps["mod_version"] = "\"${property("mod.version")}\";"
    swaps["minecraft"] = "\"${node.metadata.version}\";"
    constants["release"] = property("mod.id") != "template"
    dependencies["fapi"] = node.project.property("deps.fabric_api") as String

    replacements.string(eval(current.version, ">=26.4")) {
        replace("net.minecraft.client.renderer.RenderPipelines", "net.minecraft.client.gui.GuiPipeline")
        replace("RenderPipelines.GUI_TEXTURED", "GuiPipeline.TEXTURED")
        replace(
            "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V",
            "slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V"
        )
    }

    replacements.regex(eval(current.version, ">=26.4")) {
        replace(
            """SimpleSoundInstance\.forUI\(([^,]+),\s*([^,)]+)\)""",
            "SimpleSoundInstance.forUI($1, $2, 0.25f)",
            """SimpleSoundInstance\.forUI\(([^,]+),\s*([^,]+),\s*0\.25f\)""",
            "SimpleSoundInstance.forUI($1, $2)"
        )
    }
}

val releaseVersions = listOf(
    "26.3",
    "26.4"
)

stonecutter tasks {
    order("publishMods")
}

tasks.register("publishToAllPlatforms") {
    group       = "publishing"
    description = "Publish all release groups to Modrinth and CurseForge sequentially."
    dependsOn(releaseVersions.map { ":$it:publishMods" })
}

gradle.projectsEvaluated {
    releaseVersions.zipWithNext().forEach { (prev, next) ->
        val prevPublish = project(":$prev").tasks.matching { it.name == "publishMods" }
        project(":$next").tasks.matching { it.name.startsWith("publish") }.configureEach {
            mustRunAfter(prevPublish)
        }
    }
}
