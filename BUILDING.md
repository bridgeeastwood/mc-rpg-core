# Building and running MC RPG Core

## Build from a clean checkout

Install a 64-bit **JDK 21**. Set `JAVA_HOME` to that JDK and check `java -version`. The wrapper downloads Gradle 9.2.1. ModDevGradle 2.0.148 sets up Minecraft Java Edition 1.21.1 and NeoForge 21.1.219. Allow network access for the first build. A local game installation is unnecessary for compilation.

From the repository root, run the following in PowerShell.

```powershell
.\gradlew.bat --no-daemon clean build
```

On Linux or macOS, use `./gradlew --no-daemon clean build`. To isolate downloads and configuration, point `GRADLE_USER_HOME` at an empty directory outside the checkout before building.

The output is **`build/libs/rpgcore-0.1.0.jar`**. Gradle resolves three compile-only mods through Modrinth Maven. The JAR does not include them.

The JAR contains `META-INF/LICENSE` and `META-INF/THIRD_PARTY.md`. When sharing a binary, provide the matching [GPL v3](LICENSE) Corresponding Source, including the build scripts. Keep the notices with both distributions.

## Automated checks

Use `.\gradlew.bat check` or `./gradlew check` to run the same model checks without assembling a JAR. Each name below is also a Gradle task.

| Task | Scope |
| --- | --- |
| `checkProgressionState` | Level boundaries, overflow, one-time awards and NBT round trips |
| `checkEquipmentMove` | Storage routes, level checks, occupied slots, stale identity and item conservation |
| `checkItemIdentity` | Two gear schemas, NBT and network codecs, invalid metadata and a custody model |

The checks use Java entry points. Gradle's JUnit `test` task is disabled, so look for the three tasks above in the build output. They do not start Minecraft or test mixin injection.

## Install on both sides

Use the exact versions below. The integration targets specific Epic Fight methods. A newer mod or loader version may be incompatible.

| Component | Installation |
| --- | --- |
| Minecraft Java Edition 1.21.1 | Use the official launcher and a legitimate account. |
| [NeoForge 21.1.219 installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.219/neoforge-21.1.219-installer.jar) | Install the loader separately for the server and client. |
| [Epic Fight 21.17.3.1](https://modrinth.com/mod/epic-fight/version/8HHhJt6i) | Weapons, combat and animation |
| [PlayerRevive 2.1.2](https://modrinth.com/mod/playerrevive/version/LS7UoW1b) | Downed state and revival |
| [CreativeCore 2.13.50](https://modrinth.com/mod/creativecore/version/v1GIKf4i) | Required by PlayerRevive |

Download the **NeoForge 1.21.1** binaries listed in [DEPENDENCIES.json](DEPENDENCIES.json). Compare their SHA-256 values with the manifest, for example with `Get-FileHash -Algorithm SHA256 .\mods\*.jar` in PowerShell. Each `mods` folder needs the three dependency JARs plus RPG Core. Keep the loader installer outside `mods`.

### Dedicated server

1. Put the installer in a new server directory. From that directory run `java -jar neoforge-21.1.219-installer.jar --installServer`. Create `mods` and add all four JARs.
2. Read the [Minecraft EULA](https://www.minecraft.net/en-us/eula). Only if you accept it, set `eula=true` in `eula.txt`. Create the file if needed.
3. Before generating the first world, add the following settings to `server.properties` for a local demonstration. Use a new level name. Changing generator settings does not convert an existing world.

```properties
server-ip=127.0.0.1
server-port=25565
online-mode=true
enable-rcon=false
enable-command-block=false
level-name=rpg_demo
level-type=minecraft:flat
generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains","features":false,"lakes":false}
generate-structures=false
difficulty=normal
gamemode=survival
hardcore=false
```

4. Run `.\run.bat nogui` on Windows or `sh run.sh nogui` on Linux. Wait for `Done`. The loopback address limits connections to this computer. Use `stop` in the server console for a normal save and shutdown.

### Client

Launch vanilla 1.21.1 once and close the game and launcher. Run the NeoForge installer with Java 21 and choose **Install client**. In the launcher, create an installation for `neoforge-21.1.219` with a separate game directory. Place the same four JARs in its `mods` folder. Start that installation, then join `127.0.0.1:25565` through **Multiplayer**.

See the official [server](https://docs.neoforged.net/user/docs/server/) and [client](https://docs.neoforged.net/user/docs/client/) instructions for installer details.

## Author a longsword

Use a fresh Survival character before activating equipment. In the server console, use `list` to find your exact player name, then `op <player>` with that name. Grant operator access only to trusted users. The gear authoring and XP award commands require permission level 2 or higher.

Run these commands **in game**, one at a time.

```text
/rpgxp
/rpggear give_longsword @s 2
```

Select the new iron longsword in your main hand. The grant sets a minimum level of 2. An ordinary item and a level-tagged item both lack the RPG instance data required for transfers until you author the gear.

```text
/rpgitem set_rarity rare
/rpgpower set_base 6
/rpgpower inspect
/rpggear inspect @s
```

`set_rarity` sets metadata. `set_base` assigns schema 1 power and creates the instance UUID on first use. Repeating it on the same item preserves its UUID. Inspection should show rare gear, base power 6 and an unmet level requirement on a new level 1 character.

To try the next step, run `/rpgxp award @s 100` once on a character with zero XP. Check `/rpgxp` and `/rpggear inspect @s` again. The expected level is 2.

### Explore the equipment panel

Move the weapon into the backpack. In Mining mode, out of combat, clear the first hotbar slot, offhand and cursor. Select an empty hotbar slot from 2 through 9. Open **E → RPG gear** or `/rpgequipment` and select **Activate equipment**. Activation reserves the hand slots persistently for this character.

Select the sword in **Backpack**, choose **Equip main hand** and try **Draw / Sheathe**. To store it, sheathe the weapon, select an empty destination and choose **Store main hand**. The intended behavior is described in the [architecture guide](docs/architecture.md). See the [verification limits](README.md#verification-and-limits) before treating these steps as tested gameplay.
