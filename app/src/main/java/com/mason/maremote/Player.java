package com.mason.maremote;

import org.json.JSONArray;
import org.json.JSONObject;

/** A Music Assistant speaker, from its Home Assistant media_player state. */
final class Player {
    final String id, name, state, title, artist, album, picture;
    final double volume;
    final boolean muted;
    final JSONArray members;   // group_members; first entry is the group leader

    Player(JSONObject s) {
        id = s.optString("entity_id");
        state = s.optString("state", "unavailable");
        JSONObject a = s.optJSONObject("attributes");
        if (a == null) a = new JSONObject();
        name = a.optString("friendly_name", id);
        title = a.optString("media_title", "");
        artist = a.optString("media_artist", "");
        album = a.optString("media_album_name", "");
        picture = a.optString("entity_picture", "");
        volume = a.optDouble("volume_level", -1);
        muted = a.optBoolean("is_volume_muted");
        members = a.optJSONArray("group_members");
    }

    boolean playing()   { return "playing".equals(state); }
    boolean available() { return !"unavailable".equals(state) && !"unknown".equals(state); }

    /** True when this speaker is grouped and follows another one. */
    boolean follower() {
        return members != null && members.length() > 1 && !id.equals(members.optString(0));
    }

    int groupSize() { return members == null ? 1 : Math.max(1, members.length()); }

    String nowPlaying() {
        if (!available()) return "Unavailable";
        if (title.isEmpty()) return "playing".equals(state) ? "Playing" : cap(state);
        return artist.isEmpty() ? title : title + " — " + artist;
    }

    String volumeText() {
        if (volume < 0) return "";
        return muted ? "Muted" : "Volume " + Math.round(volume * 100) + "%";
    }

    /** Same speaker showing the same thing (so the car screen needn't refresh). */
    String key() {
        return id + state + title + artist + Math.round(volume * 100) + muted + groupSize() + picture;
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
