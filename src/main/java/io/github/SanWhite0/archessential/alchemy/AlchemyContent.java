package io.github.SanWhite0.archessential.alchemy;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import java.util.*;

public final class AlchemyContent {
    public static final Map<MachineKind, RegistryObject<Block>> MACHINES = new EnumMap<>(MachineKind.class);
    public static final Map<String, RegistryObject<Item>> MATERIALS = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<Item>> ELIXIRS = new LinkedHashMap<>();
    public static final RegistryObject<Item> ESSENCE_BOTTLE = ArchessentialCraft.ITEMS.register("essence_bottle", EssenceBottleItem::new);
    public static final RegistryObject<Item> ESSENCE_RESIDUE = ArchessentialCraft.ITEMS.register("essence_residue", EssenceBottleItem::new);
    public static final RegistryObject<Item> COCKTAIL = ArchessentialCraft.ITEMS.register("alchemical_cocktail", () -> new PotionItem(new Item.Properties().stacksTo(16)) {
        @Override public String getDescriptionId(ItemStack stack) { return getDescriptionId(); }
    });
    public static final RegistryObject<Item> VIRULENT_WASTE = ArchessentialCraft.ITEMS.register("virulent_waste", VirulentWasteItem::new);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, ArchessentialCraft.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, ArchessentialCraft.MOD_ID);
    public static final RegistryObject<RecipeType<AlchemyRecipe>> RECIPE_TYPE = RECIPE_TYPES.register("alchemy", () -> new RecipeType<>() {
        @Override public String toString() { return "archessential:alchemy"; }
    });
    public static final RegistryObject<RecipeSerializer<AlchemyRecipe>> RECIPE_SERIALIZER = SERIALIZERS.register("alchemy", AlchemyRecipe.Serializer::new);
    static {
        for (MachineKind kind : MachineKind.values()) {
            RegistryObject<Block> block = ArchessentialCraft.BLOCKS.register(kind.id, () -> new AlchemyMachineBlock(kind,
                    BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
            MACHINES.put(kind, block);
            ArchessentialCraft.ITEMS.register(kind.id, () -> new BlockItem(block.get(), new Item.Properties()));
        }
        for (String name : List.of("conductive_mithril_ingot", "phase_steel_ingot", "ember_brass_ingot", "inert_slag"))
            MATERIALS.put(name, ArchessentialCraft.ITEMS.register(name, () -> new Item(new Item.Properties())));
        MATERIALS.put("virulent_waste", VIRULENT_WASTE);
        for (String name : AlchemyEffects.TYPES.keySet())
            ELIXIRS.put(name, ArchessentialCraft.ITEMS.register(name + "_elixir", () -> new ElixirItem(name)));
    }
    public static final RegistryObject<BlockEntityType<AlchemyMachineEntity>> ENTITY = ArchessentialCraft.BLOCK_ENTITIES.register("alchemy_machine",
            () -> BlockEntityType.Builder.of(AlchemyMachineEntity::new, MACHINES.values().stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<MenuType<AlchemyMenu>> MENU = ArchessentialCraft.MENUS.register("alchemy", () -> IForgeMenuType.create(AlchemyMenu::new));
    public static void register(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        SpellAttributes.REGISTER.register(bus);
        RECIPE_TYPES.register(bus); SERIALIZERS.register(bus);
        AlchemyEffects.EFFECTS.register(bus); AlchemyEffects.POTIONS.register(bus);
        context.registerConfig(ModConfig.Type.SERVER, AlchemyConfig.SPEC, "archessential-alchemy.toml");
    }
    private AlchemyContent() {}
}
