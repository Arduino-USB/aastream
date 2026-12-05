package com.aastream;

import android.util.Log;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

public class ActionServer {

    private static final String TAG = "ActionServer";
    private static final CopyOnWriteArrayList<BiConsumer<String, Object>> callbacks = new CopyOnWriteArrayList<>();

    public static void register(BiConsumer<String, Object> callback) {
        if (callback == null) {
            Log.w(TAG, "register() ignored null callback");
            return;
        }
        boolean added = callbacks.addIfAbsent(callback);
        if (added) {
            Log.d(TAG, "Registered callback " + callback + " (total=" + callbacks.size() + ")");
        } else {
            Log.d(TAG, "Callback already registered, skipping: " + callback + " (total=" + callbacks.size() + ")");
        }
    }

    public static void unregister(BiConsumer<String, Object> callback) {
        if (callback == null) {
            Log.w(TAG, "unregister() ignored null callback");
            return;
        }
        boolean removed = callbacks.remove(callback);
        if (removed) {
            Log.d(TAG, "Unregistered callback " + callback + " (remaining=" + callbacks.size() + ")");
        } else {
            Log.w(TAG, "unregister() could not find callback: " + callback + " (remaining=" + callbacks.size() + ")");
        }
    }

    public static void trigger(String action, Object data) {
        int count = callbacks.size();
        Log.d(TAG, "Triggering action='" + action + "', data=" + data + ", listeners=" + count);

        if (count == 0) {
            Log.w(TAG, "No callbacks registered for action='" + action + "'");
            return;
        }

        for (int i = 0; i < callbacks.size(); i++) {
            BiConsumer<String, Object> callback = callbacks.get(i);
            if (callback == null) {
                Log.w(TAG, "Skipping null callback at index " + i + " for action='" + action + "'");
                continue;
            }
            try {
                Log.v(TAG, "Dispatching action='" + action + "' to index " + i + " (" + callback + ")");
                callback.accept(action, data);
            } catch (Exception e) {
                Log.e(TAG, "Error in callback at index " + i + " (" + callback + ") for action='" + action + "'", e);
            }
        }

        Log.d(TAG, "Finished triggering action='" + action + "' (final count=" + callbacks.size() + ")");
    }
}
