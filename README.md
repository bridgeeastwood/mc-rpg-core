# MC RPG Core

![Java 21](https://img.shields.io/badge/Java-21-275D85)
![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-437349)
![NeoForge 21.1.219](https://img.shields.io/badge/NeoForge-21.1.219-B65023)
![Technical prototype](https://img.shields.io/badge/Status-Technical%20prototype-535D75)

A server-authoritative RPG systems prototype for Minecraft Java Edition, built with Java 21 and NeoForge.

**What happens if a player clicks Equip just as the item in that slot changes?** The client sends the UUID it saw. The server checks the current inventory, the player's equipment revision and the open menu before moving anything. A stale click leaves the replacement item in place.

[Build and run](BUILDING.md) · [Architecture and sequence diagrams](docs/architecture.md) · [Dependency and license notes](THIRD_PARTY.md)

## How it works

The equipment screen operates on Minecraft's own inventory. Drawing a weapon changes the selected slot and Epic Fight mode. Sheathing it frees the player's hand for utility items while a rendering layer displays the equipped weapon on the character.

| System | Implementation |
| --- | --- |
| Equipment | Longsword, greatsword, spear, paired daggers and armor. The server checks slot compatibility, item identity, level and combat state. |
| Progression and items | Player attachments store XP and claimed rewards. Item components carry minimum level, rarity, instance UUID, base power and upgrades. |
| Combat and networking | Epic Fight provides weapons, animation and combat. RPG Core validates skill changes and animation requests, blocks direct client stamina assignments and synchronizes equipment appearance. |
| Recovery and economy | PlayerRevive supplies downed state. Full death separates secured gear from recoverable inventory. Sales, dismantling and upgrades use expiring quotes and persisted receipts. |

## Three places to start reading

1. [EquipmentRequests](src/main/java/com/mcrpg/core/equipment/EquipmentRequests.java) ties a command to the current player object. A replacement player with the same account UUID does not inherit the previous ticket.
2. [EquipmentMove](src/main/java/com/mcrpg/core/equipment/EquipmentMove.java) checks the proposed move before changing either slot. The [model check](src/test/java/com/mcrpg/core/equipment/EquipmentMoveCheck.java) exercises both successful transfers and refusals.
3. [EquipmentAppearance](src/main/java/com/mcrpg/core/equipment/EquipmentAppearance.java) sends observers the weapon identity, item type and glint needed for rendering. The server retains ownership of the inventory.

## Try it locally

With a 64-bit JDK 21, run `.\gradlew.bat clean build` on Windows or `./gradlew clean build` on Linux or macOS. The build runs three model checks and produces `build/libs/rpgcore-0.1.0.jar`.

Install the JAR alongside **Epic Fight 21.17.3.1**, **PlayerRevive 2.1.2** and **CreativeCore 2.13.50** on both the client and the dedicated server. The [setup guide](BUILDING.md#author-a-longsword) walks through creating and inspecting a longsword on a fresh world.

## Verification and limits

Development has concluded at the prototype stage.

- **Automated checks** cover progression math and persistence codecs, equipment transfer rules and item identity across two stored schemas.
- **Dedicated server** testing confirmed mod loading, command registration, Superflat world creation, clean shutdown and restart with the same world.
- **Manual checks** confirmed client launch, connection, operator commands, initial level 1 and zero XP, and creation of a longsword and iron chestplate with distinct UUIDs, rare metadata and base power. The weapon's level requirement was inspected.

The runtime checks preceded a localization change to the sheathed-state message. The full equipment flow, combat, multiplayer synchronization, player persistence across reconnects, death recovery and revival remain unverified on this build. Schema 2 metadata can be decoded, but its affix effects are inactive.

## License and distribution

You may redistribute and modify MC RPG Core under the [GNU General Public License, version 3 only](LICENSE) (`GPL-3.0-only`). It is provided without warranty.

The build resolves external mods separately. Their binaries and assets are excluded from the JAR. See [Third-party software](THIRD_PARTY.md) for credits, license notices and the scope of the Epic Fight integration.

*Unofficial Minecraft mod. Neither Mojang nor Microsoft approves, endorses or maintains this project.*
