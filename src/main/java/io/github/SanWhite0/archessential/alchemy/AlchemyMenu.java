package io.github.SanWhite0.archessential.alchemy;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraftforge.items.*;
public final class AlchemyMenu extends AbstractContainerMenu {
 public final ContainerData data; public final MachineKind kind; public final int machineSlots;
 private final AlchemyMachineEntity machine; private final BlockPos position;
 public AlchemyMenu(int id,Inventory player,FriendlyByteBuf buf){this(id,player,buf.readBlockPos());}
 private AlchemyMenu(int id,Inventory p,BlockPos pos){this(id,p,null,pos,((AlchemyMachineBlock)p.player.level().getBlockState(pos).getBlock()).kind,new ItemStackHandler(AlchemyMachineEntity.SLOTS),new SimpleContainerData(19));}
 public AlchemyMenu(int id,Inventory p,AlchemyMachineEntity m){this(id,p,m,m.getBlockPos(),m.kind(),m.inventory,m.data);}
 private AlchemyMenu(int id,Inventory p,AlchemyMachineEntity m,BlockPos pos,MachineKind kind,IItemHandler items,ContainerData data){
  super(AlchemyContent.MENU.get(),id);this.machine=m;this.position=pos;this.kind=kind;this.data=data;
  if(kind==MachineKind.DISTILLER){addMachineSlot(items,0,26,35);addMachineSlot(items,6,26,75);addMachineSlot(items,7,98,35);}
  else {for(int i=0;i<AlchemyMachineEntity.INPUTS.length;i++)addMachineSlot(items,AlchemyMachineEntity.INPUTS[i],8+i%4*18,35+i/4*18);if(kind==MachineKind.FURNACE)addMachineSlot(items,13,98,75);}
  for(int i=0;i<AlchemyMachineEntity.OUTPUTS.length;i++)addMachineSlot(items,AlchemyMachineEntity.OUTPUTS[i],132+i%4*18,35+i/4*18);
  machineSlots=slots.size();
  for(int r=0;r<3;r++)for(int c=0;c<9;c++)addSlot(new Slot(p,c+r*9+9,30+c*18,150+r*18));
  for(int c=0;c<9;c++)addSlot(new Slot(p,c,30+c*18,208));addDataSlots(data);
 }
 private void addMachineSlot(IItemHandler items,int i,int x,int y){
  addSlot(new SlotItemHandler(items,i,x,y){
   public boolean mayPlace(ItemStack s){
    if(AlchemyMachineEntity.isOutput(i))return false;
    if(kind==MachineKind.DISTILLER&&i==6)return net.minecraftforge.common.ForgeHooks.getBurnTime(s,net.minecraft.world.item.crafting.RecipeType.SMELTING)>0;
    if(kind==MachineKind.DISTILLER&&i==7)return s.is(Items.GLASS_BOTTLE);
    return super.mayPlace(s);
   }
   public boolean mayPickup(Player p){return !items.extractItem(i,1,true).isEmpty();}
  });
 }
 public boolean clickMenuButton(Player p,int b){
  if(machine==null||!stillValid(p)||!(p instanceof ServerPlayer server))return false;
  if(b>=10&&b<=17&&kind==MachineKind.DISTILLER)machine.selected=b-11;
  else switch(b){case 0->{if(kind==MachineKind.DISTILLER)machine.exportBottle();}case 1->{if(kind==MachineKind.DISTILLER)machine.drainAll=!machine.drainAll;}case 2->machine.charge(server);case 3->machine.enabled=!machine.enabled;case 4->machine.cancel();default->{return false;}}
  machine.setChanged();broadcastChanges();return true;
 }
 public boolean stillValid(Player p){return p.distanceToSqr(position.getX()+.5,position.getY()+.5,position.getZ()+.5)<=64&&p.level().getBlockState(position).getBlock() instanceof AlchemyMachineBlock b&&b.kind==kind;}
 public ItemStack quickMoveStack(Player p,int i){
  if(i<0||i>=slots.size())return ItemStack.EMPTY;Slot slot=slots.get(i);if(!slot.hasItem()||!slot.mayPickup(p))return ItemStack.EMPTY;
  ItemStack s=slot.getItem(),copy=s.copy();
  if(i<machineSlots){if(!moveItemStackTo(s,machineSlots,slots.size(),true))return ItemStack.EMPTY;}
  else if(kind==MachineKind.DISTILLER){int t=s.is(Items.GLASS_BOTTLE)?2:net.minecraftforge.common.ForgeHooks.getBurnTime(s,net.minecraft.world.item.crafting.RecipeType.SMELTING)>0?1:0;if(!moveItemStackTo(s,t,t+1,false))return ItemStack.EMPTY;}
  else if(!moveItemStackTo(s,0,AlchemyMachineEntity.INPUTS.length,false))return ItemStack.EMPTY;
  if(s.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();slot.onTake(p,s);return copy;
 }
}
