package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import io.github.SanWhite0.archessential.alchemy.MachineKind;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

/**
 * Machine-kind-specific logic. Implementations are stateless: all mutable state, inventories,
 * capabilities, job state and persistence stay on {@link AlchemyMachineEntity}.
 */
public interface MachineBehavior {
    /** Runs before the pause/research gates (the entity handles the shared fuel burn-down). */
    void preTick(AlchemyMachineEntity machine);

    /** Runs after the pause/research gates. */
    void process(AlchemyMachineEntity machine);

    /** Direct world interaction; only the crucible accepts it. */
    default InteractionResult use(AlchemyMachineEntity machine, ServerPlayer player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    /** The crucible ignores the enabled flag and redstone signal. */
    default boolean pausable() {
        return true;
    }

    static MachineBehavior of(MachineKind kind) {
        return switch (kind) {
            case CRUCIBLE -> new CrucibleBehavior();
            case DISTILLER -> new DistillerBehavior();
            case FURNACE -> new TransmutationBehavior();
            case MIXER -> new MixerBehavior();
        };
    }
}
