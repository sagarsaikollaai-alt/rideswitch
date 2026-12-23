package app.rideswitch.trial;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Opens each service's own website side by side. It never reads, changes or fills in those pages. */
public class MainActivity extends Activity {
    static final int GREEN = 0xFF0B5D3B, INK = 0xFF17211C, SOFT = 0xFFEAF2ED, RED = 0xFFB3261E;
    final Handler main = new Handler(Looper.getMainLooper());
    final Wait wait = new Wait();
    SharedPreferences prefs;
    LinearLayout trip, ride;
    EditText from, to;
    TextView status, count, site, waiting;
    Button find, asked, swap;
    final Button[] tab = new Button[2];
    final WebView[] web = new WebView[2];
    ProgressBar bar;
    Links.Place a, b, here;
    int shown = 0, search = 0;
    AlertDialog ask;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(null);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        root.addView(trip = tripScreen()); root.addView(ride = rideScreen());
        setContentView(root);
        showTrip();
    }

    // ---- Trip screen

    LinearLayout tripScreen() {
        LinearLayout box = column(); box.setBackgroundColor(Color.WHITE);
        ScrollView scroll = new ScrollView(this); LinearLayout in = column(); in.setPadding(dp(22), dp(26), dp(22), dp(26)); scroll.addView(in);
        box.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        in.addView(text("RideSwitch", 34, GREEN, true));
        in.addView(gap(text("No captain on one app? Move to the next.", 17, INK, false), 4, 22));
        in.addView(text("Pickup", 15, INK, true)); in.addView(from = field("Leave empty to use where you are now"));
        in.addView(gap(text("Drop", 15, INK, true), 16, 0)); in.addView(to = field("Area, street or landmark, and city"));
        to.setText(prefs.getString("to", ""));
        in.addView(gap(find = button("See Uber and Ola", true), 22, 0));
        find.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { begin(); } });
        in.addView(gap(status = text("", 16, RED, false), 12, 0));
        in.addView(gap(count = text("", 16, INK, true), 26, 6));
        in.addView(click(button("Show test results", false), new Runnable() { public void run() { results(); } }));
        in.addView(gap(click(button("Sign out of Uber and Ola here", false), new Runnable() { public void run() { signOut(); } }), 8, 0));
        in.addView(gap(text("Test version. Not made by or connected with Uber or Ola. You sign in, book and pay on their own web pages. This app does not read those pages or keep your trips.\n\nYour phone's address search, usually run by Google, turns the places you type into map points.", 14, 0xFF55605A, false), 24, 0));
        return box;
    }

    void begin() {
        final String f = from.getText().toString().trim(), t = to.getText().toString().trim();
        if (t.isEmpty()) { say("Enter where you want to go."); return; }
        hideKeys(); say("");
        if (f.isEmpty() && !allowed()) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
            return;
        }
        final int id = ++search; busy(true);
        if (f.isEmpty()) locate(id, t); else lookup(id, f, new Found() { public void place(final Links.Place p) { a = p; lookupDrop(id, t); } });
    }
    void lookupDrop(int id, final String t) {
        busy(true);
        lookup(id, t, new Found() { public void place(Links.Place p) { b = p; prefs.edit().putString("to", t).apply(); busy(false); openRide(); } });
    }

    interface Found { void place(Links.Place p); }

    void lookup(final int id, final String words, final Found done) {
        if (!Geocoder.isPresent()) { fail(id, "This phone has no address search, so the test version cannot find places."); return; }
        final Links.Place near = here;
        new Thread(new Runnable() { public void run() {
            List<Address> l = null;
            try {
                Geocoder g = new Geocoder(MainActivity.this, new Locale("en", "IN"));
                l = near != null ? g.getFromLocationName(words, 4, near.lat - 1, near.lng - 1, near.lat + 1, near.lng + 1) : g.getFromLocationName(words, 4, 6.5, 68, 35.7, 97.5);
            } catch (Exception e) { /* reported below */ }
            final List<Address> got = l;
            main.post(new Runnable() { public void run() {
                if (id != search || gone()) return;
                if (got == null) { fail(id, "Could not search for places. Check your internet and try again."); return; }
                if (got.isEmpty()) { fail(id, "Could not find \"" + words + "\". Add the area and city."); return; }
                choose(id, words, got, done);
            } });
        } }).start();
    }
    // The passenger always confirms the place: many areas share a name.
    void choose(final int id, String words, final List<Address> got, final Found done) {
        busy(false);
        final String[] names = new String[got.size()];
        for (int i = 0; i < names.length; i++) { String s = got.get(i).getAddressLine(0); names[i] = s != null ? s : words; }
        new AlertDialog.Builder(this).setTitle("Which \"" + words + "\"?").setItems(names, new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) {
            if (id == search) done.place(new Links.Place(names[i], got.get(i).getLatitude(), got.get(i).getLongitude()));
        } }).setNegativeButton("None of these", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) { say("Add more detail, such as a landmark and the city."); } }).show();
    }

    boolean allowed() { return checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED; }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code != 1) return;
        if (allowed()) begin(); else say("Location is off for this app. Type your pickup place instead.");
    }
    void locate(final int id, final String t) {
        final LocationManager m = (LocationManager) getSystemService(LOCATION_SERVICE);
        final boolean[] over = {false};
        final LocationListener[] me = new LocationListener[1];
        me[0] = new LocationListener() {
            public void onLocationChanged(Location l) {
                if (over[0]) return; over[0] = true; m.removeUpdates(me[0]);
                if (id != search || gone()) return;
                a = here = new Links.Place("My location", l.getLatitude(), l.getLongitude()); lookupDrop(id, t);
            }
            public void onStatusChanged(String p, int s, Bundle x) {}
            public void onProviderEnabled(String p) {}
            public void onProviderDisabled(String p) {}
        };
        Location last = null; boolean any = false;
        for (String p : m.getProviders(true)) try {
            Location l = m.getLastKnownLocation(p);
            if (l != null && (last == null || l.getElapsedRealtimeNanos() > last.getElapsedRealtimeNanos())) last = l;
            if (!"passive".equals(p)) { m.requestLocationUpdates(p, 0, 0, me[0], Looper.getMainLooper()); any = true; }
        } catch (SecurityException | IllegalArgumentException e) { /* this source is not available */ }
        if (last != null && SystemClock.elapsedRealtimeNanos() - last.getElapsedRealtimeNanos() < 60000000000L && last.getAccuracy() <= 100) { me[0].onLocationChanged(last); return; }
        main.postDelayed(new Runnable() { public void run() {
            if (over[0]) return; over[0] = true; m.removeUpdates(me[0]); fail(id, "Could not find your location. Turn on location, or type your pickup place.");
        } }, any ? 15000 : 0);
    }

    // ---- Ride screen

    LinearLayout rideScreen() {
        LinearLayout box = column(); box.setBackgroundColor(Color.WHITE);
        LinearLayout top = row(); top.setBackgroundColor(GREEN); top.setPadding(dp(8), dp(6), dp(8), 0);
        for (int i = 0; i < 2; i++) {
            final int n = i; tab[i] = new Button(this); tab[i].setText(Links.NAME[i]); tab[i].setAllCaps(false); tab[i].setTextSize(18); tab[i].setStateListAnimator(null);
            tab[i].setOnClickListener(new View.OnClickListener() { public void onClick(View v) { show(n); } });
            top.addView(tab[i], new LinearLayout.LayoutParams(0, dp(50), 1));
        }
        Button more = new Button(this); more.setText("Menu"); more.setAllCaps(false); more.setTextSize(16); more.setTextColor(Color.WHITE); more.setBackgroundColor(Color.TRANSPARENT);
        more.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { menu(); } });
        top.addView(more, new LinearLayout.LayoutParams(dp(84), dp(50))); box.addView(top);
        site = text("", 14, INK, false); site.setSingleLine(); site.setPadding(dp(14), dp(7), dp(14), dp(7)); site.setBackgroundColor(SOFT); box.addView(site);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); box.addView(bar, new LinearLayout.LayoutParams(-1, dp(3)));
        FrameLayout pages = new FrameLayout(this); for (int i = 0; i < 2; i++) pages.addView(web[i] = page(i));
        box.addView(pages, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout foot = column(); foot.setPadding(dp(12), dp(8), dp(12), dp(10)); foot.setBackgroundColor(SOFT);
        waiting = text("", 16, INK, true); waiting.setGravity(Gravity.CENTER); foot.addView(waiting);
        LinearLayout r = row(); LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -2, 1), half2 = new LinearLayout.LayoutParams(0, -2, 1); half2.leftMargin = dp(8);
        asked = button("", false); swap = button("", true); r.addView(asked, half); r.addView(swap, half2); foot.addView(gap(r, 6, 0)); box.addView(foot);
        asked.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (wait.active()) accepted(); else requested(); } });
        swap.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (wait.active()) confirmSwitch(); else show(1 - shown); } });
        return box;
    }

    WebView page(final int n) {
        final WebView w = new WebView(this); WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setGeolocationEnabled(true);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest q) {
                String u = q.getUrl().toString(); int r = Links.route(u);
                if (r == Links.STAY) return false;
                if (r == Links.OUTSIDE && q.isForMainFrame() && q.hasGesture()) outside(u);
                return true;
            }
            @Override public void onPageStarted(WebView v, String u, Bitmap i) { if (n == shown) address(); }
            @Override public void doUpdateVisitedHistory(WebView v, String u, boolean r) { if (n == shown) address(); }
            @Override public void onReceivedError(WebView v, WebResourceRequest q, WebResourceError e) {
                if (q.isForMainFrame() && n == shown) toast(Links.NAME[n] + " did not load. Check your internet, then use Menu, Reload.");
            }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { recreate(); return true; }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) { if (n == shown) { bar.setProgress(p); bar.setVisibility(p < 100 ? View.VISIBLE : View.INVISIBLE); } }
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback c) { c.invoke(origin, Links.mayLocate(origin) && allowed(), false); }
        });
        return w;
    }

    void openRide() {
        wait.stop(); trip.setVisibility(View.GONE); ride.setVisibility(View.VISIBLE);
        for (int i = 0; i < 2; i++) { web[i].onResume(); web[i].loadUrl(Links.trip(i, a, b)); }
        show(0);
    }
    void show(int n) {
        shown = n;
        for (int i = 0; i < 2; i++) {
            web[i].setVisibility(i == n ? View.VISIBLE : View.INVISIBLE);
            tab[i].setBackgroundColor(i == n ? Color.WHITE : GREEN); tab[i].setTextColor(i == n ? GREEN : Color.WHITE); tab[i].setSelected(i == n);
        }
        bar.setVisibility(web[n].getProgress() < 100 ? View.VISIBLE : View.INVISIBLE); address(); foot();
    }
    void address() {
        String u = web[shown].getUrl(), h = u == null ? null : Uri.parse(u).getHost();
        site.setText(h == null ? "Opening " + Links.NAME[shown] : "Web page: " + h);
    }
    void foot() {
        if (wait.active()) {
            waiting.setText("Waiting on " + Links.NAME[wait.on] + "  " + Wait.clock(wait.seconds(now())));
            waiting.setVisibility(View.VISIBLE); asked.setText("Captain accepted"); swap.setText("Switch to " + Links.NAME[1 - wait.on]);
        } else {
            waiting.setVisibility(View.GONE); asked.setText("I requested a ride"); swap.setText("Look at " + Links.NAME[1 - shown]);
        }
    }

    void requested() { wait.start(shown, now()); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); foot(); tick(); }
    final Runnable ticker = new Runnable() { public void run() { tick(); } };
    void tick() {
        main.removeCallbacks(ticker); if (!wait.active() || gone()) return;
        foot();
        if (wait.due(now()) && (ask == null || !ask.isShowing())) { buzz(); noCaptain(); }
        main.postDelayed(ticker, 1000);
    }
    void noCaptain() {
        final String x = Links.NAME[wait.on], y = Links.NAME[1 - wait.on];
        ask = new AlertDialog.Builder(this).setTitle("No captain on " + x + " yet?").setMessage("To try " + y + ", cancel your " + x + " request first. Otherwise two captains could come, and you may be charged.")
            .setPositiveButton("Go and cancel", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) { wait.keep(now()); show(wait.on); toast("Cancel on " + x + ", then press Switch to " + y + "."); } })
            .setNegativeButton("Captain accepted", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) { accepted(); } })
            .setNeutralButton("Keep waiting", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) { wait.keep(now()); } })
            .setOnCancelListener(new DialogInterface.OnCancelListener() { public void onCancel(DialogInterface d) { wait.keep(now()); } }).show();
    }
    void confirmSwitch() {
        final int x = wait.on;
        ask = new AlertDialog.Builder(this).setTitle("Is your " + Links.NAME[x] + " request cancelled?").setMessage("Only switch once " + Links.NAME[x] + " shows that it is cancelled.")
            .setPositiveButton("Yes, open " + Links.NAME[1 - x], new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) { if (!wait.active()) return; log("no captain, switched"); end(); show(1 - x); } })
            .setNegativeButton("Not yet", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) { wait.keep(now()); show(x); } })
            .setOnCancelListener(new DialogInterface.OnCancelListener() { public void onCancel(DialogInterface d) { wait.keep(now()); } }).show();
    }
    void accepted() { if (!wait.active()) return; log("captain accepted"); end(); foot(); toast("Saved to your test results. Stay on this page to see your ride."); }
    void end() { wait.stop(); main.removeCallbacks(ticker); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }

    void menu() {
        final String[] items = {"Reload this page", "Copy drop address", "Open in browser instead", "New trip"};
        new AlertDialog.Builder(this).setItems(items, new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) {
            if (i == 0) { if (web[shown].getUrl() == null) web[shown].loadUrl(Links.trip(shown, a, b)); else web[shown].reload(); }
            else if (i == 1) copy(b.name, "Drop address copied. Paste it if the page did not fill it in.");
            else if (i == 2) outside(Links.trip(shown, a, b));
            else leave();
        } }).show();
    }
    void leave() {
        if (!wait.active()) { showTrip(); return; }
        new AlertDialog.Builder(this).setTitle("You are waiting on " + Links.NAME[wait.on]).setMessage("Leaving does not cancel your request. Cancel it on the " + Links.NAME[wait.on] + " page first.")
            .setPositiveButton("Stay", null).setNegativeButton("Leave anyway", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) { if (wait.active()) log("left while waiting"); end(); showTrip(); } }).show();
    }
    void showTrip() {
        ride.setVisibility(View.GONE); trip.setVisibility(View.VISIBLE); busy(false);
        for (WebView w : web) { w.stopLoading(); w.onPause(); }
        int n = lines().length; count.setText(n == 0 ? "Test results: none yet. Aim for 10 rides." : "Test results: " + n + " saved. Aim for 10 rides.");
    }
    @Override public void onBackPressed() {
        if (ride.getVisibility() != View.VISIBLE) super.onBackPressed(); else if (web[shown].canGoBack()) web[shown].goBack(); else leave();
    }

    // ---- Test results: kept on this phone only, with no places in them

    void log(String what) {
        String l = new SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(new Date()) + " | " + Links.NAME[wait.on] + " | " + what + " | " + Wait.clock(wait.seconds(now()));
        String old = prefs.getString("log", ""); prefs.edit().putString("log", old.isEmpty() ? l : old + "\n" + l).apply();
    }
    String[] lines() { String s = prefs.getString("log", ""); return s.isEmpty() ? new String[0] : s.split("\n"); }
    void results() {
        final String s = prefs.getString("log", "");
        AlertDialog.Builder d = new AlertDialog.Builder(this).setTitle("Test results").setMessage(s.isEmpty() ? "Nothing yet. After you request a ride on Uber or Ola, press \"I requested a ride\"." : s).setNegativeButton("Close", null);
        if (!s.isEmpty()) d.setPositiveButton("Copy", new DialogInterface.OnClickListener() { public void onClick(DialogInterface x, int i) { copy(s, "Copied."); } });
        d.show();
    }
    void signOut() {
        new AlertDialog.Builder(this).setTitle("Sign out here?").setMessage("This removes your Uber and Ola sign-in from this app only. It does not cancel a ride.").setNegativeButton("Keep", null)
            .setPositiveButton("Sign out", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int i) {
                CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush(); WebStorage.getInstance().deleteAllData();
                for (WebView w : web) { w.loadUrl("about:blank"); w.clearCache(true); w.clearHistory(); } toast("Signed out in this app.");
            } }).show();
    }

    // ---- Lifecycle

    @Override protected void onResume() { super.onResume(); if (ride.getVisibility() == View.VISIBLE) for (WebView w : web) w.onResume(); tick(); }
    @Override protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); }
    @Override protected void onDestroy() { main.removeCallbacksAndMessages(null); search++; for (WebView w : web) { ((ViewGroup) w.getParent()).removeView(w); w.destroy(); } super.onDestroy(); }

    // ---- Small helpers

    long now() { return SystemClock.elapsedRealtime(); }
    boolean gone() { return isFinishing() || isDestroyed(); }
    void say(String s) { status.setText(s); }
    void fail(int id, String s) { if (id == search && !gone()) { busy(false); say(s); } }
    void busy(boolean on) { find.setEnabled(!on); find.setText(on ? "Finding the places..." : "See Uber and Ola"); }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    void copy(String s, String done) { ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("RideSwitch", s)); toast(done); }
    void outside(String u) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (ActivityNotFoundException e) { toast("No app on this phone can open that."); } }
    void hideKeys() { ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(to.getWindowToken(), 0); }
    void buzz() { Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE); if (v != null) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 400, 200, 400}, -1)); }
    int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    LinearLayout row() { return new LinearLayout(this); }
    TextView text(String s, int size, int color, boolean bold) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(Typeface.DEFAULT_BOLD); return t; }
    EditText field(String hint) { EditText e = new EditText(this); e.setHint(hint); e.setTextSize(18); e.setSingleLine(); e.setMinHeight(dp(52)); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS); return e; }
    Button button(String s, boolean strong) {
        Button x = new Button(this); x.setText(s); x.setAllCaps(false); x.setTextSize(16); x.setMinHeight(dp(52)); x.setStateListAnimator(null); x.setTextColor(strong ? Color.WHITE : GREEN);
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(8)); g.setColor(strong ? GREEN : Color.WHITE); g.setStroke(dp(2), GREEN); x.setBackground(g); return x;
    }
    Button click(Button x, final Runnable r) { x.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { r.run(); } }); return x; }
    <T extends View> T gap(T v, int top, int bottom) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(top); p.bottomMargin = dp(bottom); v.setLayoutParams(p); return v; }
}
