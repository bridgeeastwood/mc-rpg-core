# Architecture

The central constraint is **one inventory per player**. A screen can be stale, a player entity can be replaced and two swords can look identical. RPG Core keeps the authoritative stacks in Minecraft's inventory and checks a player's intent against that inventory on the server thread.

[Project overview](../README.md) · [Local setup](../BUILDING.md) · [Java packages](../src/main/java/com/mcrpg/core)

## System boundaries

```mermaid
flowchart LR
    subgraph Client
        UI[Equipment screens]
        Render[Body and hand layers]
    end
    subgraph Server
        Net[EquipmentControls and EquipmentRequests]
        Service[EquipmentService]
        Move[EquipmentMove]
        Mode[EquipmentControl]
        Inv[Native inventory]
        View[EquipmentAppearance]
    end
    UI -->|Intent| Net
    Net -->|Transfer| Service --> Move --> Inv
    Net -->|Activate or toggle| Mode
    Mode -->|Mode and selection| EF[Epic Fight]
    Inv -->|Inventory sync| UI
    Net -->|Owner view| UI
    Inv --> View -->|Tracking sync| Render
```

[RpgCore](../src/main/java/com/mcrpg/core/RpgCore.java) registers data components, attachments, commands, services and payload handlers. NeoForge event subscribers handle client input and rendering. The [mixin configuration](../src/main/resources/rpgcore.mixins.json) separates common injections from client-only code. This split matters because the dedicated server has no renderer.

## An equipment request

[EquipmentClient](../src/main/java/com/mcrpg/core/client/equipment/EquipmentClient.java) opens the screen through [EquipmentControls](../src/main/java/com/mcrpg/core/equipment/EquipmentControls.java). The server issues a view containing a session UUID, revision, menu ID, menu state and equipment flags. Opening the panel does not reserve slots. Activation is an explicit action.

```mermaid
sequenceDiagram
    participant C as EquipmentClient
    participant R as EquipmentRequests
    participant S as EquipmentService
    participant M as EquipmentMove
    participant I as Native inventory
    C->>R: Operation, storage slot, item UUID, ticket and menu state
    R->>R: Queue work and recheck the current player
    alt Actor replaced or disconnected
        R-->>R: Discard request for the old actor
    else Invalid ticket, menu or route
        R-->>C: Refusal and current state
    else Request admitted
        R->>S: Resolve source and destination
        S->>S: Check player state and native permissions
        opt Player can transfer
            S->>M: Validate inventory and proposed move
            M->>I: Read current stacks
            alt All checks pass
                M->>I: Clear source and place the same stack
                M-->>S: MOVED
                S->>S: Advance revision and refresh appearance
            else Conflict
                M-->>S: Reject before either slot changes
            end
        end
        S-->>R: Transfer result
        R-->>C: Updated view and inventory resync if still connected
    end
```

### Why three freshness checks?

| Check | Example it catches |
| --- | --- |
| Actor and ticket | A queued packet belongs to a player object that has since been replaced. [WeakActorState](../src/main/java/com/mcrpg/core/equipment/WeakActorState.java) associates tickets with object identity. A successful move advances the revision. |
| Menu ID and state | A different container is open or the inventory menu changed after the client prepared the request. |
| Expected item UUID | A different sword now occupies the same storage slot, even if it has the same type and rarity. |

[EquipmentRequests.apply](../src/main/java/com/mcrpg/core/equipment/EquipmentRequests.java) accepts an operation and a storage index from 1 to 35. The operation fixes the equipment slot. The payload cannot supply a player to modify or a stack to install.

[EquipmentService](../src/main/java/com/mcrpg/core/equipment/EquipmentService.java) checks the active connection, combat and animation state, cursor, selected utility slot, downed state and relevant native armor permissions. [EquipmentMove](../src/main/java/com/mcrpg/core/equipment/EquipmentMove.java) checks the two endpoints, level, slot compatibility and duplicate gear IDs across the player's 41 inventory positions. A second dagger requires a dagger in the main hand and must be removed first.

The move passes the original stack reference through a small slot adapter. Validation precedes the two assignments. That preserves components owned by other mods and keeps the move testable without running a server. The duplicate scan is local to this inventory. It cannot establish uniqueness across every chest, world or external mod.

## Slot reservation and combat

[EquipmentReservation](../src/main/java/com/mcrpg/core/equipment/EquipmentReservation.java) protects slot 0 and the offhand at 40. Armor occupies 36–39. The other eight hotbar positions remain available for utility items. Reserving real slots reduces inventory flexibility and requires checks on native actions such as clicks, swaps, drops and creative inventory packets.

