package io.github.SanWhite0.archessential.magic;

import com.google.gson.JsonObject;
import net.minecraft.util.GsonHelper;

import java.util.EnumMap;
import java.util.Locale;

/** Shared parser for the data-driven aspect vectors used by item and fluid tables. */
final class AspectJson {
    private AspectJson() {
    }

    static AspectVector parse(JsonObject root) {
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
        DataParseException(String message) {
            super(message);
        }
    }
}
