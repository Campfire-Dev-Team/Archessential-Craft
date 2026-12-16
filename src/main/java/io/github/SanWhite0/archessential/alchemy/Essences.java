package io.github.SanWhite0.archessential.alchemy;

import com.google.gson.JsonObject;
import io.github.SanWhite0.archessential.magic.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class Essences {
    public static final String[] NAMES = {"water", "fire", "earth", "air", "vital", "flowing", "stable"};
    public static final int[] COLORS = {0x549FE3, 0xEC703B, 0xA38B55, 0xD5EBBA, 0xCE5B88, 0xBDA5EB, 0xD5D9E5};
    public static int[] values(AspectVector v) {
        return new int[]{v.element(Element.WATER), v.element(Element.FIRE), v.element(Element.EARTH),
                v.element(Element.AIR), v.quality(Quality.VITAL), v.quality(Quality.FLOWING), v.quality(Quality.STABLE)};
    }
    public static int[] read(JsonObject root) {
        int[] values = new int[7];
        for (int i = 0; i < 7; i++) {
            if (root.has(NAMES[i])) {
                double n = root.get(NAMES[i]).getAsDouble();
                if (!Double.isFinite(n) || n != Math.floor(n) || n < 0 || n > 16000)
                    throw new IllegalArgumentException("Invalid aspect amount: " + NAMES[i]);
                values[i] = (int)n;
            }
        }
        return values;
    }
    public static ItemStack bottle(int type, int amount) {
        ItemStack stack = new ItemStack(AlchemyContent.ESSENCE_BOTTLE.get());
        stack.getOrCreateTag().putInt("Aspect", type);
        stack.getOrCreateTag().putInt("Amount", amount);
        return stack;
    }
    public static int type(ItemStack stack) {
        if ((!stack.is(AlchemyContent.ESSENCE_BOTTLE.get()) && !stack.is(AlchemyContent.ESSENCE_RESIDUE.get())) || !stack.hasTag()) return -1;
        int i = stack.getTag().getInt("Aspect");
        return i >= 0 && i < 7 ? i : -1;
    }
    public static int amount(ItemStack stack) {
        return Math.max(0, Math.min(16000, stack.getOrCreateTag().getInt("Amount")));
    }
    public static ItemStack residue(int type, int amount) {
        ItemStack stack = new ItemStack(AlchemyContent.ESSENCE_RESIDUE.get());
        stack.getOrCreateTag().putInt("Aspect", type); stack.getOrCreateTag().putInt("Amount", amount);
        return stack;
    }
    public static Component name(int type) { return Component.translatable("aspect.archessential." + NAMES[type]); }
    public static int[] load(CompoundTag tag, String key) {
        int[] saved = tag.getIntArray(key), result = new int[7];
        for (int i = 0; i < Math.min(7, saved.length); i++) result[i] = Math.max(0, Math.min(16000, saved[i]));
        return result;
    }
    private Essences() {}
}
