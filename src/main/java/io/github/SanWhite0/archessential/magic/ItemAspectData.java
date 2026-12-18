package io.github.SanWhite0.archessential.magic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Optional;

/** Loads item aspect values from data/<namespace>/item_aspects/*.json. */
@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ItemAspectData extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(ArchessentialCraft.MOD_ID + "/item_aspects");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile Map<ResourceLocation, AspectVector> VALUES = Map.of();

    public ItemAspectData() {
        super(GSON, "item_aspects");
    }

    @SubscribeEvent
    public static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new ItemAspectData());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        VALUES = AspectTableLoader.load(files, "item", "item", LOGGER);
        LOGGER.info("Loaded aspect values for {} items", VALUES.size());
    }

    public static Optional<AspectVector> forItem(ResourceLocation itemId) {
        return Optional.ofNullable(VALUES.get(itemId));
    }

    public static Optional<AspectVector> forStack(ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : forItem(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                .map(value -> value.multipliedBy(stack.getCount()));
    }
}
