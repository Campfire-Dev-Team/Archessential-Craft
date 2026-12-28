package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Server-thread-only index of live controllers; never owns controllers after removal/unload. */
final class MultiblockControllerTracker {
    private static final Map<ServerLevel, Set<MultiblockControllerBlockEntity>> CONTROLLERS = new IdentityHashMap<>();
    private static final Map<ServerLevel, ValidationBudget> BUDGETS = new IdentityHashMap<>();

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
        // Collections are only mutated on the server thread; noteBlockChanged does not mutate this set.
        for (MultiblockControllerBlockEntity controller : controllers) {
            if (controller.isBlockPotentiallyRelevant(changedPos)) controller.noteBlockChanged(changedPos);
        }
    }

    /**
     * Per-level fairness cap: at most {@link MultiblockControllerBlockEntity#MAX_VALIDATIONS_PER_TICK}
     * full validations may start in one server tick. Controllers that lose the race keep their dirty
     * state and retry next tick instead of blocking the event or explosion.
     */
    static boolean tryAcquireValidation(ServerLevel level, long gameTime) {
        ValidationBudget budget = BUDGETS.get(level);
        if (budget == null) {
            budget = new ValidationBudget();
            BUDGETS.put(level, budget);
        }
        if (budget.gameTime != gameTime) {
            budget.gameTime = gameTime;
            budget.count = 0;
        }
        if (budget.count >= MultiblockControllerBlockEntity.MAX_VALIDATIONS_PER_TICK) return false;
        budget.count++;
        return true;
    }

    static void clear(ServerLevel level) {
        if (level != null) {
            CONTROLLERS.remove(level);
            BUDGETS.remove(level);
        }
    }

    static List<MultiblockControllerBlockEntity> all(ServerLevel level) {
        Set<MultiblockControllerBlockEntity> controllers = CONTROLLERS.get(level);
        return controllers == null ? List.of() : List.copyOf(controllers);
    }

    private static final class ValidationBudget {
        long gameTime = Long.MIN_VALUE;
        int count;
    }
}
