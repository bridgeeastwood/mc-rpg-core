package com.mcrpg.core.equipment;

import java.util.HashSet;
import java.util.Objects;
import java.util.UUID;

/** Synchronous move kernel. No stack copies, retained inventory, packet entry or saved shadow state. */
final class EquipmentMove {
    record Gear(UUID id, boolean weapon, boolean dagger, int requiredLevel, int armorSlot) {
        Gear(UUID id, boolean weapon, boolean dagger, int requiredLevel) { this(id,weapon,dagger,requiredLevel,-1); }
        Gear {
            Objects.requireNonNull(id);
            if (requiredLevel < 1 || armorSlot != -1 && (!armor(armorSlot) || weapon || dagger))
                throw new IllegalArgumentException("Invalid equipment descriptor");
        }
    }
    record Request(int from, int to, UUID expectedItem) {}
    enum Result { MOVED, INVALID_ROUTE, STALE_ITEM, OCCUPIED, INVALID_GEAR, INVALID_LOADOUT, DUPLICATE_ID, LEVEL_REQUIRED }
    interface Slots<T> {
        T stack(int slot);
        boolean empty(T stack);
        /** null means ordinary/non-RPG item; malformed RPG data must throw. */
        Gear gear(T stack);
        /** Must only replace an already validated native slot, without callbacks. */
        void put(int slot, T stack);
        T emptyStack();
    }
    static boolean storage(int slot) { return slot >= 1 && slot <= 35; }
    static boolean armor(int slot) { return slot >= 36 && slot <= 39; }
    static boolean equipment(int slot) { return slot == 0 || slot == 40 || armor(slot); }

    static <T> Result move(Slots<T> slots, Request request, int playerLevel) {
        if (request == null || request.expectedItem == null
                || !(storage(request.from) && equipment(request.to) || equipment(request.from) && storage(request.to)))
            return Result.INVALID_ROUTE;
        T source;
        try {
            var ids = new HashSet<UUID>();
            for (int index = 0; index <= 40; index++) {
                T stack = slots.stack(index);
                if (slots.empty(stack)) continue;
                Gear gear = slots.gear(stack);
                if (gear != null && !ids.add(gear.id)) return Result.DUPLICATE_ID;
            }
            T main = slots.stack(0), off = slots.stack(40);
            Gear mainGear = slots.empty(main) ? null : slots.gear(main);
            Gear offGear = slots.empty(off) ? null : slots.gear(off);
            if (!slots.empty(main) && (mainGear == null || !mainGear.weapon)
                    || !slots.empty(off) && (offGear == null || !offGear.dagger || mainGear == null || !mainGear.dagger))
                return Result.INVALID_LOADOUT;
            source = slots.stack(request.from);
            Gear incoming = slots.empty(source) ? null : slots.gear(source);
            if (incoming == null || !incoming.id.equals(request.expectedItem)) return Result.STALE_ITEM;
            if (!slots.empty(slots.stack(request.to))) return Result.OCCUPIED;
            // Unequip is allowed even after a level downgrade; admission is checked only on equip.
            if (equipment(request.to) && playerLevel < incoming.requiredLevel) return Result.LEVEL_REQUIRED;
            if (request.to == 0 && !incoming.weapon) return Result.INVALID_GEAR;
            if (armor(request.to) && incoming.armorSlot != request.to
                    || armor(request.from) && incoming.armorSlot != request.from) return Result.INVALID_GEAR;
            if (request.to == 40 && (!incoming.dagger || mainGear == null || !mainGear.dagger))
                return Result.INVALID_LOADOUT;
            if (request.from == 0 && !slots.empty(off)) return Result.INVALID_LOADOUT;
        } catch (IllegalArgumentException malformed) {
            return Result.INVALID_GEAR;
        }
        // Preflight is complete; no data decoding or callback runs between these native list assignments.
        slots.put(request.from, slots.emptyStack());
        slots.put(request.to, source);
        return Result.MOVED;
    }
}