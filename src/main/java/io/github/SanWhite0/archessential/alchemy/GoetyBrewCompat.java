package io.github.SanWhite0.archessential.alchemy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

/** Raw-NBT compatibility with Goety brews, without loading any Goety classes. */
public final class GoetyBrewCompat {
    private static final Set<ResourceLocation> BREW_ITEMS = Set.of(
            ResourceLocation.fromNamespaceAndPath("goety", "brew"),
            ResourceLocation.fromNamespaceAndPath("goety", "splash_brew"),
            ResourceLocation.fromNamespaceAndPath("goety", "lingering_brew"),
            ResourceLocation.fromNamespaceAndPath("goety", "gas_brew"));

    public static boolean isBrew(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return id != null && BREW_ITEMS.contains(id);
    }

    public static boolean hasCustomBrewEffects(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && !tag.getList("CustomBrewEffects", Tag.TAG_COMPOUND).isEmpty();
    }

    /**
     * Copies the bottle with only its Goety-native effect payload and modifiers left.
     * The standard effect layer must not remain on a residual brew: its Potion tag could
     * make Goety's thrown-brew logic treat it as a water potion.
     */
    public static ItemStack residualBrew(ItemStack stack) {
        ItemStack residual = stack.copyWithCount(1);
        CompoundTag tag = residual.getTag();
        if (tag != null) {
            tag.remove("Potion");
            tag.remove("CustomPotionEffects");
            tag.remove("CustomPotionColor");
        }
        return residual;
    }

    private GoetyBrewCompat() {}
}
