package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Server-thread-only index of live controllers; never owns controllers after removal/unload. */
final class MultiblockControllerTracker {
    private static final Map<ServerLevel, Set<MultiblockControllerBlockEntity>> CONTROLLERS = new IdentityHashMap<>();

    private MultiblockControllerTracker() {}

    static void add(ServerLevel level, MultiblockControllerBlockEntity controller) {
        if (level == null || controller == null) return;
        CONTROLLERS.computeIfAbsent(level,
                ignored -> Collections.newSetFromMap(new IdentityHashMap<>())).add(controller);
    }

    static void remove(ServerLevel level, MultiblockControllerBlockEntity controller) {
        if (level == null || controller == null) return;
        Set<MultiblockControllerBlockEntity> controllers = CONTROLLERS.get(level);
        if (controllers == null) return;
        controllers.remove(controller);
        if (controllers.isEmpty()) CONTROLLERS.remove(level);
    }

    static void markAround(LevelAccessor level, BlockPos changedPos) {
        if (!(level instanceof ServerLevel server) || changedPos == null) return;
        Set<MultiblockControllerBlockEntity> controllers = CONTROLLERS.get(server);
        if (controllers == null) return;
        // Collections are only mutated on the server thread; markStructureDirty does not mutate this set.
        for (MultiblockControllerBlockEntity controller : controllers) {
            if (controller.isBlockPotentiallyRelevant(changedPos)) controller.markStructureDirty();
        }
    }

    static void clear(ServerLevel level) {
        if (level != null) CONTROLLERS.remove(level);
    }
}
