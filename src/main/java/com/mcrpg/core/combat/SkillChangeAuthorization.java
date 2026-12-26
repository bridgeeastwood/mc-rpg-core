package com.mcrpg.core.combat;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import yesman.epicfight.network.client.CPChangeSkill;
import yesman.epicfight.registry.entries.EpicFightItems;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.SkillCategories;
import yesman.epicfight.skill.SkillSlot;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.gamerule.EpicFightGameRules;
import yesman.epicfight.world.item.SkillBookItem;

/** Admission only. Accepted requests retain the pinned native mutation/consumption/sync path. */
public final class SkillChangeAuthorization {
 private SkillChangeAuthorization() {}
 public static boolean permits(CPChangeSkill request,IPayloadContext context) {
  if(request==null || context==null || !(context.player() instanceof ServerPlayer player))return false;
  if(!player.server.isSameThread() || !player.isAlive() || player.isRemoved()
   || player.server.getPlayerList().getPlayer(player.getUUID())!=player
   || player.connection==null || player.connection.player!=player || !player.connection.isAcceptingMessages())return false;
  var patch=EpicFightCapabilities.getServerPlayerPatch(player);
  if(patch==null || patch.uninitialized() || patch.getOriginal()!=player)return false;
  SkillSlot slot=request.skillSlot();
  if(slot==null || !SkillSlot.ENUM_MANAGER.universalValues().stream().anyMatch(s->s==slot) || !slot.category().learnable())return false;
  var container=patch.getSkill(slot);
  if(container==null || container.getExecutor()!=patch || container.getSlot()!=slot)return false;
  int index=request.skillBookSlotIndex();
  if(index < -1 || (index!=-1 && index!=40 && index!=player.getInventory().selected))return false;
  if(request.skill()!=null && (!request.skill().isBound() || request.skill().unwrapKey().isEmpty()
   || yesman.epicfight.registry.EpicFightRegistries.SKILL
    .getHolder(request.skill().unwrapKey().orElseThrow().location()).orElse(null)!=request.skill()))return false;
  Skill skill=Skill.skillOrNull(request.skill());
  if(skill!=null && (skill.getCategory()!=slot.category() || !skill.getCategory().learnable()))return false;
  // A skill cannot be installed twice through the client UI, even in two passive slots.
  if(skill!=null && patch.getSkillContainerFor(skill).filter(other->other!=container).isPresent())return false;
  if(skill!=null && slot instanceof SkillSlots && slot.category()==SkillCategories.PASSIVE && container.isEmpty()) {
   long count=patch.getPlayerSkills().listSkillContainers().filter(c->c.getSlot() instanceof SkillSlots
    && c.getSlot().category()==SkillCategories.PASSIVE && !c.isEmpty()).count();
   if(count>=EpicFightGameRules.MAX_PASSIVE_SKILLS.getRuleValue(player.level()))return false;
  }
  if(index==-1) {
   // Unequip requires no invented skill/book. Native Creative cooldown exemption is server-owned.
   return !container.onReplaceCooldown() && (skill==null || player.isCreative() || patch.getPlayerSkills().hasLearned(skill));
  }
  if(skill==null)return false;
  var book=player.getInventory().getItem(index);
  if(!book.is(EpicFightItems.SKILLBOOK.get()) || book.isEmpty() || (!player.isCreative() && book.getCount()!=1))return false;
  if(SkillBookItem.getContainSkill(book).filter(holder->holder.value()==skill).isEmpty())return false;
  Skill prior=skill.getPriorSkill();
  // Mirrors native book UI: predecessor must currently be equipped, not merely learned.
  return (prior==null || patch.getSkillContainerFor(prior).isPresent()) && container.getSkill()!=skill;
 }
}