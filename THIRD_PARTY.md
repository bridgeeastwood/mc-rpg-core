# Third-party software

MC RPG Core is an unofficial mod. The links below identify the components used by this build and where to obtain them. The [manifest](DEPENDENCIES.json) pins mod filenames, download locations, Maven coordinates and SHA-256 values.

## Game and loader

- **[Minecraft Java Edition 1.21.1](https://www.minecraft.net/)** is proprietary. Obtain the game and server from Mojang. Follow the [Minecraft EULA](https://www.minecraft.net/en-us/eula) and [usage guidelines](https://www.minecraft.net/en-us/usage-guidelines). Keep game files and modified game distributions out of the repository and release artifacts. The [upgrade material model](src/main/resources/assets/rpgcore/models/item/upgrade_material.json) references the built-in amethyst shard texture by ID.
- **[NeoForge 21.1.219](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.219/)** provides the loader, events, attachments and networking. Its universal JAR declares LGPL v2.1. See the [NeoForge repository](https://github.com/neoforged/NeoForge).
- **Java 21** is required. Licensing depends on the selected JDK distribution.

## Required mods

Gradle obtains these exact builds from [Modrinth Maven](https://support.modrinth.com/en/articles/8801191-modrinth-maven) for compilation. Install the published binary JARs separately on both sides. The linked version pages also identify the corresponding source downloads.

| Version | Integration | License evidence |
| --- | --- | --- |
| [Epic Fight 21.17.3.1](https://modrinth.com/mod/epic-fight/version/8HHhJt6i) | Weapons, animations, skill state, combat handlers and renderer | The binary includes a GPL v3 LICENSE with Epic Fight Team notices. Its metadata and [upstream configuration](https://github.com/Antikythera-Studios/epicfight/blob/1.21.1/gradle.properties) distinguish GPL-3.0 code from **All Rights Reserved** assets. Modrinth labels the project GPL-3.0-or-later. See the [license text](https://github.com/Antikythera-Studios/epicfight/blob/1.21.1/LICENSE). |
| [PlayerRevive 2.1.2](https://modrinth.com/mod/playerrevive/version/LS7UoW1b) | Downed state and revival events | The source and binary metadata both declare LGPL-3.0-only. The [1.21 branch](https://github.com/CreativeMD/PlayerRevive/blob/1.21/LICENSE) carries LGPL v3. The [Modrinth project page](https://modrinth.com/mod/playerrevive) lists LGPL-2.1-only. Do not rely on the older listing to redistribute this build. |
| [CreativeCore 2.13.50](https://modrinth.com/mod/creativecore/version/v1GIKf4i) | Required by PlayerRevive | Both archives declare LGPL-3.0-only, consistent with the [repository license](https://github.com/CreativeMD/CreativeCore/blob/1.21/LICENSE) and [Modrinth listing](https://modrinth.com/mod/creativecore). |

## Epic Fight integration and provenance

The equipment model, transfer checks and persistence code live in `com.mcrpg.core`. Epic Fight supplies the underlying combat implementation. These are the closest integration points with its version-specific code.

- [GuardActivationMixin](src/main/java/com/mcrpg/core/mixin/GuardActivationMixin.java) replaces the guard activation branch of `EpicFightClientBoundPayloadHandler.handleSetSkillContainerValue`. The activation and deactivation logic is based on [Epic Fight 21.17.3.1 source](https://cdn.modrinth.com/data/vu3NZ5Ma/versions/8HHhJt6i/epic-fight-21.17.3.1-mc1.21.1-neoforge-sources.jar), Copyright (C) 2023 Epic Fight Team, under GNU GPL v3. MC RPG Core resolves the guarder from the packet entity ID so observers see the correct player raise their weapon.
- [SkillChangeAuthorization](src/main/java/com/mcrpg/core/combat/SkillChangeAuthorization.java) enforces server-side conditions related to `SkillBookScreen` and `SkillEditScreen`. Valid requests continue to Epic Fight's own mutation handler.
- [EquipmentAnimation](src/main/java/com/mcrpg/core/equipment/EquipmentAnimation.java) filters requests before `EpicFightServerBoundPayloadHandler.handleAnimatorControl`. [SheathedEquipmentLayers](src/main/java/com/mcrpg/core/client/equipment/SheathedEquipmentLayers.java) integrates with `PPlayerRenderer` and patched layers. The renderer uses installed item models. No Epic Fight textures, models or animation files are shipped here.

Install Epic Fight separately. Its asset license is distinct from its code license. MC RPG Core grants no rights to redistribute Epic Fight assets or Minecraft game files.

## Build tooling

[Gradle 9.2.1](https://github.com/gradle/gradle/tree/v9.2.1) uses the [Apache License 2.0](https://github.com/gradle/gradle/blob/v9.2.1/LICENSE). The repository includes its wrapper JAR and launcher scripts. The JAR carries `META-INF/LICENSE` and the scripts retain their copyright notices. Compare the wrapper and downloaded distribution with [Gradle's published checksums](https://gradle.org/release-checksums/). [ModDevGradle 2.0.148](https://github.com/neoforged/ModDevGradle) is a build plugin provided through the Gradle Plugin Portal under LGPL-2.1.

## Project license

MC RPG Core is licensed under the [GNU General Public License, version 3 only](LICENSE) (`GPL-3.0-only`). Third-party components, including the Gradle wrapper, retain their own licenses and copyright notices. Relative links to source files and the dependency manifest refer to the source distribution.
