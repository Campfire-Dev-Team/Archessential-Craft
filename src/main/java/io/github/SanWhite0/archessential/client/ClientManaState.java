package io.github.SanWhite0.archessential.client;

public final class ClientManaState {
    private static int current = 100;
    private static int maximum = 100;

    private ClientManaState() {
    }

    public static void set(int value, int cap) {
        maximum = Math.max(1, cap);
        current = Math.max(0, Math.min(value, maximum));
    }

    public static int current() {
        return current;
    }

    public static int maximum() {
        return maximum;
    }
}
