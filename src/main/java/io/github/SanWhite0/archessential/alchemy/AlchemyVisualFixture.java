package io.github.SanWhite0.archessential.alchemy;

import com.mojang.brigadier.Command;
import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Development-only local preview fixture, never registered in production. */
@Mod.EventBusSubscriber(modid=ArchessentialCraft.MOD_ID)
public final class AlchemyVisualFixture {
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        if(FMLEnvironment.production)return;
        event.getDispatcher().register(Commands.literal("aec_preview").requires(s->s.hasPermission(2)).executes(ctx->{
            ServerPlayer p=ctx.getSource().getPlayerOrException();
            var world=p.serverLevel(); BlockPos origin=new BlockPos(0,100,0);
            for(int x=-3;x<13;x++)for(int z=-4;z<5;z++)world.setBlockAndUpdate(origin.offset(x,-1,z),Blocks.SMOOTH_STONE.defaultBlockState());
            for(MachineKind kind:MachineKind.values()){
                BlockPos at=origin.offset(kind.ordinal()*3,0,0);
                world.setBlockAndUpdate(at,AlchemyContent.MACHINES.get(kind).get().defaultBlockState());
                var m=(AlchemyMachineEntity)world.getBlockEntity(at);m.licensed=true;m.mana=1000;
                if(kind==MachineKind.CRUCIBLE){m.aspects[0]=16;m.aspects[4]=8;world.setBlockAndUpdate(at.below(),Blocks.CAMPFIRE.defaultBlockState());}
                if(kind==MachineKind.DISTILLER){m.inventory.setStackInSlot(0,new ItemStack(Items.APPLE,64));m.inventory.setStackInSlot(6,new ItemStack(Items.COAL,4));m.inventory.setStackInSlot(7,new ItemStack(Items.GLASS_BOTTLE,32));}
                if(kind==MachineKind.FURNACE){m.enabled=false;m.inventory.setStackInSlot(0,new ItemStack(ArchessentialCraft.MITHRIL_INGOT.get()));m.inventory.setStackInSlot(1,new ItemStack(Items.COPPER_INGOT));m.inventory.setStackInSlot(2,Essences.bottle(3,16));m.inventory.setStackInSlot(3,Essences.bottle(5,16));m.inventory.setStackInSlot(4,Essences.bottle(6,16));}
            }
            p.setGameMode(GameType.CREATIVE);
            p.teleportTo(world,0.5,100,-2.5,0,22);
            p.getInventory().setItem(0,new ItemStack(Items.GLASS_BOTTLE,16));
            p.getInventory().setItem(1,new ItemStack(Items.APPLE,16));
            p.getInventory().setItem(2,ArchessentialCraft.MAGIC_LENS.get().getDefaultInstance());
            p.getInventory().setItem(3,AlchemyContent.ELIXIRS.get("salamander").get().getDefaultInstance());
            p.getInventory().setItem(4,AlchemyContent.MATERIALS.get("conductive_mithril_ingot").get().getDefaultInstance());
            for(String id:new String[]{"observation","crucible","distillation","transmutation","mixing"})AlchemyResearch.award(p,id);
            return Command.SINGLE_SUCCESS;
        }));
    }
    private AlchemyVisualFixture(){}
}
