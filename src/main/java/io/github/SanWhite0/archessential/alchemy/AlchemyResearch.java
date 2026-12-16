package io.github.SanWhite0.archessential.alchemy;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

public final class AlchemyResearch {
    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "alchemy/" + name); }
    public static boolean known(ServerPlayer player, String name) {
        var advancement = player.server.getAdvancements().getAdvancement(id(name));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }
    public static void award(ServerPlayer player, String name) {
        var advancement = player.server.getAdvancements().getAdvancement(id(name));
        if (advancement != null) player.getAdvancements().award(advancement, "learn");
    }
    public static boolean open(ServerPlayer player, MachineKind kind) {
        String name = switch (kind) {
            case CRUCIBLE -> "crucible"; case DISTILLER -> "distillation";
            case FURNACE -> "transmutation"; case MIXER -> "mixing";
        };
        String prerequisite = switch (kind) {
            case CRUCIBLE -> "observation"; case DISTILLER -> "crucible";
            case FURNACE, MIXER -> "distillation";
        };
        if (AlchemyConfig.REQUIRE_RESEARCH.get() && !known(player, prerequisite)) {
            player.displayClientMessage(Component.translatable("message.archessential.research_required",
                    Component.translatable("research.archessential." + prerequisite)), true);
            return false;
        }
        award(player, name);
        return true;
    }
    private AlchemyResearch() {}
}
