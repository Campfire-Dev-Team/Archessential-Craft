package io.github.SanWhite0.archessential;

import io.github.SanWhite0.archessential.alchemy.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.gametest.*;

import java.util.*;

@GameTestHolder(ArchessentialCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PreReleaseAuditGameTests {
    @GameTest(template = "alchemy_test")
    public static void creativeTabContainsEveryItemAndUsableVariants(GameTestHelper helper) {
        CreativeModeTab tab = ModCreativeTabs.ARCHESSENTIAL.get();
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(FeatureFlags.DEFAULT_FLAGS, true,
                helper.getLevel().registryAccess()));
        Collection<ItemStack> display = tab.getDisplayItems();
        Set<Item> items = new HashSet<>();
        for (ItemStack stack : display) {
            helper.assertTrue(!stack.isEmpty() && stack.getCount() == 1, "Creative entries must be single nonempty items");
            items.add(stack.getItem());
        }
        for (var item : ArchessentialCraft.ITEMS.getEntries())
            helper.assertTrue(items.contains(item.get()), "Missing creative entry: " + item.getId());
        helper.assertTrue(display.stream().anyMatch(stack -> stack.hasTag()
                        && stack.getTag().getString("patchouli:book").equals("archessential:magic_study")),
                "The actual mod guidebook is available");
        for (int i = 0; i < 7; i++) {
            int type = i;
            helper.assertTrue(display.stream().anyMatch(stack -> stack.is(AlchemyContent.ESSENCE_BOTTLE.get())
                            && Essences.type(stack) == type && Essences.amount(stack) == 16),
                    "Every essence bottle has valid content");
            helper.assertTrue(display.stream().anyMatch(stack -> stack.is(AlchemyContent.ESSENCE_RESIDUE.get())
                            && Essences.type(stack) == type && Essences.amount(stack) == 16),
                    "Every condensed essence has valid content");
        }
        for (var elixir : AlchemyContent.ELIXIRS.values())
            helper.assertTrue(display.stream().filter(stack -> stack.is(elixir.get()))
                    .allMatch(stack -> !PotionUtils.getMobEffects(stack).isEmpty()), "Elixirs must retain their effects");
        helper.assertTrue(display.stream().filter(stack -> stack.is(AlchemyContent.COCKTAIL.get()))
                .allMatch(stack -> !PotionUtils.getMobEffects(stack).isEmpty()), "Cocktail example must contain effects");
        helper.assertTrue(tab.getSearchTabDisplayItems().containsAll(display), "All entries are searchable");
        helper.succeed();
    }

    @GameTest(template = "alchemy_test")
    public static void nativeMagicAlreadyRespectsProtection(GameTestHelper helper) {
        var unarmored = helper.spawn(EntityType.ZOMBIE, new net.minecraft.core.BlockPos(1, 2, 1));
        var protectedMob = helper.spawn(EntityType.ZOMBIE, new net.minecraft.core.BlockPos(3, 2, 3));
        unarmored.setNoAi(true); protectedMob.setNoAi(true);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            unarmored.setItemSlot(slot, ItemStack.EMPTY);
            protectedMob.setItemSlot(slot, ItemStack.EMPTY);
        }
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        chest.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        protectedMob.setItemSlot(EquipmentSlot.CHEST, chest);
        float first = unarmored.getHealth(), second = protectedMob.getHealth();
        var source = helper.getLevel().damageSources().magic();
        helper.assertTrue(source.is(AlchemyEvents.SPELL), "Audit covers a currently tagged spell damage type");
        unarmored.hurt(source, 8);
        protectedMob.hurt(source, 8);
        helper.assertTrue(second - protectedMob.getHealth() < first - unarmored.getHealth(),
                "Vanilla magic damage receives Protection reduction");
        helper.succeed();
    }

    @GameTest(template = "alchemy_test")
    public static void mithrilFeatureIsRegisteredAndInjected(GameTestHelper helper) {
        var id = ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "ore_mithril");
        var access = helper.getLevel().registryAccess();
        helper.assertTrue(access.registryOrThrow(Registries.CONFIGURED_FEATURE).containsKey(id),
                "Mithril configured feature is registered");
        var feature = access.registryOrThrow(Registries.PLACED_FEATURE).get(id);
        helper.assertTrue(feature != null, "Mithril placed feature is registered");
        var biome = helper.getLevel().getBiome(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2))).value();
        helper.assertTrue(biome.getGenerationSettings().hasFeature(feature),
                "The Forge biome modifier injects mithril into the test's Overworld biome");
        helper.succeed();
    }
}
