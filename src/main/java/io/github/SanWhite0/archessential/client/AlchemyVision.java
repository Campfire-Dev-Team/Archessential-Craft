package io.github.SanWhite0.archessential.client;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.alchemy.AlchemyEffects;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

@Mod.EventBusSubscriber(modid=ArchessentialCraft.MOD_ID, value=Dist.CLIENT)
public final class AlchemyVision {
    private static final List<BlockPos> MARKERS = new ArrayList<>();
    private static int lastScanTick = -1;
    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.hasEffect(AlchemyEffects.SALAMANDER.get()) && event.getCamera().getFluidInCamera() == FogType.LAVA) {
            event.setNearPlaneDistance(.1F); event.setFarPlaneDistance(24F); event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.player.hasEffect(AlchemyEffects.SIGHT.get())) { MARKERS.clear(); lastScanTick=-1; return; }
        if (lastScanTick < 0 || mc.player.tickCount - lastScanTick >= 20) {
            lastScanTick = mc.player.tickCount;
            MARKERS.clear();
            BlockPos center = mc.player.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-24,-24,-24), center.offset(24,24,24))) {
                if (pos.distSqr(center) > 576 || !mc.level.hasChunkAt(pos)) continue;
                var state = mc.level.getBlockState(pos);
                if (state.is(net.minecraftforge.common.Tags.Blocks.ORES) || state.getBlock() instanceof AbstractChestBlock<?>
                        || state.getBlock() instanceof BarrelBlock || state.getBlock() instanceof ShulkerBoxBlock) MARKERS.add(pos.immutable());
            }
            MARKERS.sort(Comparator.comparingDouble(p -> p.distSqr(center)));
            if (MARKERS.size() > 256) MARKERS.subList(256,MARKERS.size()).clear();
        }
        var pose = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        var buffer = mc.renderBuffers().bufferSource();
        pose.pushPose(); pose.translate(-camera.x,-camera.y,-camera.z);
        // Debug line render type does not depth-test, allowing temporary potion sight through blocks.
        var lines = buffer.getBuffer(AlchemyRenderType.SIGHT);
        for (BlockPos pos : MARKERS) LevelRenderer.renderLineBox(pose, lines, new AABB(pos).inflate(.003), .75F,.55F,1F,.7F);
        buffer.endBatch(AlchemyRenderType.SIGHT);
        pose.popPose();
    }
}
