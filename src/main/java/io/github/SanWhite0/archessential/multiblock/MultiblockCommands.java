package io.github.SanWhite0.archessential.multiblock;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.List;

/**
 * Operator diagnostics: {@code /multiblock status [radius]} lists loaded controllers near the caller
 * with state, tier, modules, claim conflicts and the first few classified mismatches.
 */
@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID)
public final class MultiblockCommands {
    private static final int DEFAULT_RADIUS = 16;
    private static final int MAX_LISTED = 16;

    private MultiblockCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("multiblock")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("status")
                        .executes(context -> status(context.getSource(), DEFAULT_RADIUS))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 64))
                                .executes(context -> status(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "radius"))))));
    }

    private static int status(CommandSourceStack source, int radius) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BlockPos origin = player.blockPosition();
        double limit = (double) radius * radius;
        List<MultiblockControllerBlockEntity> nearby = MultiblockControllerTracker.all(player.serverLevel()).stream()
                .filter(controller -> distanceSq(controller.getBlockPos(), origin) <= limit)
                .sorted(Comparator.comparingDouble(controller -> distanceSq(controller.getBlockPos(), origin)))
                .limit(MAX_LISTED)
                .toList();
        if (nearby.isEmpty()) {
            source.sendSuccess(() -> Component.literal("No multiblock controllers within " + radius + " blocks."), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Multiblock controllers (nearest first):"), false);
        for (MultiblockControllerBlockEntity controller : nearby) {
            source.sendSuccess(() -> Component.literal(describe(controller)), false);
        }
        return nearby.size();
    }

    static String describe(MultiblockControllerBlockEntity controller) {
        MultiblockMatch match = controller.lastMatch();
        StringBuilder line = new StringBuilder();
        line.append(controller.getBlockPos().toShortString())
                .append(" state=").append(controller.structureState())
                .append(" tier=").append(controller.currentTier())
                .append(" source=").append(controller.structureFamilyId() != null ? "family" : "definition");
        if (match != null) {
            if (!match.matchedModules().isEmpty()) {
                line.append(" modules=").append(match.matchedModules().stream()
                        .map(MultiblockMatch.MatchedModule::id).toList());
            }
            if (!match.claimConflicts().isEmpty()) {
                line.append(" claimConflicts=").append(match.claimConflicts().size());
            }
            if (match.allTiersFailed()) line.append(" allTiersFailed");
            List<MultiblockValidation.Mismatch> mismatches = controller.structureMismatches();
            for (MultiblockValidation.Mismatch mismatch : mismatches.subList(0, Math.min(3, mismatches.size()))) {
                line.append(" | ").append(MultiblockValidation.describeMismatch(mismatch));
            }
            if (mismatches.size() > 3) line.append(" | ...");
        }
        return line.toString();
    }

    private static double distanceSq(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dy * dy + dz * dz;
    }
}
