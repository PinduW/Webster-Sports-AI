package com.pindu.sports;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

public class MainActivity extends Activity {
    private final String[] sports = {"football","basketball","volleyball","golf","cricket","tennis"};
    private String selectedSport = "football";
    private EditText serviceUrl;
    private LinearLayout results;
    private TextView status;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("pindu", MODE_PRIVATE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(22, 24, 22, 18);
        root.setBackgroundColor(Color.rgb(9, 18, 35));

        TextView title = new TextView(this);
        title.setText("PINDU SPORTS AI");
        title.setTextColor(Color.WHITE);
        title.setTextSize(25);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Daily match scanner • Zambia time");
        sub.setTextColor(Color.LTGRAY);
        sub.setTextSize(13);
        root.addView(sub);

        serviceUrl = new EditText(this);
        serviceUrl.setSingleLine(true);
        serviceUrl.setTextColor(Color.WHITE);
        serviceUrl.setHintTextColor(Color.LTGRAY);
        serviceUrl.setHint("Paste your HTTPS data-service URL");
        serviceUrl.setText(prefs.getString("serviceUrl", ""));
        root.addView(serviceUrl);

        LinearLayout actions = new LinearLayout(this);
        Button save = new Button(this); save.setText("SAVE & REFRESH");
        save.setOnClickListener(v -> {
            String base = serviceUrl.getText().toString().trim().replaceAll("/+$", "");
            prefs.edit().putString("serviceUrl", base).apply();
            loadMatches();
        });
        actions.addView(save, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(actions);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        LinearLayout chips = new LinearLayout(this);
        for (String sport : sports) {
            Button b = new Button(this);
            b.setText(sport.toUpperCase());
            b.setTextSize(10);
            b.setOnClickListener(v -> { selectedSport = sport; loadMatches(); });
            chips.addView(b);
        }
        hsv.addView(chips);
        root.addView(hsv);

        status = new TextView(this);
        status.setTextColor(Color.rgb(255, 210, 90));
        status.setPadding(0, 12, 0, 12);
        status.setText("Add your deployed data-service URL, then refresh.");
        root.addView(status);

        ScrollView scroll = new ScrollView(this);
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(results);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView disclaimer = new TextView(this);
        disclaimer.setTextColor(Color.LTGRAY);
        disclaimer.setTextSize(11);
        disclaimer.setText("Analysis only • No bet placement • No guaranteed wins. Provider odds are not necessarily betPawa odds. Data: Live2Sport.");
        root.addView(disclaimer);

        setContentView(root);
    }

    private void loadMatches() {
        String base = serviceUrl.getText().toString().trim().replaceAll("/+$", "");
        if (base.isEmpty() || base.contains("YOUR-BACKEND")) {
            status.setText("First deploy the included data service and paste its URL above.");
            return;
        }
        status.setText("Loading " + selectedSport + " fixtures…");
        results.removeAllViews();
        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(base + "/api/matches?sport=" + selectedSport + "&status=all&limit=100");
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(15000); conn.setReadTimeout(20000);
                conn.setRequestMethod("GET");
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder(); String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
                JSONObject data = new JSONObject(sb.toString());
                JSONArray matches = data.optJSONArray("matches");
                runOnUiThread(() -> renderMatches(matches, data.optString("updatedAtUtc"), data.optInt("count")));
            } catch (Exception e) {
                runOnUiThread(() -> status.setText("Could not load data. Check the service URL and internet connection."));
            } finally { if (conn != null) conn.disconnect(); }
        });
    }

    private void renderMatches(JSONArray matches, String updated, int count) {
        results.removeAllViews();
        status.setText(count + " events returned • feed refresh " + updated);
        if (matches == null || matches.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No fixtures returned for this sport/date. This is not a recommendation to bet.");
            empty.setTextColor(Color.WHITE); empty.setPadding(8, 20, 8, 20);
            results.addView(empty); return;
        }
        for (int i = 0; i < matches.length(); i++) {
            JSONObject m = matches.optJSONObject(i);
            if (m == null) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(16, 14, 16, 14);
            card.setBackgroundColor(Color.rgb(23, 36, 58));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.setMargins(0, 0, 0, 12);
            TextView league = text(m.optString("league"), 12, Color.LTGRAY, false);
            TextView teams = text(m.optString("home") + "  vs  " + m.optString("away"), 17, Color.WHITE, true);
            TextView meta = text("Status: " + m.optString("status") + "  •  Kickoff Zambia: " + formatZambia(m.optString("kickoffUtc")), 11, Color.LTGRAY, false);
            card.addView(league); card.addView(teams); card.addView(meta);
            JSONObject odds = m.optJSONObject("odds");
            if (odds != null) {
                card.addView(text("Provider consensus odds: " + val(odds,"home") + " / " + val(odds,"draw") + " / " + val(odds,"away"), 12, Color.rgb(130,220,180), false));
                card.addView(text("Not verified betPawa prices", 10, Color.LTGRAY, false));
            } else card.addView(text("Odds unavailable — no price displayed", 11, Color.LTGRAY, false));
            JSONObject forecast = m.optJSONObject("providerForecast");
            if (forecast != null) {
                String p = forecast.isNull("probabilityPct") ? "not supplied" : forecast.optString("probabilityPct") + "%";
                card.addView(text("Provider forecast: " + forecast.optString("pick","not supplied") + " • " + p, 12, Color.rgb(255,210,90), false));
            } else card.addView(text("No provider forecast supplied", 11, Color.LTGRAY, false));
            results.addView(card, cp);
        }
    }
    private String val(JSONObject o, String k) { return o.isNull(k) ? "—" : o.optString(k); }
    private String formatZambia(String raw) {
        if (raw == null || raw.isEmpty() || raw.equals("null")) return "time unavailable";
        try {
            SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssX");
            input.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = input.parse(raw);
            SimpleDateFormat output = new SimpleDateFormat("dd MMM, HH:mm");
            output.setTimeZone(TimeZone.getTimeZone("Africa/Lusaka"));
            return output.format(d) + " CAT";
        } catch (Exception e) { return raw; }
    }
    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        t.setPadding(0, 3, 0, 5); return t;
    }
    @Override protected void onDestroy() { super.onDestroy(); executor.shutdownNow(); }
}
