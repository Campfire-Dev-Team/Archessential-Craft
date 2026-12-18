package io.github.SanWhite0.archessential.magic;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** Shared parsing for the item_aspects and fluid_aspects data tables. */
final class AspectTableLoader {
    static Map<ResourceLocation, AspectVector> load(Map<ResourceLocation, JsonElement> files,
                                                    String idField, String kind, Logger logger) {
        Map<ResourceLocation, AspectVector> loaded = new HashMap<>();
        new TreeMap<>(files).forEach((fileId, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                ResourceLocation targetId = ResourceLocation.tryParse(GsonHelper.getAsString(root, idField));
                if (targetId == null) throw new IllegalArgumentException("Invalid " + kind + " id");
                AspectVector vector = AspectJson.parse(GsonHelper.getAsJsonObject(root, "aspects"));
                if (loaded.put(targetId, vector) != null) {
                    logger.warn("More than one {} aspect entry targets {}; a later entry is used", kind, targetId);
                }
            } catch (RuntimeException exception) {
                logger.error("Failed to load {} aspect data from {}: {}", kind, fileId, exception.getMessage());
            }
        });
        return Map.copyOf(loaded);
    }

    private AspectTableLoader() {}
}
