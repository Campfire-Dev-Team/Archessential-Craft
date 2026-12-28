package io.github.SanWhite0.archessential;

import io.github.SanWhite0.archessential.block.ResearchTableBlock;
import io.github.SanWhite0.archessential.block.entity.ResearchTableBlockEntity;
import io.github.SanWhite0.archessential.item.ResearchNotesItem;
import io.github.SanWhite0.archessential.item.MagicLensItem;
import io.github.SanWhite0.archessential.menu.ResearchTableMenu;
import io.github.SanWhite0.archessential.ModNetwork;
import io.github.SanWhite0.archessential.magic.ManaConfig;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

// FUCK YOU ,ANTROPIC & DARIO

@Mod(ArchessentialCraft.MOD_ID)
public final class ArchessentialCraft {
    public static final String MOD_ID = "archessential";

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MOD_ID);

    public static final RegistryObject<Block> RESEARCH_TABLE = BLOCKS.register("research_table",
            () -> new ResearchTableBlock(BlockBehaviour.Properties.of().strength(2.5F).noOcclusion()));
    public static final RegistryObject<Item> RESEARCH_TABLE_ITEM = ITEMS.register("research_table",
            () -> new BlockItem(RESEARCH_TABLE.get(), new Item.Properties()));
    public static final RegistryObject<Item> RESEARCH_NOTES = ITEMS.register("research_notes",
            () -> new ResearchNotesItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Block> DEEPSLATE_MITHRIL_ORE = BLOCKS.register("deepslate_mithril_ore",
            () -> new Block(BlockBehaviour.Properties.of().strength(4.5F, 3.0F)
                    .requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE)));
    public static final RegistryObject<Item> DEEPSLATE_MITHRIL_ORE_ITEM = ITEMS.register("deepslate_mithril_ore",
            () -> new BlockItem(DEEPSLATE_MITHRIL_ORE.get(), new Item.Properties()));
    public static final RegistryObject<Item> RAW_MITHRIL = ITEMS.register("raw_mithril",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> MITHRIL_INGOT = ITEMS.register("mithril_ingot",
            () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> MAGIC_LENS = ITEMS.register("magic_lens",
            () -> new MagicLensItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<BlockEntityType<ResearchTableBlockEntity>> RESEARCH_TABLE_ENTITY =
            BLOCK_ENTITIES.register("research_table", () -> BlockEntityType.Builder.of(
                    ResearchTableBlockEntity::new, RESEARCH_TABLE.get()).build(null));
    public static final RegistryObject<MenuType<ResearchTableMenu>> RESEARCH_TABLE_MENU = MENUS.register(
            "research_table", () -> IForgeMenuType.create(ResearchTableMenu::new));

    public ArchessentialCraft(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        io.github.SanWhite0.archessential.alchemy.AlchemyContent.register(context);
        if (!FMLEnvironment.production) {
            // GameTest fixtures live in the main source set for Forge discovery; keep them out of production registries.
            io.github.SanWhite0.archessential.multiblock.test.MultiblockTestContent.register();
            bus.addListener(io.github.SanWhite0.archessential.multiblock.test.MultiblockTestContent::commonSetup);
        }
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        ModCreativeTabs.register(bus);
        ManaConfig.register();
        ModNetwork.register();
    }
}
