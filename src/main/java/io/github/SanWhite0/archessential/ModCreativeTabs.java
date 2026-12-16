package io.github.SanWhite0.archessential;

import io.github.SanWhite0.archessential.alchemy.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

import java.util.*;

/** One catalogue for the whole mod, including usable NBT-backed variants and the guidebook. */
public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ArchessentialCraft.MOD_ID);
    public static final RegistryObject<CreativeModeTab> ARCHESSENTIAL = TABS.register("archessential", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.archessential"))
                    .icon(() -> ArchessentialCraft.MAGIC_LENS.get().getDefaultInstance())
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .displayItems((parameters, output) -> contents().forEach(output::accept))
                    .build());

    public static void register(IEventBus bus) { TABS.register(bus); }

    public static List<ItemStack> contents() {
        List<ItemStack> stacks = new ArrayList<>();
        Set<Item> represented = new HashSet<>();
        Item guide = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book"));
        if (guide != null && guide != Items.AIR) {
            ItemStack book = guide.getDefaultInstance();
            book.getOrCreateTag().putString("patchouli:book", "archessential:magic_study");
            add(stacks, represented, book);
        }
        for (var item : List.of(ArchessentialCraft.MAGIC_LENS, ArchessentialCraft.RESEARCH_TABLE_ITEM,
                ArchessentialCraft.RESEARCH_NOTES, ArchessentialCraft.DEEPSLATE_MITHRIL_ORE_ITEM,
                ArchessentialCraft.RAW_MITHRIL, ArchessentialCraft.MITHRIL_INGOT))
            add(stacks, represented, item.get().getDefaultInstance());
        for (MachineKind kind : MachineKind.values())
            add(stacks, represented, AlchemyContent.MACHINES.get(kind).get().asItem().getDefaultInstance());
        AlchemyContent.MATERIALS.values().forEach(item -> add(stacks, represented, item.get().getDefaultInstance()));
        for (int type = 0; type < 7; type++) add(stacks, represented, Essences.bottle(type, 16));
        for (int type = 0; type < 7; type++) add(stacks, represented, Essences.residue(type, 16));
        AlchemyContent.ELIXIRS.values().forEach(item -> add(stacks, represented, item.get().getDefaultInstance()));

        List<ItemStack> ingredients = new ArrayList<>(Collections.nCopies(6, ItemStack.EMPTY));
        ingredients.set(0, AlchemyContent.ELIXIRS.get("windwalking").get().getDefaultInstance());
        ingredients.set(1, AlchemyContent.ELIXIRS.get("spellward").get().getDefaultInstance());
        add(stacks, represented, Objects.requireNonNull(PotionMixing.mix(ingredients)).output());

        for (var potion : AlchemyEffects.TYPES.values()) {
            add(stacks, represented, PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), potion.get()));
            add(stacks, represented, PotionUtils.setPotion(new ItemStack(Items.LINGERING_POTION), potion.get()));
        }
        // New mod items remain discoverable even before they are assigned a position in the catalogue.
        ArchessentialCraft.ITEMS.getEntries().stream()
                .sorted(Comparator.comparing(item -> item.getId().toString()))
                .filter(item -> !represented.contains(item.get()))
                .forEach(item -> add(stacks, represented, item.get().getDefaultInstance()));
        return List.copyOf(stacks);
    }

    private static void add(List<ItemStack> stacks, Set<Item> represented, ItemStack stack) {
        if (stack.isEmpty()) return;
        stack.setCount(1);
        stacks.add(stack);
        represented.add(stack.getItem());
    }

    private ModCreativeTabs() {}
}