[EquipmentControl](../src/main/java/com/mcrpg/core/equipment/EquipmentControl.java) coordinates the selected slot with Epic Fight mode. Drawing requires an eligible loadout and selects slot 0. Sheathing selects a utility slot. A refused mode change restores the prior selection and drawn flag. A newly initialized player with reserved equipment starts sheathed.

- [SkillChangeAuthorization](../src/main/java/com/mcrpg/core/combat/SkillChangeAuthorization.java) checks the sender, skill registry, category, slot, passive limits and applicable book or learned-skill requirements. An admitted request continues through Epic Fight's handler.
- [EquipmentAnimation](../src/main/java/com/mcrpg/core/equipment/EquipmentAnimation.java) checks the requested action, motion and weapon capabilities. Its policy distinguishes emotes, living motions and attacks.
- [StaminaAuthorityMixin](../src/main/java/com/mcrpg/core/mixin/StaminaAuthorityMixin.java) cancels direct client assignments to stamina. Epic Fight owns the server's skill costs and regeneration.

These injections target the pinned version of Epic Fight. A successful compilation cannot prove that every injection applies or that every client interaction works.

## Item identity and persistence

```mermaid
flowchart TD
    Grant[Weapon with minimum level] --> Stack[ItemStack]
    Rarity[Optional rarity] --> Stack
    Power[RpgGearPower.author] -->|Create or retain UUID| Data[Schema 1 gear data]
    Data -->|gear_power component| Stack
    Stack -->|Validated move| Equipped[Native equipment slot]
    Equipped -->|Player save| Disk[Player data]
    Disk -->|Decode components| Restored[Restored stack with same UUID]
    Equipped -->|While sheathed| Appearance[Weapon UUID, type and glint]
    Appearance -->|Tracking sync| Layer[Client render layer]
```

[RpgItemComponents](../src/main/java/com/mcrpg/core/item/RpgItemComponents.java) registers persistence and wire codecs for rarity and gear power. [RpgEquipment](../src/main/java/com/mcrpg/core/equipment/RpgEquipment.java) registers the minimum level separately. [RpgGearPower.author](../src/main/java/com/mcrpg/core/item/RpgGearPower.java) assigns an instance UUID on first use and retains it on reauthoring. A save and reload preserves the logical ID, while the in-memory object can change.

[RpgGearData](../src/main/java/com/mcrpg/core/item/RpgGearData.java) distinguishes schema 1 from schema 2 with its required snapshot. The legacy power path rejects schema 2 to preserve snapshot data. The presence of an affix in saved metadata does not activate a combat effect.

| State | Owner and lifetime |
| --- | --- |
| Progression | [ProgressionAttachment](../src/main/java/com/mcrpg/core/progression/ProgressionAttachment.java) persists total XP and claimed reward keys, copies state on death and syncs to the owner. Level is derived from XP. |
| Equipment | The reservation flag persists and copies on death. Drawn state is synchronized but transient. The network ticket belongs to a particular live player object. |
| Appearance | [EquipmentAppearance](../src/main/java/com/mcrpg/core/equipment/EquipmentAppearance.java) publishes an entity-local view. [SheathedEquipmentLayers](../src/main/java/com/mcrpg/core/client/equipment/SheathedEquipmentLayers.java) constructs temporary rendering inputs. These never enter the inventory. |
| Economy and recovery | Player attachments hold the wallet, receipts and recovery state. World-level SavedData records economy and upgrade operations across players. |

## Failure boundaries

[EconomyService](../src/main/java/com/mcrpg/core/economy/EconomyService.java) binds a quote to the live actor, selected slot, stack snapshot and expiry tick. A matching confirmation consumes the ticket even when a later check fails. The service rechecks the price and considers both player receipts and the [world ledger](../src/main/java/com/mcrpg/core/economy/EconomyLedger.java). Dismantling checks available space before consuming the item. [UpgradeService](../src/main/java/com/mcrpg/core/upgrade/UpgradeService.java) tracks steps per instance so that one upgrade does not consume all future steps.

[PlayerReviveBridge](../src/main/java/com/mcrpg/core/revive/PlayerReviveBridge.java) reads the current downed state. On full death, [DeathInventory](../src/main/java/com/mcrpg/core/death/DeathInventory.java) separates secured hotbar, armor and offhand stacks from the recovery cache. [DeathRecoveryService](../src/main/java/com/mcrpg/core/death/DeathRecoveryService.java) plans emerald payment and placement before changing the inventory. A failed save triggers a rollback attempt. If that rollback cannot be saved, the service requests a server halt.

The design trades additional synchronous save work for explicit failure handling. Player data and world ledgers are separate writes. The checks reduce replay and loss risks within these operations without providing a general crash-atomic transaction across files.
