package com.qclient.client.util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class ChatMessageCallback {
    private static final List<Consumer<String>> listeners = new ArrayList<>();

    public static void register(Consumer<String> listener) {
        listeners.add(listener);
    }

    public static void unregister(Consumer<String> listener) {
        listeners.remove(listener);
    }

    public static void fire(String message) {
        for (Consumer<String> listener : new ArrayList<>(listeners)) {
            listener.accept(message);
        }
    }
}
