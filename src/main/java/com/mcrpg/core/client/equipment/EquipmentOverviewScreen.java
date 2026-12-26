package com.mcrpg.core.client.equipment;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/** Read-only view of the live native inventory and player. No container, copies or transfer route. */
public final class EquipmentOverviewScreen extends Screen {
    private final Screen parent;
    private int hovered=-1;
    public EquipmentOverviewScreen(Screen parent){
        super(Component.translatable("screen.rpgcore.equipment.overview"));
        this.parent=parent;
    }
    private int left(){return Math.max(2,(width-316)/2);}
    private int top(){return Math.max(4,(height-230)/2);}
    @Override protected void init(){
        addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.back_controls"),b->onClose())
                .bounds(left()+68,top()+206,180,20).build());
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.setScreen(minecraft.player==null?null:parent);}
    private void slot(GuiGraphics g,int nativeSlot,int x,int y,int mx,int my){
        g.fill(x,y,x+18,y+18,0xff555b66);
        g.fill(x+1,y+1,x+17,y+17,0xff22252c);
        var stack=minecraft.player.getInventory().getItem(nativeSlot);
        g.renderItem(stack,x+1,y+1);g.renderItemDecorations(font,stack,x+1,y+1);
        if(mx>=x&&mx<x+18&&my>=y&&my<y+18&&!stack.isEmpty())hovered=nativeSlot;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);
        super.render(g,mx,my,partial);
        if(minecraft.player==null)return;
        int x=left(),y=top();hovered=-1;
        g.drawString(font,title,x,y,0xffffff);
        slot(g,39,x,y+38,mx,my);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.head"),x+23,y+43,0xcccccc);
        slot(g,38,x,y+66,mx,my);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.chest"),x+23,y+71,0xcccccc);
        slot(g,37,x,y+94,mx,my);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.legs"),x+23,y+99,0xcccccc);
        slot(g,36,x,y+122,mx,my);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.feet"),x+23,y+127,0xcccccc);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.main"),x+236,y+37,0xcccccc);
        slot(g,0,x+254,y+51,mx,my);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.off"),x+236,y+99,0xcccccc);
        slot(g,40,x+254,y+113,mx,my);
        g.fill(x+87,y+25,x+213,y+169,0xff22252c);
        // Vanilla owns temporary view rotations and scissoring; render the actual player/gear.
        InventoryScreen.renderEntityInInventoryFollowsMouse(g,x+88,y+26,x+212,y+168,
                52,.0625F,mx,my,minecraft.player);
        var state=EquipmentClient.view();
        g.drawString(font,Component.translatable(state==null||!state.active()?"screen.rpgcore.equipment.inactive":
                state.drawn()?"screen.rpgcore.equipment.drawn":"screen.rpgcore.equipment.sheathed"),x,y+175,0xaaddff);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.read_only"),x,y+190,0xcccccc);
        if(hovered>=0)g.renderTooltip(font,minecraft.player.getInventory().getItem(hovered),mx,my);
    }
}
