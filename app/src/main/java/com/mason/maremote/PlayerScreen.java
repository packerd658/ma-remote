package com.mason.maremote;

import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.GridItem;
import androidx.car.app.model.GridTemplate;
import androidx.car.app.model.ItemList;
import androidx.car.app.model.Template;

/** One speaker: big tiles for play/pause (with album art), skip, volume and grouping. */
final class PlayerScreen extends LiveScreen {
    private final String id;

    PlayerScreen(@NonNull CarContext car, MaSession session, String id) {
        super(car, session);
        this.id = id;
    }

    @Override
    String key() {
        Player p = session.find(id);
        return p == null ? "gone" : p.key() + (session.artFor(p) != null);
    }

    private GridItem tile(String title, String text, int iconRes, Runnable click) {
        GridItem.Builder g = new GridItem.Builder().setTitle(title)
                .setImage(icon(iconRes), GridItem.IMAGE_TYPE_ICON)
                .setOnClickListener(click::run);
        if (text != null && !text.isEmpty()) g.setText(text);
        return g.build();
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        drawn();
        Player p = session.find(id);
        GridTemplate.Builder t = new GridTemplate.Builder().setHeaderAction(Action.BACK)
                .setTitle(p == null ? "Speaker" : p.name);
        if (p == null) return t.setLoading(true).build();

        t.setActionStrip(new ActionStrip.Builder()
                .addAction(new Action.Builder().setTitle("Favourites").setIcon(icon(R.drawable.ic_star))
                        .setOnClickListener(() -> {
                            session.selected = id;
                            getScreenManager().push(new FavouritesScreen(getCarContext(), session));
                        }).build())
                .build());

        ItemList.Builder grid = new ItemList.Builder();

        // Now playing: album art; tapping it plays or pauses.
        Bitmap art = session.artFor(p);
        GridItem.Builder now = new GridItem.Builder()
                .setTitle(p.title.isEmpty() ? (p.playing() ? "Pause" : "Play") : p.title)
                .setText(p.artist.isEmpty() ? (p.playing() ? "Tap to pause" : "Tap to play") : p.artist)
                .setOnClickListener(() -> session.service("media_play_pause", id));
        if (art != null) now.setImage(bitmap(art), GridItem.IMAGE_TYPE_LARGE);
        else now.setImage(icon(p.playing() ? R.drawable.ic_pause : R.drawable.ic_play), GridItem.IMAGE_TYPE_LARGE);
        grid.addItem(now.build());

        grid.addItem(tile(p.playing() ? "Pause" : "Play", null,
                p.playing() ? R.drawable.ic_pause : R.drawable.ic_play,
                () -> session.service("media_play_pause", id)));
        grid.addItem(tile("Previous", null, R.drawable.ic_prev,
                () -> session.service("media_previous_track", id)));
        grid.addItem(tile("Next", null, R.drawable.ic_next,
                () -> session.service("media_next_track", id)));

        String vol = p.volume < 0 ? "" : Math.round(p.volume * 100) + "%";
        grid.addItem(tile("Volume −", vol, R.drawable.ic_vol_down, () -> session.volumeStep(p, -1)));
        grid.addItem(tile("Volume +", vol, R.drawable.ic_vol_up, () -> session.volumeStep(p, 1)));

        if (p.follower()) {
            grid.addItem(tile("Unlink", "Play on its own", R.drawable.ic_ungroup,
                    () -> session.service("unjoin", id)));
        } else if (p.groupSize() > 1) {
            grid.addItem(tile("Unlink all", p.groupSize() + " speakers", R.drawable.ic_ungroup,
                    session::unlinkAll));
        } else {
            grid.addItem(tile("Play everywhere", "Link all speakers", R.drawable.ic_group,
                    () -> session.playEverywhere(p)));
        }
        return t.setSingleList(grid.build()).build();
    }
}
