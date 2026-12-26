package com.mcrpg.core.client.equipment;

import com.mcrpg.core.equipment.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Request-only armor controls over the same native inventory. No container or ItemStack custody. */
public final class EquipmentArmorScreen extends Screen {
    private static final int[] ARMOR={39,38,37,36};
    private static final String[] NAMES={"head","chest","legs","feet"};
    private static final EquipmentRequests.Operation[] EQUIP={EquipmentRequests.Operation.EQUIP_HEAD,EquipmentRequests.Operation.EQUIP_CHEST,EquipmentRequests.Operation.EQUIP_LEGS,EquipmentRequests.Operation.EQUIP_FEET};
    private static final EquipmentRequests.Operation[] STORE={EquipmentRequests.Operation.UNEQUIP_HEAD,EquipmentRequests.Operation.UNEQUIP_CHEST,EquipmentRequests.Operation.UNEQUIP_LEGS,EquipmentRequests.Operation.UNEQUIP_FEET};
    private final EquipmentScreen parent;
    private final java.util.List<Button> actions=new java.util.ArrayList<>();
    private int selected,hovered=-1;
    EquipmentArmorScreen(EquipmentScreen parent,int selected){
        super(Component.translatable("screen.rpgcore.equipment.armor"));
        this.parent=parent;this.selected=selected;
    }
    private int left(){return Math.max(2,width/2-158);}
    private int top(){return Math.max(8,(height-230)/2);}
    @Override protected void init(){
        actions.clear();
        for(int row=0;row<4;row++){
            final int index=row;
            int x=left()+206,y=top()+34+row*40;
            actions.add(addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.equip"),
                    b->EquipmentClient.move(EQUIP[index],selected)).bounds(x,y,51,20).build()));
            actions.add(addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.store"),
                    b->EquipmentClient.move(STORE[index],selected)).bounds(x+55,y,55,20).build()));
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.rpgcore.equipment.back"),b->onClose())
                .bounds(left()+206,top()+182,110,20).build());
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){parent.selectStorage(selected);minecraft.setScreen(parent);}
    private void slot(GuiGraphics g,int index,int x,int y,int mx,int my){
        g.fill(x,y,x+18,y+18,index==selected?0xffbfa455:0xff555b66);
        g.fill(x+1,y+1,x+17,y+17,0xff22252c);
        var s=minecraft.player.getInventory().getItem(index);
        g.renderItem(s,x+1,y+1);g.renderItemDecorations(font,s,x+1,y+1);
        if(mx>=x&&mx<x+18&&my>=y&&my<y+18&&!s.isEmpty())hovered=index;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g,mx,my,partial);super.render(g,mx,my,partial);
        var state=EquipmentClient.view();
        for(var b:actions)b.active=state!=null&&state.active()&&!EquipmentClient.pending();
        int x=left(),y=top();hovered=-1;
        g.drawString(font,title,x,y,0xffffff);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.backpack"),x,y+48,0xcccccc);
        for(int i=9;i<36;i++)slot(g,i,x+(i-9)%9*20,y+62+(i-9)/9*20,mx,my);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.hotbar"),x,y+126,0xcccccc);
        for(int i=1;i<=8;i++)slot(g,i,x+(i-1)*20,y+140,mx,my);
        g.drawString(font,Component.translatable("screen.rpgcore.equipment.selected",selected),x,y+166,0xffffaa);
        for(int row=0;row<4;row++){
            g.drawString(font,Component.translatable("screen.rpgcore.equipment."+NAMES[row]),x+206,y+22+row*40,0xcccccc);
            slot(g,ARMOR[row],x+184,y+34+row*40,mx,my);
        }
        if(state!=null){
            var lines=font.split(EquipmentMessage.component(state.message()),316);
            for(int i=0;i<Math.min(3,lines.size());i++)g.drawString(font,lines.get(i),x,y+202+i*9,0xffffff);
        }
        if(hovered>=0)g.renderTooltip(font,minecraft.player.getInventory().getItem(hovered),mx,my);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0)for(int i=1;i<36;i++){
            int x=left()+(i<9?(i-1)*20:(i-9)%9*20);
            int y=top()+(i<9?140:62+(i-9)/9*20);
            if(mx>=x&&mx<x+18&&my>=y&&my<y+18){selected=i;return true;}
        }
        return super.mouseClicked(mx,my,button);
    }
}
