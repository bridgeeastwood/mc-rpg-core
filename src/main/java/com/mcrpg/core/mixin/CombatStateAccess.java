package com.mcrpg.core.mixin;
import net.minecraft.world.damagesource.CombatTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
/** Read native combat status without inventing an equipment cooldown or changing it. */
@Mixin(CombatTracker.class)
public interface CombatStateAccess {
    @Accessor("inCombat") boolean rpgcore$inCombat();
}
