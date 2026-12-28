package io.github.SanWhite0.archessential.multiblock;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.server.level.ServerLevel;

/** Turns world mutations into cheap dirty flags; the controller tick does the actual scan. */
@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID)
public final class MultiblockEvents {
    private MultiblockEvents() {}

    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel().isClientSide()) return;
        MultiblockControllerTracker.markAround(event.getLevel(), event.getPos());
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide()) return;
        MultiblockControllerTracker.markAround(event.getLevel(), event.getPos());
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel().isClientSide()) return;
        MultiblockControllerTracker.markAround(event.getLevel(), event.getPos());
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel().isClientSide()) return;
        for (var pos : event.getAffectedBlocks()) MultiblockControllerTracker.markAround(event.getLevel(), pos);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel server) {
            MultiblockControllerTracker.clear(server);
            MultiblockClaims.clear(server);
        }
    }
}
