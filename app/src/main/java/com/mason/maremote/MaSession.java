package com.mason.maremote;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.car.app.CarToast;
import androidx.car.app.Screen;
import androidx.car.app.Session;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One Android Auto connection: polls the speakers and runs the controls for every screen. */
final class MaSession extends Session {
    interface Observer { void onUpdate(); }

    private static final long POLL_MS = 3000;

    Ha ha;
    final List<Player> players = new ArrayList<>();
    final Map<String, Bitmap> art = new HashMap<>();
    String error;
    boolean loaded;
    String selected;   // speaker the Favourites screen plays on

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Observer> observers = new ArrayList<>();
    private boolean polling;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            refresh();
            main.postDelayed(this, POLL_MS);
        }
    };

    @NonNull
    @Override
    public Screen onCreateScreen(@NonNull Intent intent) {
        ha = new Ha(getCarContext());
        getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onStart(@NonNull LifecycleOwner o) { polling = true; main.post(poll); }
            @Override public void onStop(@NonNull LifecycleOwner o) { polling = false; main.removeCallbacks(poll); }
        });
        return new SpeakersScreen(getCarContext(), this);
    }

    void addObserver(Observer o) { observers.add(o); }
    void removeObserver(Observer o) { observers.remove(o); }

    private void changed() {
        for (Observer o : new ArrayList<>(observers)) o.onUpdate();
    }

    Player find(String id) {
        for (Player p : players) if (p.id.equals(id)) return p;
        return null;
    }

    /** Speaker to play favourites on: the chosen one, else whatever is playing, else the first. */
    Player target() {
        Player p = selected == null ? null : find(selected);
        if (p != null) return p;
        for (Player q : players) if (q.playing() && !q.follower()) return q;
        return players.isEmpty() ? null : players.get(0);
    }

    // ------------------------------------------------------------------ reading
    void refresh() {
        if (!ha.ready()) {
            error = "Open MA Remote on your phone and enter your Home Assistant address and token";
            loaded = true;
            changed();
            return;
        }
        ha.get("/api/states", (json, err) -> {
            if (!polling && loaded) return;
            loaded = true;
            if (err != null) { error = err; changed(); return; }
            error = null;
            List<Player> mass = new ArrayList<>(), all = new ArrayList<>();
            JSONArray list = (JSONArray) json;
            for (int i = 0; i < list.length(); i++) {
                JSONObject s = list.optJSONObject(i);
                if (s == null || !s.optString("entity_id").startsWith("media_player.")) continue;
                Player p = new Player(s);
                all.add(p);
                JSONObject a = s.optJSONObject("attributes");
                if (a != null && (a.has("mass_player_type") || "music_assistant".equals(a.optString("app_id"))))
                    mass.add(p);
            }
            List<Player> got = mass.isEmpty() ? all : mass;
            Collections.sort(got, (x, y) -> {
                if (x.playing() != y.playing()) return x.playing() ? -1 : 1;
                if (x.available() != y.available()) return x.available() ? -1 : 1;
                return x.name.compareToIgnoreCase(y.name);
            });
            players.clear();
            players.addAll(got);
            for (Player p : got) loadArt(p);
            changed();
        });
    }

    private void loadArt(Player p) {
        if (p.picture.isEmpty() || art.containsKey(p.picture)) return;
        art.put(p.picture, null);   // mark as loading
        ha.image(p.picture, b -> {
            if (b == null) { art.remove(p.picture); return; }
            art.put(p.picture, b);
            changed();
        });
    }

    Bitmap artFor(Player p) { return p == null || p.picture.isEmpty() ? null : art.get(p.picture); }

    // ------------------------------------------------------------------ controls
    private JSONObject target(String id) {
        JSONObject d = new JSONObject();
        try { d.put("entity_id", id); } catch (Exception ignored) { }
        return d;
    }

    void service(String service, String id) {
        ha.call("media_player", service, target(id), after());
    }

    void volumeStep(Player p, int dir) {
        double v = Math.max(0, Math.min(1, (p.volume < 0 ? 0.3 : p.volume) + dir * 0.05));
        JSONObject d = target(p.id);
        try { d.put("volume_level", Math.round(v * 100) / 100.0); } catch (Exception ignored) { }
        ha.call("media_player", "volume_set", d, after());
    }

    void playEverywhere(Player lead) {
        JSONArray others = new JSONArray();
        for (Player p : players) if (!p.id.equals(lead.id) && p.available()) others.put(p.id);
        if (others.length() == 0) { toast("No other speakers to link"); return; }
        JSONObject d = target(lead.id);
        try { d.put("group_members", others); } catch (Exception ignored) { }
        ha.call("media_player", "join", d, after());
        toast("Playing on all speakers from " + lead.name);
    }

    void unlinkAll() {
        int n = 0;
        for (Player p : players) if (p.follower()) { service("unjoin", p.id); n++; }
        toast(n == 0 ? "No speakers are linked" : "Unlinked " + n + " speaker" + (n == 1 ? "" : "s"));
    }

    void playItem(JSONObject item, Player on) {
        if (on == null) { toast("No speakers found"); return; }
        JSONObject d = target(on.id);
        try {
            d.put("media_id", item.optString("uri"));
            d.put("media_type", item.optString("media_type", "playlist"));
        } catch (Exception ignored) { }
        ha.call("music_assistant", "play_media", d, after());
        toast("Playing " + item.optString("name") + " on " + on.name);
    }

    /** Re-read soon after a command so the screen shows the result. */
    private Ha.Result after() {
        return (json, err) -> {
            if (err != null) toast(err);
            main.postDelayed(this::refresh, 600);
        };
    }

    void toast(String msg) {
        CarToast.makeText(getCarContext(), msg, CarToast.LENGTH_SHORT).show();
    }
}
