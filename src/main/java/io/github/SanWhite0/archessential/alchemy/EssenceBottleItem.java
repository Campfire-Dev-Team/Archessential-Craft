package io.github.SanWhite0.archessential.alchemy;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import java.util.List;

public final class EssenceBottleItem extends Item {
    public EssenceBottleItem() { super(new Properties().stacksTo(16)); }
    @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level,net.minecraft.world.entity.player.Player player,net.minecraft.world.InteractionHand hand) {
        ItemStack held=player.getItemInHand(hand);
        if(!held.is(AlchemyContent.ESSENCE_RESIDUE.get())||Essences.type(held)<0)return net.minecraft.world.InteractionResultHolder.pass(held);
        var other=hand==net.minecraft.world.InteractionHand.MAIN_HAND?net.minecraft.world.InteractionHand.OFF_HAND:net.minecraft.world.InteractionHand.MAIN_HAND;
        ItemStack empty=player.getItemInHand(other);
        if(!empty.is(Items.GLASS_BOTTLE))return net.minecraft.world.InteractionResultHolder.pass(held);
        if(!level.isClientSide){
            ItemStack filled=Essences.bottle(Essences.type(held),Essences.amount(held));
            if(!player.getAbilities().instabuild){held.shrink(1);empty.shrink(1);}
            if(empty.isEmpty())player.setItemInHand(other,filled);else if(!player.getInventory().add(filled))player.drop(filled,false);
        }
        return net.minecraft.world.InteractionResultHolder.sidedSuccess(held,level.isClientSide);
    }
    @Override public Component getName(ItemStack stack) {
        int type = Essences.type(stack);
        return type < 0 ? super.getName(stack) : Component.translatable(stack.is(AlchemyContent.ESSENCE_RESIDUE.get()) ? "item.archessential.residue_contents" : "item.archessential.essence_contents",
                Essences.name(type));
    }
    @Override public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        if (Essences.type(stack) >= 0)
            lines.add(Component.translatable("tooltip.archessential.essence_amount", Essences.amount(stack)));
        lines.add(Component.translatable(stack.is(AlchemyContent.ESSENCE_RESIDUE.get()) ? "tooltip.archessential.residue" : "tooltip.archessential.essence"));
    }
}
