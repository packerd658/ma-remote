package com.mason.maremote;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.ItemList;
import androidx.car.app.model.ListTemplate;
import androidx.car.app.model.Row;
import androidx.car.app.model.Template;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Music Assistant favourites (playlists, radio, albums, artists, tracks). Tap to play. */
final class FavouritesScreen extends Screen {
    private static final String[] TYPES = {"playlist", "radio", "album", "artist", "track"};
    private static final String[] LABELS = {"Playlist", "Radio", "Album", "Artist", "Song"};

    private final MaSession session;
    private final List<JSONObject> items = new ArrayList<>();
    private boolean loading = true;
    private String error;

    FavouritesScreen(@NonNull CarContext car, MaSession session) {
        super(car);
        this.session = session;
        load(0);
    }

    private void load(int i) {
        if (i >= TYPES.length) { loading = false; invalidate(); return; }
        JSONObject b = new JSONObject();
        try {
            b.put("media_type", TYPES[i]);
            b.put("favorite", true);
            b.put("limit", 25);
        } catch (Exception ignored) { }
        session.ha.maQuery("get_library", b, (json, err) -> {
            if (err != null && items.isEmpty()) error = err;
            JSONArray list = json instanceof JSONObject ? ((JSONObject) json).optJSONArray("items") : null;
            for (int k = 0; list != null && k < list.length(); k++) {
                JSONObject it = list.optJSONObject(k);
                if (it == null) continue;
                try {
                    if (!it.has("media_type")) it.put("media_type", TYPES[i]);
                    it.put("_label", LABELS[i]);
                } catch (Exception ignored) { }
                items.add(it);
            }
            load(i + 1);
        });
    }

    /** Cycles which speaker favourites play on. */
    private void nextSpeaker() {
        List<Player> ps = session.players;
        if (ps.isEmpty()) return;
        Player cur = session.target();
        int i = cur == null ? -1 : ps.indexOf(cur);
        session.selected = ps.get((i + 1) % ps.size()).id;
        invalidate();
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        Player on = session.target();
        ListTemplate.Builder t = new ListTemplate.Builder()
                .setTitle("Favourites")
                .setHeaderAction(Action.BACK)
                .setActionStrip(new ActionStrip.Builder()
                        .addAction(new Action.Builder()
                                .setTitle(on == null ? "No speaker" : "On: " + on.name)
                                .setOnClickListener(this::nextSpeaker).build())
                        .build());
        if (loading) return t.setLoading(true).build();

        ItemList.Builder list = new ItemList.Builder();
        if (items.isEmpty()) {
            list.addItem(new Row.Builder()
                    .setTitle(error != null ? "Couldn't load favourites" : "No favourites yet")
                    .addText(error != null ? error : "Tap ♡ on anything in Music Assistant and it shows up here")
                    .build());
        }
        for (JSONObject it : items) {
            String sub = it.optString("_label");
            JSONArray artists = it.optJSONArray("artists");
            if (artists != null && artists.length() > 0) {
                JSONObject a = artists.optJSONObject(0);
                if (a != null) sub += " · " + a.optString("name");
            }
            list.addItem(new Row.Builder().setTitle(it.optString("name", "Untitled")).addText(sub)
                    .setOnClickListener(() -> session.playItem(it, session.target()))
                    .build());
        }
        return t.setSingleList(list.build()).build();
    }
}
