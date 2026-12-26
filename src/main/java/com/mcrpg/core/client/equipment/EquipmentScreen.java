package com.mcrpg.core.client.equipment;

import com.mcrpg.core.equipment.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Small control panel over the native inventory; no custom container or mirrored ItemStack list. */
public final class EquipmentScreen extends Screen {
    private int selected=9,hovered=-1;
    private Button activate,main,off,unmain,unoff,toggle;
    public EquipmentScreen(){super(Component.translatable("screen.rpgcore.equipment.title"));}
    void selectStorage(int slot){if(slot>=1&&slot<=35)selected=slot;}
    private int left(){return Math.max(2,width/2-158);}
    private int top(){return Math.max(8,(height-230)/2);}
    @Override protected void init(){
        int x=left()+186,y=top()+26;
        addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.armor"),b->minecraft.setScreen(new EquipmentArmorScreen(this,selected))).bounds(left()+92,top(),86,20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.overview"),b->minecraft.setScreen(new EquipmentOverviewScreen(this))).bounds(x,top(),130,20).build());
        activate=addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.activate"),b->EquipmentClient.send(EquipmentControls.Action.ACTIVATE)).bounds(x,y,130,20).build());
        main=addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.equip_main"),b->EquipmentClient.move(EquipmentRequests.Operation.EQUIP_MAIN,selected)).bounds(x,y+24,130,20).build());
        off=addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.equip_off"),b->EquipmentClient.move(EquipmentRequests.Operation.EQUIP_OFF,selected)).bounds(x,y+48,130,20).build());
        unmain=addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.unequip_main"),b->EquipmentClient.move(EquipmentRequests.Operation.UNEQUIP_MAIN,selected)).bounds(x,y+72,130,20).build());
        unoff=addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.unequip_off"),b->EquipmentClient.move(EquipmentRequests.Operation.UNEQUIP_OFF,selected)).bounds(x,y+96,130,20).build());
        toggle=addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.toggle"),b->EquipmentClient.send(EquipmentControls.Action.TOGGLE)).bounds(x,y+120,130,20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.back"),b->onClose()).bounds(x,y+144,130,20).build());
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(yesman.epicfight.client.input.EpicFightKeyMappings.SWITCH_MODE.matches(key,scan)){
            EquipmentClient.send(EquipmentControls.Action.TOGGLE);return true;
        }
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void onClose(){minecraft.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player));}
    private void slot(GuiGraphics g,int nativeSlot,int x,int y,int mouseX,int mouseY){
        g.fill(x,y,x+18,y+18,nativeSlot==selected?0xffbfa455:0xff555b66);
        g.fill(x+1,y+1,x+17,y+17,0xff22252c);
        var stack=minecraft.player.getInventory().getItem(nativeSlot);
        g.renderItem(stack,x+1,y+1);g.renderItemDecorations(font,stack,x+1,y+1);
        if(mouseX>=x&&mouseX<x+18&&mouseY>=y&&mouseY<y+18&&!stack.isEmpty())
            hovered=nativeSlot;
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        renderBackground(g,mouseX,mouseY,partial);super.render(g,mouseX,mouseY,partial);
        var state=EquipmentClient.view();boolean active=state!=null&&state.active(),ready=!EquipmentClient.pending();
        activate.active=ready&&!active;main.active=off.active=unmain.active=unoff.active=toggle.active=ready&&active;
        int x=left(),y=top();hovered=-1;
        g.drawString(font,title,x,y,0xffffff);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.main"),x,y+24,0xcccccc);slot(g,0,x+54,y+20,mouseX,mouseY);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.off"),x+88,y+24,0xcccccc);slot(g,40,x+140,y+20,mouseX,mouseY);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.backpack"),x,y+48,0xcccccc);
        for(int i=9;i<36;i++)slot(g,i,x+(i-9)%9*20,y+62+(i-9)/9*20,mouseX,mouseY);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.hotbar"),x,y+126,0xcccccc);
        for(int i=1;i<=8;i++)slot(g,i,x+(i-1)*20,y+140,mouseX,mouseY);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.selected",selected),x,y+166,0xffffaa);
        g.drawString(font,Component.translatable(active?(state.drawn()?"screen.rpgcore.equipment.drawn":"screen.rpgcore.equipment.sheathed"):"screen.rpgcore.equipment.inactive"),x,y+182,0xaaddff);
        if(state!=null){
            var lines=font.split(EquipmentMessage.component(state.message()),Math.min(width-8,316));
            for(int i=0;i<Math.min(3,lines.size());i++)g.drawString(font,lines.get(i),x,y+202+i*9,0xffffff);
        }
        if(hovered>=0)g.renderTooltip(font,minecraft.player.getInventory().getItem(hovered),mouseX,mouseY);
    }
    @Override public boolean mouseClicked(double mouseX,double mouseY,int button){
        if(button==0){
            int x=left(),y=top();
            for(int i=1;i<36;i++){
                int sx=i<9?x+(i-1)*20:x+(i-9)%9*20;
                int sy=i<9?y+140:y+62+(i-9)/9*20;
                if(mouseX>=sx&&mouseX<sx+18&&mouseY>=sy&&mouseY<sy+18){selected=i;return true;}
            }
        }
        return super.mouseClicked(mouseX,mouseY,button);
    }
}
