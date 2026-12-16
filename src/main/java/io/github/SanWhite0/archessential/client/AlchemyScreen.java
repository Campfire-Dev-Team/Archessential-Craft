package io.github.SanWhite0.archessential.client;
import io.github.SanWhite0.archessential.alchemy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
public final class AlchemyScreen extends AbstractContainerScreen<AlchemyMenu>{
 private final Button[] selectors=new Button[8];private Button toggle,drain;
 public AlchemyScreen(AlchemyMenu m,Inventory i,Component n){super(m,i,n);imageWidth=222;imageHeight=232;}
 protected void init(){super.init();
  if(menu.kind==MachineKind.DISTILLER){button(132,76,35,0,"bottle");drain=button(170,76,44,1,"drain");
   for(int i=0;i<8;i++){final int id=i;selectors[i]=addRenderableWidget(Button.builder(Component.literal(i==0?"A":Integer.toString(i)),b->send(10+id)).bounds(leftPos+8+i*26,topPos+115,24,18).tooltip(Tooltip.create(i==0?Component.translatable("gui.archessential.auto"):Essences.name(i-1))).build());}
  }else{button(8,103,54,2,"charge");button(65,103,54,4,"cancel");}
  toggle=button(159,5,55,3,"toggle");
 }
 private Button button(int x,int y,int w,int id,String key){return addRenderableWidget(Button.builder(Component.translatable("gui.archessential."+key),b->send(id)).bounds(leftPos+x,topPos+y,w,18).build());}
 private void send(int id){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
 private void slot(GuiGraphics g,int x,int y){g.fill(x-1,y-1,x+17,y+17,0xff373737);g.fill(x,y,x+17,y+17,0xffffffff);g.fill(x,y,x+16,y+16,0xff8b8b8b);}
 protected void renderBg(GuiGraphics g,float partial,int mx,int my){
  int x=leftPos,y=topPos;g.fill(x,y,x+imageWidth,y+imageHeight,0xff373737);g.fill(x+1,y+1,x+imageWidth-1,y+imageHeight-1,0xfff5f5f5);g.fill(x+3,y+3,x+imageWidth-3,y+imageHeight-3,0xffc6c6c6);g.fill(x+4,y+4,x+imageWidth-4,y+24,0xffb2b7b7);
  for(var s:menu.slots)slot(g,x+s.x,y+s.y);
  int f=24*Math.min(menu.data.get(1),Math.max(1,menu.data.get(2)))/Math.max(1,menu.data.get(2));
  g.fill(x+95,y+39,x+119,y+45,0xff8b8b8b);g.fill(x+95,y+39,x+95+f,y+45,0xffefe8ce);
  if(menu.kind==MachineKind.DISTILLER){int c=menu.data.get(4)>0?0xffdc8834:0xff777777;g.fill(x+31,y+56,x+37,y+67,c);g.fill(x+29,y+60,x+39,y+67,c);for(int i=0;i<7;i++){int sx=x+8+i%4*52,sy=y+95+i/4*10;g.fill(sx,sy+1,sx+3,sy+8,0xff000000|Essences.COLORS[i]);g.drawString(font,Component.literal((i+1)+":"+menu.data.get(10+i)),sx+6,sy,0xff353535,false);}}
 }
 protected void renderLabels(GuiGraphics g,int mx,int my){
  g.drawString(font,title,8,10,0xff353535,false);g.drawString(font,Component.translatable("gui.archessential.materials"),8,25,0xff404040,false);g.drawString(font,Component.translatable("gui.archessential.output"),132,25,0xff404040,false);
  if(menu.kind!=MachineKind.DISTILLER){g.drawString(font,"M "+menu.data.get(3),133,78,0xff57506f,false);if(menu.kind==MachineKind.FURNACE)g.drawString(font,Component.translatable("gui.archessential.catalyst"),86,94,0xff404040,false);}
  g.drawString(font,Component.translatable("gui.archessential.status."+menu.data.get(7)),8,135,0xff4b4941,false);
 }
 public void render(GuiGraphics g,int x,int y,float partial){
  if(drain!=null)drain.setMessage(Component.translatable("gui.archessential."+(menu.data.get(18)==0?"drain":"draining")));toggle.setMessage(Component.translatable("gui.archessential."+(menu.data.get(8)==1?"pause":"resume")));
  for(int i=0;i<8;i++)if(selectors[i]!=null)selectors[i].active=menu.data.get(6)!=i-1;
  renderBackground(g);super.render(g,x,y,partial);renderTooltip(g,x,y);
 }
}
