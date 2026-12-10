package com.mason.maremote;

import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.ItemList;
import androidx.car.app.model.ListTemplate;
import androidx.car.app.model.Row;
import androidx.car.app.model.Template;

/** Home screen: every Music Assistant speaker with what it's playing. Tap one to control it. */
final class SpeakersScreen extends LiveScreen {
    SpeakersScreen(@NonNull CarContext car, MaSession session) { super(car, session); }

    @Override
    String key() {
        StringBuilder sb = new StringBuilder(String.valueOf(session.error)).append(session.loaded);
        for (Player p : session.players) sb.append(p.key()).append(session.artFor(p) != null);
        return sb.toString();
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        drawn();
        ListTemplate.Builder t = new ListTemplate.Builder()
                .setTitle("Speakers")
                .setHeaderAction(Action.APP_ICON)
                .setActionStrip(new ActionStrip.Builder()
                        .addAction(new Action.Builder().setTitle("Favourites").setIcon(icon(R.drawable.ic_star))
                                .setOnClickListener(() -> getScreenManager().push(
                                        new FavouritesScreen(getCarContext(), session)))
                                .build())
                        .addAction(new Action.Builder().setTitle("Unlink all")
                                .setOnClickListener(session::unlinkAll).build())
                        .build());

        if (!session.loaded) return t.setLoading(true).build();

        ItemList.Builder list = new ItemList.Builder();
        if (session.error != null) {
            list.addItem(new Row.Builder().setTitle("Can't load speakers").addText(session.error)
                    .setOnClickListener(session::refresh).build());
        } else if (session.players.isEmpty()) {
            list.addItem(new Row.Builder().setTitle("No Music Assistant speakers found").build());
        }
        for (Player p : session.players) {
            String name = p.name + (p.groupSize() > 1 && !p.follower() ? "  ·  +" + (p.groupSize() - 1) : "")
                    + (p.follower() ? "  ·  linked" : "");
            Row.Builder r = new Row.Builder().setTitle(name).addText(p.nowPlaying());
            String vol = p.volumeText();
            if (!vol.isEmpty()) r.addText(vol);
            Bitmap b = session.artFor(p);
            r.setImage(b != null ? bitmap(b) : icon(R.drawable.ic_speaker), Row.IMAGE_TYPE_LARGE);
            r.setOnClickListener(() -> {
                session.selected = p.id;
                getScreenManager().push(new PlayerScreen(getCarContext(), session, p.id));
            });
            list.addItem(r.build());
        }
        return t.setSingleList(list.build()).build();
    }
}
