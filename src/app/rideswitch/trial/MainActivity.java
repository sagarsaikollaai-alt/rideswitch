package app.rideswitch.trial;

import android.Manifest;
import android.app.Dialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Opens each service's own website side by side. It never reads, changes or fills in those pages. */
public class MainActivity extends Look {
    static final int HOME = 0, CHOOSE = 1, BOOK = 2, WAITING = 3, SWITCH = 4, RIDES = 5;
    static final int[] BACK = {PEARL, PEARL, PLUM, PLUM, LILAC, PEARL};
    final Handler main = new Handler(Looper.getMainLooper());
    final Wait wait = new Wait();
    SharedPreferences prefs;
    final FrameLayout[] place = new FrameLayout[6];
    FrameLayout root;
    LinearLayout find, foot, cards, nav;
    EditText from, to;
    TextView status, site, clock, nextAsk, footClock, late;
    Dial dial;
    final TextView[] tab = new TextView[2];
    final WebView[] web = new WebView[2];
    ProgressBar bar;
    Links.Place a, b, here;
    final boolean[] failed = new boolean[2]; LinearLayout miss; TextView missed;
    int screen = HOME, shown = 0, search = 0, found = -1;
    boolean rebook, keys, cancelling;
    Dialog ask;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(null);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        root = new FrameLayout(this); root.setFitsSystemWindows(true);
        for (int i = 0; i < 6; i++) { place[i] = new FrameLayout(this); place[i].setBackgroundColor(BACK[i]); place[i].setClickable(true); place[i].setVisibility(View.GONE); root.addView(place[i], new FrameLayout.LayoutParams(-1, -1)); }
        nav = row(); nav.setPadding(dp(4), dp(4), dp(4), dp(4)); nav.setBackground(shape(INK, 36)); nav.setElevation(dp(10));
        FrameLayout.LayoutParams np = in(-1, 72, Gravity.BOTTOM); np.setMargins(dp(28), 0, dp(28), dp(14)); root.addView(nav, np);
        home(); book(); setContentView(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() { public void onGlobalLayout() {
            Rect r = new Rect(); root.getWindowVisibleDisplayFrame(r); boolean k = root.getRootView().getHeight() - r.bottom > dp(150); if (k != keys) { keys = k; bars(); }
        } });
        go(HOME);
    }

    // ---- Moving between screens

    static boolean live(int s) { return s == CHOOSE || s == BOOK || s == WAITING || s == SWITCH; }
    void go(int s) {
        boolean was = live(screen); screen = s;
        if (s == HOME) fillCards(); else if (s == CHOOSE) choose(); else if (s == WAITING) waiting(); else if (s == SWITCH) switching(); else if (s == RIDES) rides();
        for (int i = 0; i < 6; i++) {
            // The web page stays alive underneath while the waiting and switch screens cover it.
            boolean on = i == s || i == BOOK && (s == WAITING || s == SWITCH);
            if (on && i == s && place[i].getVisibility() != View.VISIBLE) { place[i].setAlpha(0); place[i].animate().alpha(1).setDuration(200); }
            place[i].setVisibility(on ? View.VISIBLE : View.GONE); place[i].setImportantForAccessibility(i == s ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        if (live(s) && !was) for (WebView w : web) w.onResume(); else if (!live(s)) for (WebView w : web) w.onPause();
        if (s != BOOK) hideKeys(); bars();
    }
    void bars() {
        boolean tabs = screen == HOME || screen == CHOOSE || screen == RIDES; nav.setVisibility(tabs && !keys ? View.VISIBLE : View.GONE); foot.setVisibility(keys ? View.GONE : View.VISIBLE);
        nav.removeAllViews(); tabTo(R.drawable.ic_home, "Home", HOME); space(nav); tabTo(R.drawable.ic_swap, "Find a ride", CHOOSE); space(nav); tabTo(R.drawable.ic_bars, "My rides", RIDES);
        int c = BACK[screen], n = screen == WAITING ? PEARL : screen == BOOK ? INK : c; root.setBackgroundColor(c); Window w = getWindow(); w.setStatusBarColor(c); w.setNavigationBarColor(n);
        w.getDecorView().setSystemUiVisibility((c == PLUM ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR) | (n == INK ? 0 : View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
    }
    void tabTo(int icon, String label, final int s) {
        ImageView v = icon(icon, s == screen ? INK : WHITE, 64); v.setBackground(pressable(s == screen ? WHITE : INK, 32)); v.setContentDescription(label); v.setSelected(s == screen);
        nav.addView(tap(v, new Runnable() { public void run() { if (s == screen) return; if (s == CHOOSE && b == null) { if (screen != HOME) go(HOME); say("Enter a trip first."); } else go(s); } }), at(64, 64, 0, 0, 0));
    }
    Runnable to(final int s) { return new Runnable() { public void run() { go(s); } }; }
    @Override public void onBackPressed() {
        if (screen == HOME) super.onBackPressed(); else if (screen == BOOK && web[shown].canGoBack()) web[shown].goBack(); else back();
    }
    void back() {
        if (screen == WAITING) go(BOOK); else if (screen == SWITCH) { cancelling = false; wait.keep(now()); go(WAITING); } else if (screen == BOOK) { cancelling = false; go(wait.active() ? WAITING : CHOOSE); } else go(HOME);
    }
    final Runnable goBack = new Runnable() { public void run() { back(); } };

    // ---- Home

    void home() {
        LinearLayout l = scrolling(place[HOME], 104); String day = new SimpleDateFormat("EEEE d MMM", Locale.ENGLISH).format(new Date()); int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        l.addView(head(badge(R.drawable.ic_swap, INK, WHITE, 48), h < 12 ? "Good morning" : h < 17 ? "Good afternoon" : "Good evening", day, round(R.drawable.ic_pin, "Start from where I am", WHITE, INK, new Runnable() { public void run() { from.setText(""); say("Pickup will be where you are now."); } }), INK));
        FrameLayout hero = new FrameLayout(this); hero.setClipChildren(false); LinearLayout c = card(PLUM, 34, 24, 19); boolean s = compact(); c.addView(heading(s ? "Where to?" : "Where\nto?", s ? 32 : 42, WHITE)); space(c); TextView say = text("No captain on one app?\nMove to the next.", 16, 0xFFDED6EE, false); if (s) { say.setTextSize(14); say.setText("No captain?\nMove to the next app."); } c.addView(say, under(s ? 4 : 10));
        FrameLayout.LayoutParams hp = in(-1, s ? 112 : 184, Gravity.BOTTOM); hero.addView(c, hp); if (s) c.setPadding(dp(22), dp(14), dp(22), dp(14)); int w = s ? 124 : Math.min(200, (wide() - 40) * 53 / 100); hero.addView(auto(false), in(w, w * 88 / 100, Gravity.END | Gravity.TOP)); l.addView(hero, at(-1, s ? 122 : 206, 0, 0, s ? 4 : 6));
        LinearLayout f = card(WHITE, 30, 20, 5); f.addView(field("Pickup", LILAC, 7, from = entry("Where I am now")), under(0)); View line = new View(this); line.setBackgroundColor(0xFFEAE7EF); f.addView(line, at(-1, 1, 0, 0, 0)); f.addView(field("Drop", GOLD, 4, to = entry("Area or landmark, and city")), under(0)); l.addView(f, under(12));
        to.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO); to.setOnEditorActionListener(new TextView.OnEditorActionListener() { public boolean onEditorAction(TextView v, int i, KeyEvent e) { if (find.isEnabled()) begin(); return true; } });
        l.addView(find = action("Find my ride", R.drawable.ic_arrow, INK, WHITE, new Runnable() { public void run() { begin(); } }), under(10));
        status = text("", 16, INK, true); status.setPadding(dp(20), dp(12), dp(20), dp(12)); status.setBackground(shape(GOLD, 24)); status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); l.addView(status, under(10)); say("");
        l.addView(cards = column(), under(12)); TextView t = text("Test version. Not made by or connected with Uber or Ola.", 13, QUIET, false); t.setGravity(Gravity.CENTER); l.addView(t, under(14));
    }
    int tall() { return (int) (getResources().getDisplayMetrics().heightPixels / getResources().getDisplayMetrics().density); }
    /** Many low-cost phones are about 640 units tall. They get the same screens with less decoration, so the buttons fit without scrolling. */
    boolean compact() { return tall() < 700; }
    int wide() { return (int) (getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density); }
    void fillCards() {
        cards.removeAllViews(); String last = prefs.getString("tripTo", ""); String[] log = lines();
        if (last.isEmpty()) {
            LinearLayout c = card(LILAC, 30, 20, 18); c.addView(pill("How it works", FROST), at(-2, -2, 0, 0, 0)); c.addView(text("See both prices. Book one.\nNobody coming? Switch.", 20, INK, true), under(14)); cards.addView(c, under(0)); return;
        }
        LinearLayout r = row(); r.setGravity(Gravity.FILL_VERTICAL); String[] e = log.length == 0 ? null : log[log.length - 1].split(" \\| ");
        r.addView(tile(LILAC, pill("Go again", FROST), area(last), "From " + area(prefs.getString("tripFrom", "")), new Runnable() { public void run() { again(); } }), at(0, -1, 1, 0, 0));
        r.addView(tile(WHITE, pill("Last ride", GOLD), e == null ? "None yet" : e[2].contains("switched") ? "Switched" : e[2].contains("accepted") ? e[1] : "Left", e == null ? "Your rides show here" : e[2].contains("switched") ? e[1] + " to " + other(e[1]) : "Waited " + e[3], to(RIDES)), at(0, -1, 1, 12, 0)); cards.addView(r, under(0));
    }
    LinearLayout tile(int color, TextView pill, String a, String b, Runnable r) {
        LinearLayout c = card(color, 30, 18, 18); c.setBackground(pressable(color, 30)); c.setMinimumHeight(dp(128)); c.addView(pill, at(-2, -2, 0, 0, 0)); space(c); TextView x = text(a, 23, INK, true), y = text(b, 15, INK, false);
        for (TextView t : new TextView[]{x, y}) { t.setMaxLines(1); t.setEllipsize(android.text.TextUtils.TruncateAt.END); } c.addView(x, under(12)); c.addView(y, under(2)); role(c); return tap(c, r);
    }
    static String area(String s) { int i = s.indexOf(','); return i > 0 ? s.substring(0, i) : s; }
    static String other(String name) { return Links.NAME[0].equals(name) ? Links.NAME[1] : Links.NAME[0]; }

    /** The last trip stays on this phone so it can be used again without choosing the places twice. */
    void remember() {
        prefs.edit().putString("tripFrom", a.name).putString("tripTo", b.name).putString("tripAt", a.lat + "," + a.lng + "," + b.lat + "," + b.lng).apply();
    }
    void again() {
        String[] p = prefs.getString("tripAt", "").split(","); if (p.length != 4 || !find.isEnabled()) return; say(""); String f = prefs.getString("tripFrom", "");
        a = new Links.Place(f, Double.parseDouble(p[0]), Double.parseDouble(p[1])); b = new Links.Place(prefs.getString("tripTo", ""), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
        if (!HERE.equals(f)) { search++; openRide(); return; }
        // That trip began where the passenger was then. Find where they are now.
        rebook = true; if (!allowed()) { requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1); return; }
        busy(true); locate(++search, "");
    }
    static final String HERE = "My location";

    void begin() {
        rebook = false; final String f = from.getText().toString().trim(), t = to.getText().toString().trim();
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
        lookup(id, t, new Found() { public void place(Links.Place p) { b = p; busy(false); openRide(); remember(); } });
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
        busy(false); final String[] names = new String[got.size() + 1];
        for (int i = 0; i < got.size(); i++) { String s = got.get(i).getAddressLine(0); names[i] = s != null ? s : words; } names[got.size()] = "None of these";
        ask = sheet("Which \"" + words + "\"?", null, names, -1, new Pick() { public void at(int i) {
            if (i == got.size()) say("Add more detail, such as a landmark and the city."); else if (id == search) done.place(new Links.Place(names[i], got.get(i).getLatitude(), got.get(i).getLongitude()));
        } }, null);
    }

    boolean allowed() { return checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED; }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code != 1) return;
        if (allowed()) { if (rebook) again(); else begin(); } else say("Location is off for this app. Type your pickup place instead.");
    }
    void locate(final int id, final String t) {
        final LocationManager m = (LocationManager) getSystemService(LOCATION_SERVICE);
        final boolean[] over = {false};
        final LocationListener[] me = new LocationListener[1];
        me[0] = new LocationListener() {
            public void onLocationChanged(Location l) {
                if (over[0]) return; over[0] = true; m.removeUpdates(me[0]);
                if (id != search || gone()) return;
                a = here = new Links.Place(HERE, l.getLatitude(), l.getLongitude()); if (rebook) { busy(false); openRide(); remember(); } else lookupDrop(id, t);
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

    // ---- Choose who to try first

    void choose() {
        FrameLayout p = place[CHOOSE]; p.removeAllViews(); LinearLayout l = scrolling(p, 104);
        l.addView(head(round(R.drawable.ic_back, "Back", WHITE, INK, goBack), area(a.name) + " to " + area(b.name), "Trip sent to both", round(R.drawable.ic_copy, "Copy drop address", WHITE, INK, copyDrop), INK));
        l.addView(heading(compact() ? "Who first?" : "Who do we\ntry first?", compact() ? 32 : 38, INK), under(compact() ? 12 : 18)); l.addView(text("See both prices, then book the one you like.", 16, INK, false), under(8));
        int first = prefs.getInt("first", -1); for (int i = 0; i < 2; i++) l.addView(service(i, first), under(i == 0 ? 14 : 10)); if (compact()) return;
        LinearLayout n = card(WHITE, 30, 20, 12); n.setOrientation(LinearLayout.HORIZONTAL); n.setGravity(Gravity.CENTER_VERTICAL); n.addView(text("One request at a time, so only one captain comes.", 16, INK, false), at(0, -2, 1, 0, 0)); n.addView(auto(false), at(84, 74, 0, 12, 0)); l.addView(n, under(12));
    }
    LinearLayout service(final int i, int first) {
        boolean s = compact(); LinearLayout c = card(i == 0 ? LILAC : GOLD, s ? 30 : 34, s ? 18 : 22, s ? 11 : 18); c.setBackground(pressable(i == 0 ? LILAC : GOLD, 34)); LinearLayout r = row(); r.addView(pill(first == i ? "Your pick last time" : first < 0 ? "Opens inside this app" : "Ready if " + Links.NAME[first] + " has no captain", FROST), at(-2, -2, 0, 0, 0)); space(r); r.addView(badge(R.drawable.ic_arrow, INK, WHITE, 46), at(46, 46, 0, 6, 0)); c.addView(r, under(0));
        c.addView(text(Links.NAME[i], s ? 30 : 42, INK, true), under(s ? 0 : 10)); c.addView(text("See the price and book on " + Links.NAME[i] + "'s page", 15, INK, false), under(2)); role(c);
        return tap(c, new Runnable() { public void run() { prefs.edit().putInt("first", i).apply(); show(i); go(BOOK); } });
    }
    final Runnable copyDrop = new Runnable() { public void run() { copy(b.name, "Drop address copied. Paste it if the page did not fill it in."); } };

    // ---- Book: the service's own page, with our controls around it

    void book() {
        LinearLayout l = column(); place[BOOK].addView(l, new FrameLayout.LayoutParams(-1, -1)); LinearLayout top = row(); top.setPadding(dp(16), dp(10), dp(16), dp(12));
        top.addView(round(R.drawable.ic_back, "Back", GLASS, WHITE, goBack), at(48, 48, 0, 0, 0)); LinearLayout t = row(); t.setPadding(dp(4), dp(4), dp(4), dp(4)); t.setBackground(shape(GLASS, 26));
        for (int i = 0; i < 2; i++) { final int n = i; tab[i] = small(Links.NAME[i], WHITE, INK, new Runnable() { public void run() { show(n); } }); tab[i].setMinHeight(0); t.addView(tab[i], at(0, -1, 1, 0, 0)); }
        top.addView(t, at(0, 52, 1, 10, 0)); top.addView(round(R.drawable.ic_more, "More", GLASS, WHITE, new Runnable() { public void run() { menu(); } }), at(48, 48, 0, 10, 0)); l.addView(top);
        LinearLayout w = column(); w.setBackground(top(WHITE, 30)); w.setClipToOutline(true); site = text("", 14, QUIET, false); site.setGravity(Gravity.CENTER); site.setSingleLine(); site.setPadding(dp(24), dp(10), dp(24), dp(7)); w.addView(site, under(0));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); bar.setProgressTintList(android.content.res.ColorStateList.valueOf(MAUVE)); w.addView(bar, at(-1, 3, 0, 0, 0));
        FrameLayout pages = new FrameLayout(this); for (int i = 0; i < 2; i++) pages.addView(web[i] = page(i));
        miss = column(); miss.setBackgroundColor(WHITE); miss.setGravity(Gravity.CENTER); miss.setPadding(dp(32), 0, dp(32), 0); miss.setClickable(true); miss.addView(auto(false), at(150, 132, 0, 0, 0)); missed = heading("", 25, INK); missed.setGravity(Gravity.CENTER); miss.addView(missed, under(14)); TextView why = text("Check your internet, then try again. This does not cancel a ride.", 16, INK, false); why.setGravity(Gravity.CENTER); miss.addView(why, under(8)); miss.addView(small("Try again", INK, WHITE, new Runnable() { public void run() { reload(); } }), at(180, -2, 0, 0, 18)); miss.setVisibility(View.GONE); pages.addView(miss, in(-1, -1, 0));
        w.addView(pages, at(-1, 0, 1, 0, 0)); l.addView(w, at(-1, 0, 1, 0, 0));
        foot = column(); foot.setBackgroundColor(INK); foot.setPadding(dp(14), dp(12), dp(14), dp(12)); l.addView(foot, under(0));
    }
    android.graphics.drawable.Drawable top(int color, int r) { android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(); g.setColor(color); float x = dp(r); g.setCornerRadii(new float[]{x, x, x, x, 0, 0, 0, 0}); return g; }

    WebView page(final int n) {
        final WebView w = new WebView(this); WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setGeolocationEnabled(true);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        w.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest q) {
                String u = q.getUrl().toString(); int r = Links.route(u);
                if (r == Links.STAY) return false;
                if (q.isForMainFrame() && q.hasGesture()) { if (r == Links.OUTSIDE) outside(u); else toast("That opens another app. Stay here and use the web page."); }
                return true;
            }
            @Override public void onPageStarted(WebView v, String u, Bitmap i) { failed[n] = false; missing(); if (n == shown) address(); }
            @Override public void doUpdateVisitedHistory(WebView v, String u, boolean r) { if (n == shown) address(); }
            @Override public void onReceivedError(WebView v, WebResourceRequest q, WebResourceError e) {
                if (q.isForMainFrame()) { failed[n] = true; missing(); }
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
        wait.stop(); found = -1; for (int i = 0; i < 2; i++) { web[i].onResume(); web[i].loadUrl(Links.trip(i, a, b)); } show(0); go(CHOOSE);
    }
    void show(int n) {
        shown = n;
        for (int i = 0; i < 2; i++) { web[i].setVisibility(i == n ? View.VISIBLE : View.INVISIBLE); tab[i].setBackground(pressable(i == n ? WHITE : 0, 22)); tab[i].setTextColor(i == n ? INK : WHITE); tab[i].setSelected(i == n); }
        bar.setVisibility(web[n].getProgress() < 100 ? View.VISIBLE : View.INVISIBLE); missing(); address(); foot();
    }
    void missing() { miss.setVisibility(failed[shown] ? View.VISIBLE : View.GONE); missed.setText(Links.NAME[shown] + " did not open"); }
    void reload() { failed[shown] = false; missing(); if (web[shown].getUrl() == null) web[shown].loadUrl(Links.trip(shown, a, b)); else web[shown].reload(); }
    void address() {
        String u = web[shown].getUrl(), h = u == null ? null : Uri.parse(u).getHost(); site.setText(h == null ? "Opening " + Links.NAME[shown] : h);
    }
    void foot() {
        foot.removeAllViews(); footClock = null;
        if (wait.active()) {
            footClock = text("", 16, WHITE, true); footClock.setGravity(Gravity.CENTER); foot.addView(footClock, under(0)); LinearLayout r = row();
            r.addView(small("Captain accepted", GOLD, INK, new Runnable() { public void run() { accepted(); } }), at(0, -2, 1, 0, 0)); r.addView(small("Switch to " + Links.NAME[1 - wait.on], WHITE, INK, to(SWITCH)), at(0, -2, 1, 8, 0)); foot.addView(r, under(10)); times();
        } else if (found >= 0) {
            LinearLayout r = row(); r.addView(text("Follow your captain on " + Links.NAME[found] + "'s page.", 16, WHITE, false), at(0, -2, 1, 8, 0)); r.addView(small("Ride done", GOLD, INK, new Runnable() { public void run() { found = -1; foot(); go(RIDES); } }), at(120, -2, 0, 10, 0)); foot.addView(r, under(0));
        } else {
            TextView t = text("Requested on " + Links.NAME[shown] + "? Tell me, I'll watch the clock.", 15, WHITE, false); t.setGravity(Gravity.CENTER); foot.addView(t, under(0)); foot.addView(action("I requested a ride", R.drawable.ic_arrow, GOLD, INK, new Runnable() { public void run() { requested(); } }), under(10));
        }
    }

    // ---- Waiting, and moving to the other service

    void waiting() {
        final String x = Links.NAME[wait.on]; FrameLayout p = place[WAITING]; p.removeAllViews(); LinearLayout l = scrolling(p, 0); l.setPadding(0, dp(14), 0, 0); boolean big = tall() > 740, tiny = compact();
        LinearLayout h = head(round(R.drawable.ic_back, "See " + x + "'s page", GLASS, WHITE, goBack), "Waiting on " + x, area(a.name) + " to " + area(b.name), round(R.drawable.ic_x, "Stop waiting", GLASS, WHITE, new Runnable() { public void run() { leave(); } }), WHITE); h.setPadding(dp(20), 0, dp(20), 0); l.addView(h, under(0));
        FrameLayout f = new FrameLayout(this); f.setMinimumHeight(dp(tiny ? 132 : 170)); dial = new Dial(this); FrameLayout.LayoutParams dp1 = in(Math.min(wide() - 40, big ? 340 : tiny ? 240 : 280), big ? 178 : tiny ? 130 : 150, Gravity.CENTER); f.addView(dial, dp1);
        LinearLayout c = column(); clock = text("0:00", big ? 72 : tiny ? 48 : 60, WHITE, false); clock.setGravity(Gravity.CENTER); clock.setLineSpacing(0, 1); clock.setIncludeFontPadding(false); nextAsk = text("", tiny ? 13 : 15, WHITE, false); nextAsk.setGravity(Gravity.CENTER); c.addView(clock, under(0)); c.addView(nextAsk, under(2)); FrameLayout.LayoutParams cp = in(-1, -2, Gravity.CENTER); cp.topMargin = dp(big ? 32 : 28); f.addView(c, cp); l.addView(f, at(-1, 0, 1, 0, 6));
        FrameLayout s = new FrameLayout(this); int w = big ? 196 : tiny ? 104 : 150, ah = w * 88 / 100; LinearLayout k = column(); k.setBackground(top(PEARL, 44)); k.setPadding(dp(20), dp(ah / 2 + 12), dp(20), dp(10)); FrameLayout.LayoutParams kp = in(-1, -2, Gravity.BOTTOM); kp.topMargin = dp(ah / 2); s.addView(k, kp); s.addView(auto(true), in(w, ah, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        TextView t = heading(tiny ? "Waiting for a captain" : x + " is looking\nfor your captain", big ? 28 : tiny ? 21 : 24, INK); t.setGravity(Gravity.CENTER); k.addView(t, under(0)); k.addView(action("Captain accepted", R.drawable.ic_check, INK, WHITE, new Runnable() { public void run() { accepted(); } }), under(tiny ? 10 : 16)); k.addView(action("Switch to " + Links.NAME[1 - wait.on], R.drawable.ic_swap, WHITE, INK, to(SWITCH)), under(10)); k.addView(small("See " + x + "'s page", 0, INK, goBack), under(4)); l.addView(s, under(0)); times();
    }
    void switching() {
        final int x = wait.on; final String n = Links.NAME[x], o = Links.NAME[1 - x]; FrameLayout p = place[SWITCH]; p.removeAllViews(); LinearLayout l = scrolling(p, 8); LinearLayout h = head(round(R.drawable.ic_back, "Back", FROST, INK, goBack), "", area(a.name) + " to " + area(b.name), round(R.drawable.ic_x, "Keep waiting", FROST, INK, goBack), INK); late = (TextView) h.getTag(); l.addView(h, under(0));
        l.addView(heading("No captain?\nTry " + o + ".", compact() ? 32 : 44, INK), under(compact() ? 10 : 16)); LinearLayout m = row(); m.setMinimumHeight(dp(110)); LinearLayout z = column(); int[] len = {56, 84, 36}, col = {WHITE, 0x99FFFFFF, FROST}; for (int i = 0; i < 3; i++) { View v = new View(this); v.setBackground(shape(col[i], 6)); z.addView(v, at(len[i], 11, 0, 0, i == 0 ? 0 : 11)); } m.addView(z, at(0, -2, 1, 0, 0)); m.addView(auto(false), at(200, -1, 0, 0, 0)); if (compact()) space(l); else l.addView(m, at(-1, 0, 1, 0, 6));
        l.addView(step("1", "Cancel on " + n, "So two captains don't come", true), under(8)); l.addView(step("2", "Book on " + o, "Your trip is already sent there", false), under(8));
        l.addView(action("Go and cancel on " + n, R.drawable.ic_arrow, INK, WHITE, new Runnable() { public void run() { wait.keep(now()); cancelling = true; show(x); go(BOOK); } }), under(18));
        l.addView(action("Cancelled, open " + o, R.drawable.ic_swap, WHITE, INK, new Runnable() { public void run() { if (!wait.active()) return; log("no captain, switched"); end(); show(1 - x); go(BOOK); } }), under(8));
        LinearLayout r = row(); r.addView(small("Keep waiting", 0, INK, goBack), at(0, -2, 1, 0, 0)); r.addView(small("Captain accepted", 0, INK, new Runnable() { public void run() { accepted(); } }), at(0, -2, 1, 0, 0)); l.addView(r, under(4)); times();
    }
    LinearLayout step(String n, String a, String b, boolean on) {
        LinearLayout r = row(); r.setPadding(dp(12), dp(11), dp(14), dp(11)); r.setBackground(shape(on ? WHITE : FROST, 28)); TextView t = text(n, 19, on ? WHITE : INK, true); t.setGravity(Gravity.CENTER); t.setBackground(shape(on ? INK : 0x1A1D1529, 23)); r.addView(t, at(46, 46, 0, 0, 0));
        LinearLayout c = column(); c.addView(text(a, 18, INK, true)); c.addView(text(b, 14, INK, false)); r.addView(c, at(0, -2, 1, 14, 0)); return r;
    }
    void times() {
        if (!wait.active()) return; int s = wait.seconds(now()), n = wait.askSecond(); String c = Wait.clock(s);
        if (footClock != null) footClock.setText((cancelling ? "Cancel on this page, then switch  " : "Waiting on " + Links.NAME[wait.on] + "  ") + c); if (clock != null) clock.setText(c); if (dial != null) dial.set(s / (float) n); if (late != null) late.setText(c + " on " + Links.NAME[wait.on]);
        String q = "I'll buzz you at " + Wait.clock(n); if (nextAsk != null && !q.contentEquals(nextAsk.getText())) nextAsk.setText(q);
    }

    void requested() { found = -1; cancelling = false; wait.start(shown, now()); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); foot(); go(WAITING); tick(); }
    final Runnable ticker = new Runnable() { public void run() { tick(); } };
    void tick() {
        main.removeCallbacks(ticker); if (!wait.active() || gone()) return;
        times(); if (wait.due(now()) && screen != SWITCH && (ask == null || !ask.isShowing())) { buzz(); go(SWITCH); }
        main.postDelayed(ticker, 1000);
    }
    void accepted() { if (!wait.active()) return; int n = wait.on; log("captain accepted"); end(); found = n; show(n); go(BOOK); }
    void end() { wait.stop(); main.removeCallbacks(ticker); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }

    void menu() {
        ask = sheet(Links.NAME[shown], null, new String[]{"Reload this page", "Copy drop address", "Open in browser instead", "New trip"}, -1, new Pick() { public void at(int i) {
            if (i == 0) reload(); else if (i == 1) copyDrop.run(); else if (i == 2) outside(Links.trip(shown, a, b)); else leave();
        } }, null);
    }
    void leave() {
        if (!wait.active()) { go(HOME); return; } final String n = Links.NAME[wait.on];
        ask = sheet("Stop waiting?", "This does not cancel your request. Cancel it on " + n + "'s page first.", new String[]{"Stay", "Leave anyway"}, 0, new Pick() { public void at(int i) { if (i == 1 && wait.active()) { log("left while waiting"); end(); foot(); go(HOME); } } }, null);
    }

    // ---- My rides: kept on this phone only, with no places in them

    void log(String what) {
        String l = new SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(new Date()) + " | " + Links.NAME[wait.on] + " | " + what + " | " + Wait.clock(wait.seconds(now()));
        String old = prefs.getString("log", ""); prefs.edit().putString("log", old.isEmpty() ? l : old + "\n" + l).apply();
    }
    String[] lines() { String s = prefs.getString("log", ""); return s.isEmpty() ? new String[0] : s.split("\n"); }
    void rides() {
        FrameLayout p = place[RIDES]; p.removeAllViews(); LinearLayout l = scrolling(p, 104); final String all = prefs.getString("log", ""); String[] log = lines(); int came = 0, moved = 0; for (String s : log) { if (s.contains("accepted")) came++; if (s.contains("switched")) moved++; }
        LinearLayout h = row(); h.addView(heading("My rides", 38, INK), at(0, -2, 1, 0, 0)); h.addView(round(R.drawable.ic_copy, "Copy my results", WHITE, INK, new Runnable() { public void run() { if (all.isEmpty()) toast("Nothing to copy yet."); else copy(all, "Results copied."); } }), at(48, 48, 0, 8, 0)); l.addView(h, under(0));
        LinearLayout c = card(PLUM, 34, 20, 20); LinearLayout r = row(); r.setGravity(Gravity.TOP); LinearLayout t = column(); t.addView(text("Wait times", 29, WHITE, true)); t.addView(text(log.length == 0 ? "None yet" : log.length == 1 ? "Your last request" : "Your last " + Math.min(5, log.length) + " requests", 15, WHITE, false), under(4)); r.addView(t, at(0, -2, 1, 0, 0)); LinearLayout k = column(); k.addView(key(LILAC, "Captain came")); k.addView(key(GOLD, "Switched"), under(5)); r.addView(k); c.addView(r, under(0));
        if (log.length == 0) c.addView(text("Request a ride on Uber or Ola, then press \"I requested a ride\". Your waits show here.", 16, 0xFFDED6EE, false), under(18));
        else {
            LinearLayout g = row(); g.setGravity(Gravity.BOTTOM); int from = Math.max(0, log.length - 5), max = 1; for (int i = from; i < log.length; i++) max = Math.max(max, secs(log[i]));
            for (int i = from; i < log.length; i++) { String[] e = log[i].split(" \\| "); LinearLayout b = column(); b.setGravity(Gravity.CENTER_HORIZONTAL); b.addView(text(e[3], 14, WHITE, false), at(-2, -2, 0, 0, 0)); View v = new View(this); v.setBackground(shape(e[2].contains("switched") ? GOLD : e[2].contains("accepted") ? LILAC : MAUVE, 21)); b.addView(v, at(42, 42 + 66 * secs(log[i]) / max, 0, 0, 5)); b.addView(text(e[1], 14, WHITE, false), at(-2, -2, 0, 0, 6)); g.addView(b, at(0, -2, 1, 0, 0)); }
            c.addView(g, under(16));
        }
        l.addView(c, under(14)); LinearLayout two = row(); two.addView(count(LILAC, came, came == 1 ? "ride" : "rides"), at(0, -2, 1, 0, 0)); two.addView(count(GOLD, moved, moved == 1 ? "switch" : "switches"), at(0, -2, 1, 12, 0)); l.addView(two, under(12));
        if (log.length > 0) l.addView(heading("Latest", 23, INK), under(18));
        for (int i = log.length - 1; i >= Math.max(0, log.length - 10); i--) { String[] e = log[i].split(" \\| "); boolean s = e[2].contains("switched"), ok = e[2].contains("accepted"); LinearLayout q = row(); q.setPadding(dp(11), dp(11), dp(18), dp(11)); q.setBackground(shape(WHITE, 28)); q.addView(badge(s ? R.drawable.ic_swap : ok ? R.drawable.ic_check : R.drawable.ic_x, s ? GOLD : ok ? LILAC : PEARL, INK, 46), at(46, 46, 0, 0, 0)); LinearLayout d = column(); d.addView(text(s ? e[1] + " to " + other(e[1]) : ok ? e[1] + " accepted" : "Left " + e[1], 17, INK, true)); d.addView(text(e[0], 14, INK, false)); q.addView(d, at(0, -2, 1, 14, 0)); q.addView(text(e[3], 17, INK, true)); l.addView(q, under(i == log.length - 1 ? 10 : 8)); }
        l.addView(small("Sign out of Uber and Ola here", WHITE, INK, new Runnable() { public void run() { signOut(); } }), under(18)); l.addView(small("About this test version", WHITE, INK, new Runnable() { public void run() { about(); } }), under(8));
    }
    static int secs(String line) { try { String[] c = line.substring(line.lastIndexOf(' ') + 1).split(":"); return Integer.parseInt(c[0]) * 60 + Integer.parseInt(c[1]); } catch (RuntimeException e) { return 0; } }
    LinearLayout key(int color, String s) { LinearLayout r = row(); View v = new View(this); v.setBackground(shape(color, 6)); r.addView(v, at(12, 12, 0, 0, 0)); r.addView(text(s, 14, WHITE, false), at(-2, -2, 0, 8, 0)); return r; }
    LinearLayout count(int color, int n, String s) { LinearLayout c = card(color, 30, 20, 14); c.addView(text("" + n, 42, INK, true)); c.addView(text(s, 16, INK, false)); return c; }
    void about() {
        ask = sheet("About this test", "RideSwitch is not made by or connected with Uber or Ola. You sign in, book and pay on their own web pages. This app does not read those pages.\n\nYour last trip and your wait times stay on this phone. Your phone's address search, usually run by Google, turns the places you type into map points, and those are sent to Uber and Ola to fill in your trip.", new String[]{"Close"}, 0, null, null);
    }
    void signOut() {
        ask = sheet("Sign out here?", "This removes your Uber and Ola sign-in from this app only. It does not cancel a ride.", new String[]{"Keep me signed in", "Sign out"}, 0, new Pick() { public void at(int i) {
            if (i != 1) return; CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush(); WebStorage.getInstance().deleteAllData();
            for (WebView w : web) { w.loadUrl("about:blank"); w.clearCache(true); w.clearHistory(); } a = b = null; found = -1; foot(); toast("Signed out in this app.");
        } }, null);
    }

    // ---- Lifecycle

    @Override protected void onResume() { super.onResume(); if (live(screen)) for (WebView w : web) w.onResume(); tick(); }
    @Override protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); }
    @Override protected void onDestroy() { main.removeCallbacksAndMessages(null); search++; for (WebView w : web) { ((ViewGroup) w.getParent()).removeView(w); w.destroy(); } super.onDestroy(); }

    // ---- Small helpers

    long now() { return SystemClock.elapsedRealtime(); }
    boolean gone() { return isFinishing() || isDestroyed(); }
    void say(String s) { status.setText(s); status.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); }
    void fail(int id, String s) { if (id == search && !gone()) { busy(false); say(s); } }
    void busy(boolean on) { find.setEnabled(!on); find.setAlpha(on ? 0.75f : 1); ((TextView) find.getTag()).setText(on ? "Finding the places..." : "Find my ride"); }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    void copy(String s, String done) { ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("RideSwitch", s)); toast(done); }
    void outside(String u) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (ActivityNotFoundException e) { toast("No app on this phone can open that."); } }
    void hideKeys() { ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(to.getWindowToken(), 0); }
    void buzz() { Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE); if (v != null) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 400, 200, 400}, -1)); }
}
