package com.financialtracker.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.UUID;

/**
 * Local-only queue of bill updates detected from notifications.
 * Stored in the app's private SharedPreferences; nothing leaves the phone.
 * Items stay here until the user taps Accept or Dismiss in the UI.
 */
public final class DetectedStore {
    private static final String PREFS = "detected_bills";
    private static final String KEY = "queue_json";
    private static final int MAX_ITEMS = 50;

    private DetectedStore() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized JSONArray load(Context ctx) {
        try {
            String raw = prefs(ctx).getString(KEY, "[]");
            return new JSONArray(raw == null ? "[]" : raw);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static synchronized void save(Context ctx, JSONArray arr) {
        prefs(ctx).edit().putString(KEY, arr.toString()).apply();
    }

    /** Add a detected suggestion unless an identical one is already queued. */
    public static synchronized boolean add(Context ctx, BillParser.Detected d) {
        try {
            JSONArray arr = load(ctx);
            String key = d.dedupeKey();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && key.equals(o.optString("dedupeKey"))) return false;
            }
            JSONObject o = new JSONObject();
            o.put("id", "det-" + UUID.randomUUID().toString());
            o.put("kind", d.kind);
            o.put("issuer", d.issuer);
            o.put("amount", d.amount);
            o.put("dueDate", d.dueDate == null ? "" : d.dueDate);
            o.put("sourcePkg", d.sourcePkg);
            o.put("rawTitle", d.rawTitle);
            o.put("rawText", d.rawText);
            o.put("detectedAt", d.detectedAt);
            o.put("dedupeKey", key);
            JSONArray out = new JSONArray();
            out.put(o);
            for (int i = 0; i < arr.length() && out.length() < MAX_ITEMS; i++) out.put(arr.get(i));
            save(ctx, out);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static synchronized void remove(Context ctx, String id) {
        try {
            JSONArray arr = load(ctx);
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && !id.equals(o.optString("id"))) out.put(o);
            }
            save(ctx, out);
        } catch (Exception ignored) {}
    }

    public static String toJson(Context ctx) {
        return load(ctx).toString();
    }
}
