package io.github.SanWhite0.archessential;

import io.github.SanWhite0.archessential.client.ClientManaState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "main"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    private ModNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(ManaSync.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ManaSync::encode)
                .decoder(ManaSync::decode)
                .consumerMainThread((message, context) -> {
                    ClientManaState.set(message.current, message.maximum);
                    context.get().setPacketHandled(true);
                }).add();
    }

    public static void sync(ServerPlayer player, int current, int maximum) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new ManaSync(current, maximum));
    }

    public record ManaSync(int current, int maximum) {
        private void encode(FriendlyByteBuf buffer) {
            buffer.writeVarInt(current);
            buffer.writeVarInt(maximum);
        }

        private static ManaSync decode(FriendlyByteBuf buffer) {
            return new ManaSync(buffer.readVarInt(), buffer.readVarInt());
        }
    }
}
