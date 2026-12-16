package io.github.SanWhite0.archessential.alchemy;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.magic.ManaSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraftforge.registries.*;
import java.util.*;

public final class AlchemyEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ArchessentialCraft.MOD_ID);
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(ForgeRegistries.POTIONS, ArchessentialCraft.MOD_ID);
    public static final RegistryObject<MobEffect> RESTORE = EFFECTS.register("mana_restoration", () -> new Instant(0x9B6AE0, true));
    public static final RegistryObject<MobEffect> CLEANSE = EFFECTS.register("cleansing", () -> new Instant(0xCCECCD, false));
    public static final RegistryObject<MobEffect> WARD = EFFECTS.register("spell_ward", () -> new Benefit(0x668CE5));
    public static final RegistryObject<MobEffect> SALAMANDER = EFFECTS.register("salamander", () -> new Benefit(0xFA943F));
    public static final RegistryObject<MobEffect> WIND = EFFECTS.register("windwalking", () ->
            new Benefit(0xA9E6B8).addAttributeModifier(Attributes.MOVEMENT_SPEED,
                    "5a03520d-c2be-4a33-ad7c-a8c62a9f4621", .30, AttributeModifier.Operation.MULTIPLY_TOTAL));
    public static final RegistryObject<MobEffect> EMPOWER = EFFECTS.register("empowerment", () -> new Benefit(0xE84B9C)
            .addAttributeModifier(SpellAttributes.POWER.get(), "93107d2d-85fa-4fc9-8f28-af2e906a514c", .25, AttributeModifier.Operation.MULTIPLY_TOTAL)
            .addAttributeModifier(SpellAttributes.COOLDOWN.get(), "f2167ef2-57c6-49d4-965b-af041eb75b07", -.25, AttributeModifier.Operation.MULTIPLY_TOTAL));
    public static final RegistryObject<MobEffect> SIGHT = EFFECTS.register("spirit_sight", () -> new Benefit(0xC5ACFF));
    public static final Map<String, RegistryObject<Potion>> TYPES = new LinkedHashMap<>();
    static {
        TYPES.put("restoration", POTIONS.register("restoration", () -> new Potion(new MobEffectInstance(RESTORE.get(), 1))));
        TYPES.put("spellward", POTIONS.register("spellward", () -> new Potion(new MobEffectInstance(WARD.get(), 160))));
        TYPES.put("cleansing", POTIONS.register("cleansing", () -> new Potion(new MobEffectInstance(CLEANSE.get(), 1))));
        TYPES.put("salamander", POTIONS.register("salamander", () -> new Potion(
                new MobEffectInstance(SALAMANDER.get(), 1200), new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200))));
        TYPES.put("windwalking", POTIONS.register("windwalking", () -> new Potion(
                new MobEffectInstance(WIND.get(), 600), new MobEffectInstance(MobEffects.JUMP, 600))));
        TYPES.put("empowerment", POTIONS.register("empowerment", () -> new Potion(new MobEffectInstance(EMPOWER.get(), 240))));
        TYPES.put("spirit_sight", POTIONS.register("spirit_sight", () -> new Potion(new MobEffectInstance(SIGHT.get(), 3600),
                new MobEffectInstance(MobEffects.NIGHT_VISION, 3600))));
    }
    private static class Benefit extends MobEffect {
        Benefit(int color) { super(MobEffectCategory.BENEFICIAL, color); }
    }
    private static final class Instant extends InstantenousMobEffect {
        final boolean restore;
        Instant(int color, boolean restore) { super(MobEffectCategory.BENEFICIAL, color); this.restore = restore; }
        @Override public void applyEffectTick(LivingEntity entity, int amplifier) { apply(entity, 1); }
        @Override public void applyInstantenousEffect(Entity source, Entity indirect, LivingEntity target, int amplifier, double scale) {
            apply(target, scale);
        }
        private void apply(LivingEntity entity, double scale) {
            if (entity.level().isClientSide) return;
            if (restore && entity instanceof ServerPlayer player) {
                long ready = player.getPersistentData().getLong("archessential_restore_ready");
                long now = player.serverLevel().getGameTime();
                if (ready > now) return;
                ManaSystem.restore(player, (int)Math.ceil(ManaSystem.maximum(player) * AlchemyConfig.MANA_RESTORE.get() * scale));
                player.getPersistentData().putLong("archessential_restore_ready", now + AlchemyConfig.REMEDY_COOLDOWN.get());
            } else if (!restore) {
                // Never let a harmful effect be selected nondeterministically from a hash map.
                entity.getActiveEffects().stream().filter(e -> e.getEffect().getCategory() == MobEffectCategory.HARMFUL)
                        .sorted(Comparator.comparing(e -> ForgeRegistries.MOB_EFFECTS.getKey(e.getEffect()).toString()))
                        .map(MobEffectInstance::getEffect).findFirst().ifPresent(entity::removeEffect);
                if (entity instanceof ServerPlayer player) player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - 3));
            }
        }
    }
    public static ItemStack normalized(ItemStack stack) {
        ItemStack result = stack.copy();
        if (stack.getItem() instanceof ElixirItem elixir && (!stack.hasTag() || !stack.getTag().contains("Potion")))
            PotionUtils.setPotion(result, TYPES.get(elixir.kind).get());
        return result;
    }
    public static double power(LivingEntity entity) { return entity.getAttribute(SpellAttributes.POWER.get()) == null ? 1 : entity.getAttributeValue(SpellAttributes.POWER.get()); }
    public static int cooldown(LivingEntity entity, int ticks) {
        double multiplier = entity.getAttribute(SpellAttributes.COOLDOWN.get()) == null ? 1 : entity.getAttributeValue(SpellAttributes.COOLDOWN.get());
        return Math.max(1, (int)Math.ceil(ticks * multiplier));
    }
    private AlchemyEffects() {}
}
