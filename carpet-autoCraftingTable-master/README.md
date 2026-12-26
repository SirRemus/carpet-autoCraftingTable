# Carpet AutoCraftingTable

A Fabric Carpet extension for Minecraft Java Edition 26.4.1, based on Skyrising's QuickCarpet implementation.

## Installation

Use Java 25, Fabric Loader 0.20.1 and [Carpet 26.4.1](https://modrinth.com/mod/carpet/version/26.4.1).
Put the Carpet and AutoCraftingTable JARs in the `mods` folder. Replace any previous copy of this extension.

Enable the rule with `/carpet autoCraftingTable true`. To keep it enabled across restarts, use
`/carpet setDefault autoCraftingTable true`.

Crafting tables store their contents when you close the menu. Hoppers fill empty input slots in order.
A hopper below the table takes the crafting result one item at a time. When no result is available,
it can take ingredients. Comparators measure how many of the nine input slots are occupied.

## Building

With JDK 25, run `./gradlew build` or `.\gradlew.bat build` on Windows. Install the JAR in
`build/libs` without the `-sources` suffix. To use a local Carpet JAR, pass
`-PcarpetJar=/path/to/fabric-carpet.jar`.

Run `./gradlew -PgameTests runGameTest` to test the mod on a Minecraft test server.
Fabric API is only needed for this test task and is resolved automatically.
