package com.mason.maremote;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Home Assistant REST client. Tries the home address first and the fallback (e.g. the
 * external https URL) next, and remembers whichever answered.
 */
final class Ha {
    interface Result { void done(Object json, String error); }
    interface Image { void done(Bitmap b); }


    private final SharedPreferences prefs;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService net = Executors.newSingleThreadExecutor();
    private final ExecutorService img = Executors.newFixedThreadPool(2);
    private final LruCache<String, Bitmap> images = new LruCache<>(24);
    private int working;   // index into bases() that answered last

    Ha(Context c) { prefs = c.getSharedPreferences("ma_remote", Context.MODE_PRIVATE); }

    // ------------------------------------------------------------------ settings
    String url()      { return prefs.getString("url", ""); }
    String fallback() { return prefs.getString("fallback", ""); }
    String token()    { return prefs.getString("token", "").replaceAll("\\s", ""); }
    String entry()    { return prefs.getString("entry", "").trim(); }

    void save(String url, String fallback, String token, String entry) {
        prefs.edit().putString("url", clean(url)).putString("fallback", clean(fallback))
                .putString("token", token.trim()).putString("entry", entry.trim()).apply();
        working = 0;
    }

    private static String clean(String u) { return u.trim().replaceAll("/+$", ""); }

    boolean ready() { return !token().isEmpty() && !(url().isEmpty() && fallback().isEmpty()); }

    private String[] bases() {
        String u = url(), f = fallback();
        if (u.isEmpty()) return new String[]{f};
        return f.isEmpty() ? new String[]{u} : new String[]{u, f};
    }

    String base() {
        String[] b = bases();
        return b[Math.min(working, b.length - 1)];
    }

    // ------------------------------------------------------------------ calls
    void get(String path, Result cb) { net.execute(() -> deliver(cb, path, null)); }

    void post(String path, JSONObject body, Result cb) { net.execute(() -> deliver(cb, path, body)); }

    void call(String domain, String service, JSONObject data, Result cb) {
        post("/api/services/" + domain + "/" + service, data, cb);
    }

    /** Runs a Music Assistant service that returns data (search, get_library). */
    void maQuery(String service, JSONObject data, Result cb) {
        if (entry().isEmpty()) {
            ui.post(() -> cb.done(null, "Add the Music Assistant config entry ID in the MA Remote app on your phone"));
            return;
        }
        try { data.put("config_entry_id", entry()); } catch (Exception ignored) { }
        post("/api/services/music_assistant/" + service + "?return_response", data, (json, err) -> {
            JSONObject r = json instanceof JSONObject ? ((JSONObject) json).optJSONObject("service_response") : null;
            cb.done(r, err);
        });
    }

    /** Album art from an entity_picture path; cached, scaled to ~256 px. */
    void image(String path, Image cb) {
        if (path == null || path.isEmpty()) { cb.done(null); return; }
        String u = path.startsWith("http") ? path : base() + path;
        Bitmap hit = images.get(u);
        if (hit != null) { cb.done(hit); return; }
        String tok = token(), b0 = base();
        img.execute(() -> {
            Bitmap b = null;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                c.setConnectTimeout(5000);
                c.setReadTimeout(8000);
                if (u.startsWith(b0)) c.setRequestProperty("Authorization", "Bearer " + tok);
                if (c.getResponseCode() == 200) {
                    byte[] bytes = readAll(c.getInputStream());
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
                    int s = 1;
                    while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= 256) s *= 2;
                    o = new BitmapFactory.Options();
                    o.inSampleSize = s;
                    b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
                    if (b != null) images.put(u, b);
                }
                c.disconnect();
            } catch (Exception ignored) { }
            Bitmap fb = b;
            ui.post(() -> cb.done(fb));
        });
    }

    // ------------------------------------------------------------------ plumbing
    private void deliver(Result cb, String path, JSONObject body) {
        Object res = null;
        String err = null;
        String[] b = bases();
        for (int n = 0; n < b.length; n++) {
            int i = (working + n) % b.length;
            try {
                res = request(b[i], path, body);
                working = i;
                err = null;
                break;
            } catch (HttpError e) {
                err = describe(e);
                break;                      // HA answered; another address won't help
            } catch (Exception e) {
                err = describe(e);
            }
        }
        Object fr = res;
        String fe = err;
        if (cb != null) ui.post(() -> cb.done(fr, fe));
    }

    private Object request(String base, String path, JSONObject body) throws Exception {
        if (!ready()) throw new IllegalStateException("not set up");
        HttpURLConnection c = (HttpURLConnection) new URL(base + path).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(path.contains("return_response") ? 25000 : 8000);
        c.setRequestProperty("Authorization", "Bearer " + token());
        c.setRequestProperty("Content-Type", "application/json");
        if (body != null) {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            try (OutputStream os = c.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) { c.disconnect(); throw new HttpError(code); }
        String text = new String(readAll(c.getInputStream()), StandardCharsets.UTF_8).trim();
        c.disconnect();
        if (text.isEmpty()) return new JSONObject();
        return text.startsWith("[") ? new JSONArray(text) : new JSONObject(text);
    }

    private static byte[] readAll(InputStream in) throws Exception {
        try (InputStream is = in; ByteArrayOutputStream bo = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }

    static final class HttpError extends Exception {
        final int code;
        HttpError(int code) { super("HTTP " + code); this.code = code; }
    }

    private static String describe(Exception e) {
        if (e instanceof HttpError) {
            int c = ((HttpError) e).code;
            return c == 401 ? "Home Assistant rejected the token" : "Home Assistant answered " + c;
        }
        if (e instanceof IllegalStateException) return "Add your Home Assistant token in the MA Remote app on your phone";
        return "Can't reach Home Assistant";
    }
}
