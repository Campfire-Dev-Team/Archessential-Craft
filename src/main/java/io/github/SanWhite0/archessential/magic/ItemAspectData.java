package io.github.SanWhite0.archessential.magic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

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
        Map<ResourceLocation, AspectVector> loaded = new HashMap<>();
        new TreeMap<>(files).forEach((fileId, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                ResourceLocation itemId = ResourceLocation.tryParse(GsonHelper.getAsString(root, "item"));
                if (itemId == null) throw new DataParseException("Invalid item id");
                AspectVector vector = parseVector(GsonHelper.getAsJsonObject(root, "aspects"));
                if (loaded.put(itemId, vector) != null) {
                    LOGGER.warn("More than one item aspect entry targets {}; a later entry is used", itemId);
                }
            } catch (RuntimeException exception) {
                LOGGER.error("Failed to load item aspect data from {}: {}", fileId, exception.getMessage());
            }
        });
        VALUES = Map.copyOf(loaded);
        LOGGER.info("Loaded aspect values for {} items", VALUES.size());
    }

    public static Optional<AspectVector> forItem(ResourceLocation itemId) {
        return Optional.ofNullable(VALUES.get(itemId));
    }

    public static Optional<AspectVector> forStack(ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : forItem(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                .map(value -> value.multipliedBy(stack.getCount()));
    }

    private static AspectVector parseVector(JsonObject root) {
        EnumMap<Element, Integer> elements = new EnumMap<>(Element.class);
        EnumMap<Quality, Integer> qualities = new EnumMap<>(Quality.class);
        if (root.has("elements")) {
            JsonObject values = GsonHelper.getAsJsonObject(root, "elements");
            values.entrySet().forEach(entry -> elements.put(parseEnum(Element.class, entry.getKey()),
                    nonNegative(entry.getValue().getAsInt(), entry.getKey())));
        }
        if (root.has("qualities")) {
            JsonObject values = GsonHelper.getAsJsonObject(root, "qualities");
            values.entrySet().forEach(entry -> qualities.put(parseEnum(Quality.class, entry.getKey()),
                    nonNegative(entry.getValue().getAsInt(), entry.getKey())));
        }
        return new AspectVector(elements, qualities);
    }

    private static int nonNegative(int amount, String aspect) {
        if (amount < 0) throw new DataParseException("Aspect '" + aspect + "' cannot be negative");
        return amount;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> enumType, String name) {
        try {
            return Enum.valueOf(enumType, name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new DataParseException("Unknown " + enumType.getSimpleName() + " '" + name + "'");
        }
    }

    private static final class DataParseException extends RuntimeException {
        private DataParseException(String message) {
            super(message);
        }
    }
}
