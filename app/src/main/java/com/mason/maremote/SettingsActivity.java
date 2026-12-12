package com.mason.maremote;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/** Phone screen: Home Assistant address and token, with a test that lists the speakers. */
public final class SettingsActivity extends Activity {
    private Ha ha;
    private EditText url, fallback, token, entry;
    private TextView result;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ha = new Ha(this);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        col.setPadding(pad, pad, pad, pad);

        col.addView(label("MA Remote", 26, true));
        col.addView(label("Control your Music Assistant speakers from Android Auto, through Home Assistant.", 14, false));

        col.addView(label("\nHome Assistant address", 15, true));
        url = field(ha.url(), "http://homeassistant.local:8123", false);
        col.addView(url);

        col.addView(label("\nFallback address (optional)", 15, true));
        col.addView(label("Tried when the first fails, e.g. your Home Assistant https address from outside, "
                + "for when the phone's Wi-Fi is on the Carsifi.", 13, false));
        fallback = field(ha.fallback(), "https://…", false);
        col.addView(fallback);

        col.addView(label("\nLong-lived access token", 15, true));
        col.addView(label("Home Assistant → your profile → Security → Long-lived access tokens → Create token.", 13, false));
        token = field(ha.token(), "paste token", true);
        col.addView(token);

        col.addView(label("\nMusic Assistant config entry ID (for favourites)", 15, true));
        col.addView(label("Settings → Devices & services → Music Assistant; the ID is the last part of the page address.", 13, false));
        entry = field(ha.entry(), "from the Music Assistant page URL in HA", false);
        col.addView(entry);

        Button save = new Button(this);
        save.setText("Save and test");
        save.setOnClickListener(v -> saveAndTest());
        col.addView(save);

        result = label("", 14, false);
        col.addView(result);

        col.addView(label("\nSetup", 17, true));
        col.addView(label("1. Install MA Remote from Google Play. Android Auto hides copies installed from an APK, "
                + "even with \"Unknown sources\" on.\n"
                + "2. Android Auto → Settings → Customize launcher → tick MA Remote.\n"
                + "3. In the car, open MA Remote: tap a speaker for play/pause, skip, volume and "
                + "\"Play everywhere\"; the ★ button opens your favourites.", 14, false));

        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);   // Android 15+ draws under the title bar and keyboard otherwise
        sv.addView(col);
        setContentView(sv);
    }

    private void saveAndTest() {
        ha.save(url.getText().toString(), fallback.getText().toString(),
                token.getText().toString(), entry.getText().toString());
        result.setTextColor(Color.LTGRAY);
        result.setText("Testing…");
        ha.get("/api/states", (json, err) -> {
            if (err != null) {
                result.setTextColor(Color.rgb(255, 138, 128));
                result.setText("✗ " + err);
                return;
            }
            StringBuilder names = new StringBuilder();
            int n = 0;
            JSONArray list = (JSONArray) json;
            for (int i = 0; i < list.length(); i++) {
                JSONObject s = list.optJSONObject(i);
                if (s == null || !s.optString("entity_id").startsWith("media_player.")) continue;
                JSONObject a = s.optJSONObject("attributes");
                if (a == null || !(a.has("mass_player_type") || "music_assistant".equals(a.optString("app_id")))) continue;
                names.append("\n• ").append(a.optString("friendly_name", s.optString("entity_id")));
                n++;
            }
            result.setTextColor(Color.rgb(105, 240, 174));
            result.setText("✓ Connected to " + ha.base() + "\n" + n + " Music Assistant speaker"
                    + (n == 1 ? "" : "s") + names);
        });
    }

    private TextView label(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private EditText field(String value, String hint, boolean secret) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | (secret
                ? InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_TEXT_VARIATION_URI));
        e.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
