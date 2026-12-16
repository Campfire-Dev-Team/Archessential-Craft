package io.github.SanWhite0.archessential.magic;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.ModNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID)
public final class ManaSystem {
    private static final String DATA_KEY = "archessential_mana";
    private static final String CURRENT_KEY = "current";
    private static final String MAX_KEY = "max";

    private ManaSystem() {
    }

    public static int baseMana() {
        return ManaConfig.BASE_MANA.get();
    }

    public static int chunkBaseline() {
        return ManaConfig.CHUNK_BASELINE.get();
    }

    /** A stable 0..max value derived from world seed, dimension, and chunk coordinates. */
    public static int chunkMana(Level level, int chunkX, int chunkZ) {
        if (!(level instanceof ServerLevel serverLevel)) return ManaConfig.CHUNK_BASELINE.get();
        long value = serverLevel.getSeed() ^ ((long) chunkX * 341873128712L)
                ^ ((long) chunkZ * 132897987541L) ^ level.dimension().location().hashCode();
        value ^= value >>> 33;
        value *= 0xff51afd7ed558ccdL;
        value ^= value >>> 33;
        value *= 0xc4ceb9fe1a85ec53L;
        value ^= value >>> 33;
        int maximum = Math.max(0, ManaConfig.MAX_CHUNK_MANA.get());
        return maximum == 0 ? 0 : (int) Long.remainderUnsigned(value, (long) maximum + 1L);
    }

    /** Defaults yield 30 at chunk value 200, 15 at 125, 9 at 75, and 5 at 0. */
    public static int regenPerSecond(int chunkMana) {
        int delta = chunkMana - ManaConfig.CHUNK_BASELINE.get();
        int base = ManaConfig.BASE_REGEN.get();
        if (delta >= 0) {
            return base + delta * ManaConfig.RICH_REGEN_PER_100.get() / 100;
        }
        int reduced = (int) Math.ceil(base + delta * ManaConfig.POOR_REGEN_LOSS_PER_100.get() / 100.0);
        return Math.max(ManaConfig.POOR_MIN_REGEN.get(), reduced);
    }

    private static CompoundTag data(Player player) {
        CompoundTag root = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!root.contains(DATA_KEY, 10)) {
            CompoundTag initial = new CompoundTag();
            initial.putInt(MAX_KEY, baseMana());
            initial.putInt(CURRENT_KEY, baseMana());
            root.put(DATA_KEY, initial);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, root);
        }
        CompoundTag mana = root.getCompound(DATA_KEY);
        mana.putInt(MAX_KEY, Math.max(baseMana(), mana.getInt(MAX_KEY)));
        mana.putInt(CURRENT_KEY, Math.max(0, Math.min(mana.getInt(CURRENT_KEY), mana.getInt(MAX_KEY))));
        return mana;
    }

    public static int current(Player player) {
        return data(player).getInt(CURRENT_KEY);
    }

    public static int maximum(Player player) {
        return data(player).getInt(MAX_KEY);
    }

    /** Spend mana atomically on the logical server. */
    public static boolean tryConsume(ServerPlayer player, int amount) {
        if (amount < 0) throw new IllegalArgumentException("Mana cost cannot be negative");
        CompoundTag mana = data(player);
        int current = mana.getInt(CURRENT_KEY);
        if (current < amount) return false;
        int next = current - amount;
        mana.putInt(CURRENT_KEY, next);
        ModNetwork.sync(player, next, mana.getInt(MAX_KEY));
        return true;
    }

    public static void restore(ServerPlayer player, int amount) {
        if (amount < 0) throw new IllegalArgumentException("Mana restoration cannot be negative");
        CompoundTag mana = data(player);
        int next = (int) Math.min(mana.getInt(MAX_KEY), (long) mana.getInt(CURRENT_KEY) + amount);
        mana.putInt(CURRENT_KEY, next);
        ModNetwork.sync(player, next, mana.getInt(MAX_KEY));
    }

    public static void setMaximum(ServerPlayer player, int maximum) {
        CompoundTag mana = data(player);
        int adjustedMaximum = Math.max(baseMana(), maximum);
        mana.putInt(MAX_KEY, adjustedMaximum);
        mana.putInt(CURRENT_KEY, Math.min(mana.getInt(CURRENT_KEY), adjustedMaximum));
        ModNetwork.sync(player, mana.getInt(CURRENT_KEY), adjustedMaximum);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide
                || !(event.player instanceof ServerPlayer player)) return;
        CompoundTag mana = data(player);
        if (player.tickCount % 20 != 0) return;
        int max = mana.getInt(MAX_KEY);
        int next = Math.min(max, mana.getInt(CURRENT_KEY) + regenPerSecond(
                chunkMana(player.level(), player.chunkPosition().x, player.chunkPosition().z)));
        if (next != mana.getInt(CURRENT_KEY)) {
            mana.putInt(CURRENT_KEY, next);
            ModNetwork.sync(player, next, max);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModNetwork.sync(player, current(player), maximum(player));
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModNetwork.sync(player, current(player), maximum(player));
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        CompoundTag persisted = event.getOriginal().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.contains(DATA_KEY, 10)) {
            event.getEntity().getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted.copy());
        }
    }
}
