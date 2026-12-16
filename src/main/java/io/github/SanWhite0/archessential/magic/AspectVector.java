package io.github.SanWhite0.archessential.magic;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Immutable quantities of the four elements and three alchemical qualities. */
public final class AspectVector {
    private final Map<Element, Integer> elements;
    private final Map<Quality, Integer> qualities;

    public AspectVector(Map<Element, Integer> elements, Map<Quality, Integer> qualities) {
        this.elements = immutableNonNegative(elements, Element.class);
        this.qualities = immutableNonNegative(qualities, Quality.class);
    }

    public static AspectVector empty() {
        return new AspectVector(Map.of(), Map.of());
    }

    public int element(Element element) { return elements.getOrDefault(element, 0); }
    public int quality(Quality quality) { return qualities.getOrDefault(quality, 0); }
    public Map<Element, Integer> elements() { return elements; }
    public Map<Quality, Integer> qualities() { return qualities; }
    public boolean isEmpty() { return elements.isEmpty() && qualities.isEmpty(); }

    public boolean contains(AspectVector cost) {
        for (Element element : Element.values()) if (element(element) < cost.element(element)) return false;
        for (Quality quality : Quality.values()) if (quality(quality) < cost.quality(quality)) return false;
        return true;
    }

    public AspectVector plus(AspectVector other) {
        EnumMap<Element, Integer> nextElements = new EnumMap<>(Element.class);
        EnumMap<Quality, Integer> nextQualities = new EnumMap<>(Quality.class);
        for (Element element : Element.values()) {
            int amount = Math.addExact(element(element), other.element(element));
            if (amount > 0) nextElements.put(element, amount);
        }
        for (Quality quality : Quality.values()) {
            int amount = Math.addExact(quality(quality), other.quality(quality));
            if (amount > 0) nextQualities.put(quality, amount);
        }
        return new AspectVector(nextElements, nextQualities);
    }

    public AspectVector minus(AspectVector cost) {
        if (!contains(cost)) throw new IllegalArgumentException("Insufficient aspects");
        EnumMap<Element, Integer> nextElements = new EnumMap<>(Element.class);
        EnumMap<Quality, Integer> nextQualities = new EnumMap<>(Quality.class);
        for (Element element : Element.values()) {
            int amount = element(element) - cost.element(element);
            if (amount > 0) nextElements.put(element, amount);
        }
        for (Quality quality : Quality.values()) {
            int amount = quality(quality) - cost.quality(quality);
            if (amount > 0) nextQualities.put(quality, amount);
        }
        return new AspectVector(nextElements, nextQualities);
    }

    public AspectVector multipliedBy(int count) {
        if (count < 0) throw new IllegalArgumentException("Count cannot be negative");
        EnumMap<Element, Integer> scaledElements = new EnumMap<>(Element.class);
        EnumMap<Quality, Integer> scaledQualities = new EnumMap<>(Quality.class);
        for (Element element : Element.values()) {
            int amount = Math.multiplyExact(element(element), count);
            if (amount > 0) scaledElements.put(element, amount);
        }
        for (Quality quality : Quality.values()) {
            int amount = Math.multiplyExact(quality(quality), count);
            if (amount > 0) scaledQualities.put(quality, amount);
        }
        return new AspectVector(scaledElements, scaledQualities);
    }

    private static <E extends Enum<E>> Map<E, Integer> immutableNonNegative(Map<E, Integer> input, Class<E> enumType) {
        EnumMap<E, Integer> copy = new EnumMap<>(enumType);
        input.forEach((aspect, amount) -> {
            if (amount == null || amount < 0) throw new IllegalArgumentException("Aspect amounts must be non-negative");
            if (amount > 0) copy.put(aspect, amount);
        });
        return Collections.unmodifiableMap(copy);
    }
}
