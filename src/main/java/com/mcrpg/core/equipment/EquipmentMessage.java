package com.mcrpg.core.equipment;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Presentation identifiers only. These do not authorize or retry equipment operations. */
public enum EquipmentMessage {
    BUSY, ALREADY_ACTIVE, ACTIVATE_MINING, CLEAR_HANDS, FREE_UTILITY, INVALID_LOADOUT,
    ACTIVATED, INACTIVE, ACTION_LOCK, WEAPON_REQUIRED, MODE_REFUSED, FREE_UTILITY_SHEATHE,
    DRAWN, SHEATHED, CLOSE_MENU, OPEN, STALE, REFUSED, MOVED, INVALID_ACTOR, STALE_MENU;

    public String key(){return "message.rpgcore.equipment."+name().toLowerCase(Locale.ROOT);}
    public static Component component(String value){
        for(var message:values())if(message.key().equals(value))return Component.translatable(value);
        // Retain literal compatibility with older servers/unknown text; never invent a successful outcome.
        return Component.literal(value);
    }
    public static EquipmentMessage outcome(EquipmentRequests.Outcome result){
        return switch(result){
            case MOVED -> MOVED;
            case INVALID_ACTOR -> INVALID_ACTOR;
            case INACTIVE -> INACTIVE;
            case STALE_TICKET -> STALE;
            case STALE_MENU -> STALE_MENU;
            case REFUSED -> REFUSED;
        };
    }
}
