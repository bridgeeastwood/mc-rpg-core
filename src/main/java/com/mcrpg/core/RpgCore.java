package com.mcrpg.core;

import com.mcrpg.core.coin.CoinAttachment;
import com.mcrpg.core.coin.CoinCommands;
import com.mcrpg.core.death.DeathAttachments;
import com.mcrpg.core.death.DeathRecoveryService;
import com.mcrpg.core.economy.EconomyAttachments;
import com.mcrpg.core.economy.EconomyCommands;
import com.mcrpg.core.equipment.EquipmentRequests;
import com.mcrpg.core.equipment.EquipmentReservation;
import com.mcrpg.core.equipment.RpgEquipment;
import com.mcrpg.core.equipment.RpgEquipmentCommands;
import com.mcrpg.core.item.RpgGearPowerCommands;
import com.mcrpg.core.item.RpgItemCommands;
import com.mcrpg.core.item.RpgItemComponents;
import com.mcrpg.core.loot.UpgradeMaterial;
import com.mcrpg.core.progression.ProgressionAttachment;
import com.mcrpg.core.progression.ProgressionCommands;
import com.mcrpg.core.revive.PlayerReviveBridge;
import com.mcrpg.core.upgrade.UpgradeAttachments;
import com.mcrpg.core.upgrade.UpgradeCommands;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(RpgCore.MOD_ID)
public final class RpgCore {
    public static final String MOD_ID = "rpgcore";

    public RpgCore(IEventBus modBus) {
        ProgressionAttachment.register(modBus);
        CoinAttachment.register(modBus);
        CoinCommands.register();
        EconomyAttachments.register(modBus);
        EconomyCommands.register();
        UpgradeAttachments.register(modBus);
        UpgradeCommands.register();
        DeathAttachments.register(modBus);
        UpgradeMaterial.register(modBus);
        ProgressionCommands.register();
        RpgEquipment.register(modBus);
        EquipmentReservation.register(modBus);
        EquipmentRequests.register(modBus);
        RpgEquipmentCommands.register();
        RpgItemComponents.register(modBus);
        RpgItemCommands.register();
        RpgGearPowerCommands.register();
        PlayerReviveBridge.register();
        DeathRecoveryService.register();
    }
}
