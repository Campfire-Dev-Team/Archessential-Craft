package io.github.SanWhite0.archessential.alchemy;

import net.minecraft.world.item.*;
import java.util.*;

/** Pure planning: bottled ingredients stay in slots until the whole recipe commits. */
public final class BottledIngredients {
    public record Payment(int[] use, List<ItemStack> returns) {}
    public static Payment plan(List<ItemStack> slots, int[] itemUse, int[] cost) {
        int[] use = itemUse.clone();
        List<ItemStack> returns = new ArrayList<>();
        for (int type=0;type<7;type++) {
            int needed=cost[type];
            for (int slot=0;slot<slots.size() && needed>0;slot++) {
                ItemStack stack=slots.get(slot);
                if (!stack.is(AlchemyContent.ESSENCE_BOTTLE.get()) || Essences.type(stack)!=type) continue;
                int units=Essences.amount(stack), available=stack.getCount()-use[slot];
                if(units<=0 || available<=0) continue;
                int consumed=Math.min(available,(needed+units-1)/units);
                int spent=Math.min(needed,consumed*units);
                int remainder=consumed*units-spent;
                use[slot]+=consumed; needed-=spent;
                int empty=consumed;
                if(remainder>0) { returns.add(Essences.bottle(type,remainder)); empty--; }
                if(empty>0) returns.add(new ItemStack(Items.GLASS_BOTTLE,empty));
            }
            if(needed>0) return null;
        }
        return new Payment(use,returns);
    }
    private BottledIngredients() {}
}
