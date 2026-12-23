package io.github.SanWhite0.archessential.alchemy;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.advancements.Advancement;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID)
public final class VirulentWasteEvents {
    private static final String UNTIL = "archessential_virulent_waste_until";
    private static final String HAD_PROTECTION = "archessential_virulent_waste_protection";
    private static final String LAST_DAMAGE = "archessential_virulent_waste_last_damage";
    private static final String EXECUTE = "archessential_virulent_waste_execute";
    private static final ResourceLocation BEING_FOOLED =
            ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "alchemy/being_fooled");

    static void begin(LivingEntity entity, boolean execute) {
        var data = entity.getPersistentData();
        data.putLong(UNTIL, entity.level().getGameTime()
                + Math.max(VirulentWasteItem.POISON_TICKS,
                execute ? VirulentWasteItem.WITHER_TICKS : VirulentWasteItem.SUPPRESS_WITHER_TICKS) + 5);
        data.putBoolean(EXECUTE, execute);
        data.putBoolean(HAD_PROTECTION, hasTotem(entity));
        data.remove(LAST_DAMAGE);
    }

    private static boolean isActive(LivingEntity entity) {
        return entity.level().getGameTime() <= entity.getPersistentData().getLong(UNTIL);
    }

    /** True only for the poison/wither ticks produced while the slag's own effects are active. */
    public static boolean isVirulentDamage(LivingEntity entity, DamageSource source) {
        if (entity.level().isClientSide || !isActive(entity)) return false;
        if (source.getEntity() != null || source.getDirectEntity() != null) return false;
        if (source.is(DamageTypes.MAGIC)) {
            MobEffectInstance poison = entity.getEffect(MobEffects.POISON);
            return poison != null && poison.getAmplifier() == VirulentWasteItem.POISON_AMPLIFIER;
        }
        if (source.is(DamageTypes.WITHER)) {
            MobEffectInstance wither = entity.getEffect(MobEffects.WITHER);
            int expected = entity.getPersistentData().getBoolean(EXECUTE)
                    ? VirulentWasteItem.WITHER_AMPLIFIER : VirulentWasteItem.SUPPRESS_WITHER_AMPLIFIER;
            return wither != null && wither.getAmplifier() == expected;
        }
        return false;
    }

    private static boolean hasDamageReduction(LivingEntity entity, DamageSource source) {
        if (entity.getArmorValue() > 0 || entity.getAbsorptionAmount() > 0) return true;
        if (entity.hasEffect(MobEffects.DAMAGE_RESISTANCE) || entity.hasEffect(AlchemyEffects.WARD.get())) return true;
        return EnchantmentHelper.getDamageProtection(entity.getArmorSlots(), source) > 0;
    }

    private static boolean hasTotem(LivingEntity entity) {
        if (entity.getMainHandItem().is(Items.TOTEM_OF_UNDYING)
                || entity.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return true;
        if (entity instanceof Player player) {
            for (ItemStack stack : player.getInventory().items)
                if (stack.is(Items.TOTEM_OF_UNDYING)) return true;
            for (ItemStack stack : player.getInventory().offhand)
                if (stack.is(Items.TOTEM_OF_UNDYING)) return true;
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (!isVirulentDamage(entity, event.getSource())) return;
        if (event.getAmount() < 1.0F || hasDamageReduction(entity, event.getSource()) || hasTotem(entity))
            entity.getPersistentData().putBoolean(HAD_PROTECTION, true);
        entity.getPersistentData().putLong(LAST_DAMAGE, entity.level().getGameTime());
        boolean execute = entity.getPersistentData().getBoolean(EXECUTE);
        float damage = execute ? 1.0F
                : Math.max(0.0F, Math.min(1.0F, entity.getHealth() - VirulentWasteItem.SUPPRESS_HEALTH_FLOOR));
        event.setAmount(damage);
        // Wither VI ticks every tick; clear hurt cooldown so the short burst is delivered instead of throttled.
        if (event.getSource().is(DamageTypes.WITHER)) entity.invulnerableTime = 0;
        if (execute && entity instanceof ServerPlayer player && entity.getHealth() <= damage
                && entity.getPersistentData().getBoolean(HAD_PROTECTION)) {
            awardBeingFooled(player);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!qualifiesForBeingFooled(player, event.getSource())) return;
        awardBeingFooled(player);
    }

    private static void awardBeingFooled(ServerPlayer player) {
        Advancement advancement = player.getServer().getAdvancements().getAdvancement(BEING_FOOLED);
        if (advancement != null) player.getAdvancements().award(advancement, "fooled");
    }

    static boolean qualifiesForBeingFooled(ServerPlayer player, DamageSource source) {
        if (!source.is(DamageTypes.MAGIC) && !source.is(DamageTypes.WITHER)) return false;
        var data = player.getPersistentData();
        long lastDamage = data.getLong(LAST_DAMAGE);
        long now = player.level().getGameTime();
        return isActive(player) && lastDamage != 0 && now - lastDamage <= 2 && data.getBoolean(HAD_PROTECTION);
    }

    private VirulentWasteEvents() {}
}
