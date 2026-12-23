package app.rideswitch.trial;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.TextView;

/** Presses through the app on a phone or emulator. It never requests a real ride. */
public class DeviceTest extends Instrumentation {
    MainActivity m; int bad = 0; final StringBuilder out = new StringBuilder();
    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }
    void ok(String n, boolean v) { out.append(v ? "ok   " : "FAIL ").append(n).append('\n'); if (!v) bad++; }
    void ui(Runnable r) { runOnMainSync(r); SystemClock.sleep(700); }
    /** Presses whatever shows these words (or has this label) on the open sheet, else on the current screen. */
    void press(final String words) {
        final boolean[] did = {false}; ui(new Runnable() { public void run() {
            View top = m.ask != null && m.ask.isShowing() ? m.ask.getWindow().getDecorView() : m.root; View v = seek(top, words);
            while (v != null && !v.isClickable()) v = v.getParent() instanceof View ? (View) v.getParent() : null; if (v != null) { did[0] = true; v.performClick(); }
        } }); if (!did[0]) ok("found the button: " + words, false);
    }
    View seek(View v, String words) {
        if (v.getVisibility() != View.VISIBLE || v.getImportantForAccessibility() == View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS || v instanceof android.webkit.WebView) return null;
        if (v instanceof TextView && words.contentEquals(((TextView) v).getText()) || words.equals(v.getContentDescription())) return v;
        if (v instanceof ViewGroup) for (int i = ((ViewGroup) v).getChildCount() - 1; i >= 0; i--) { View f = seek(((ViewGroup) v).getChildAt(i), words); if (f != null) return f; } return null;
    }
    boolean sees(String words) { return seek(m.ask != null && m.ask.isShowing() ? m.ask.getWindow().getDecorView() : m.root, words) != null; }
    boolean sheet() { return m.ask != null && m.ask.isShowing(); }
    /** Any line of text cut short, or a button too small to press, on the current screen. */
    String faults(View v) {
        if (v.getVisibility() != View.VISIBLE || v instanceof android.webkit.WebView) return ""; String r = "";
        if (v instanceof TextView && ((TextView) v).getLayout() != null) { TextView t = (TextView) v; android.text.Layout l = t.getLayout(); if (l.getHeight() > t.getHeight() - t.getCompoundPaddingTop() - t.getCompoundPaddingBottom() + 3 || l.getEllipsisCount(l.getLineCount() - 1) > 0) r += "cut: " + t.getText() + "; "; }
        if (v.isClickable() && v.hasOnClickListeners() && (v.getWidth() < m.dp(44) || v.getHeight() < m.dp(44))) r += "small: " + v.getContentDescription() + v.getWidth() + "x" + v.getHeight() + "; ";
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) r += faults(((ViewGroup) v).getChildAt(i)); return r;
    }
    void clean(String n) throws Exception { shot(n); String f = faults(m.place[m.screen]); ok("nothing cut off or too small: " + n + " " + f, f.isEmpty()); }
    void shot(String n) throws Exception {
        SystemClock.sleep(1500); android.graphics.Bitmap b = getUiAutomation().takeScreenshot(); if (b == null) { out.append("no screenshot ").append(n).append('\n'); return; }
        java.io.FileOutputStream f = new java.io.FileOutputStream(new java.io.File(m.getExternalFilesDir(null), n + ".png")); b.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, f); f.close();
    }
    @Override public void onStart() {
        try { go(); } catch (Throwable t) { bad++; out.append("FAIL ").append(android.util.Log.getStackTraceString(t)); }
        Bundle r = new Bundle(); r.putString("stream", out + (bad == 0 ? "ALL PASSED" : bad + " FAILED") + "\n"); finish(bad == 0 ? Activity.RESULT_OK : 1, r);
    }
    void go() throws Exception {
        android.content.SharedPreferences prefs = getTargetContext().getSharedPreferences("app", 0); prefs.edit().clear().commit();
        m = (MainActivity) startActivitySync(new Intent(getTargetContext(), MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        ok("starts on Home", m.screen == MainActivity.HOME); clean("1-home-first");
        press("Find a ride"); ok("needs a trip first", m.screen == MainActivity.HOME && sees("Enter a trip first."));
        press("Find my ride"); ok("asks for a drop", m.status.getText().toString().startsWith("Enter where"));
        ui(new Runnable() { public void run() { java.util.List<android.location.Address> l = new java.util.ArrayList<android.location.Address>(); for (String n : new String[]{"Koti, Hyderabad, Telangana 500095, India", "Koti, Karnataka, India"}) { android.location.Address x = new android.location.Address(java.util.Locale.ENGLISH); x.setAddressLine(0, n); x.setLatitude(17.385); x.setLongitude(78.4867); l.add(x); }
            m.say(""); m.choose(m.search, "Koti", l, new MainActivity.Found() { public void place(Links.Place p) { m.a = new Links.Place("Meerpet, Hyderabad", 17.3217, 78.529); m.b = p; m.openRide(); m.remember(); } }); } });
        ok("asks which place", sheet() && sees("None of these")); shot("2-which-place"); press("Koti, Hyderabad, Telangana 500095, India");
        final boolean[] sent = {false}; ui(new Runnable() { public void run() { sent[0] = m.web[0].getUrl() != null && m.web[1].getUrl() != null; } });
        ok("then Choose, with both trips sent", m.screen == MainActivity.CHOOSE && sent[0]); clean("3-choose");
        press("Ola"); ok("opens Ola inside the app", m.screen == MainActivity.BOOK && m.shown == 1); press("Uber"); ok("looks at Uber without a warning", m.shown == 0 && !m.wait.active() && !sheet()); clean("4-book");
        press("More"); ok("more choices open", sheet() && sees("Copy drop address")); shot("4b-more"); press("Copy drop address");
        SystemClock.sleep(9000); shot("4c-page-later"); press("I requested a ride"); ok("waiting on Uber", m.screen == MainActivity.WAITING && m.wait.on == 0); ui(new Runnable() { public void run() { m.wait.start(0, m.now() - 42000); m.tick(); } }); clean("5-waiting");
        ui(new Runnable() { public void run() { m.wait.start(0, m.now() - 5000); } }); press("See Uber's page"); ok("can check Uber while waiting", m.screen == MainActivity.BOOK && m.wait.active() && m.footClock.getText().toString().startsWith("Waiting on Uber")); clean("5b-book-waiting"); ui(new Runnable() { public void run() { m.wait.start(0, m.now() - 5000); } });
        press("Ola"); ok("can look at Ola while still waiting on Uber", m.shown == 1 && m.wait.on == 0); press("Back"); ok("back to the timer", m.screen == MainActivity.WAITING);
        press("Stop waiting"); ok("warns that leaving does not cancel", sheet()); shot("5c-stop"); press("Stay"); ok("stays", m.wait.active() && m.screen == MainActivity.WAITING);
        ui(new Runnable() { public void run() { m.wait.start(0, m.now() - 60500); m.tick(); } }); ok("offers Ola after a minute", m.screen == MainActivity.SWITCH && m.wait.active()); clean("6-switch");
        press("Go and cancel on Uber"); ok("goes to Uber to cancel", m.screen == MainActivity.BOOK && m.shown == 0 && m.wait.active() && m.footClock.getText().toString().startsWith("Cancel on this page")); SystemClock.sleep(2500); ok("does not nag straight away", m.screen == MainActivity.BOOK);
        press("Switch to Ola"); ok("asks for the cancel before opening Ola", m.screen == MainActivity.SWITCH && m.shown == 0 && m.wait.active()); press("Keep waiting"); ok("keep waiting", m.screen == MainActivity.WAITING && m.wait.on == 0 && !m.cancelling);
        press("Switch to Ola"); press("Cancelled, open Ola"); ok("opens Ola and ends the Uber wait", m.screen == MainActivity.BOOK && m.shown == 1 && !m.wait.active());
        press("I requested a ride"); ok("waiting on Ola", m.wait.on == 1); press("Captain accepted"); ok("captain accepted: stays on Ola's page", m.screen == MainActivity.BOOK && m.shown == 1 && !m.wait.active() && m.found == 1); clean("7-found");
        press("Ride done"); ok("shows My rides", m.screen == MainActivity.RIDES); String log = m.prefs.getString("log", "");
        ok("two results saved", m.lines().length == 2 && log.contains("Uber | no captain, switched | 1:") && log.contains("Ola | captain accepted")); ok("no places in the results", !log.contains("Koti") && !log.contains("Meerpet"));
        ui(new Runnable() { public void run() { m.prefs.edit().putString("log", "18 Dec, 9:10 am | Uber | captain accepted | 0:34\n19 Dec, 9:02 am | Uber | no captain, switched | 1:04\n21 Dec, 8:58 am | Uber | captain accepted | 0:36\n" + m.prefs.getString("log", "")).commit(); m.rides(); } }); clean("8-rides");
        press("About this test version"); ok("about opens", sheet()); shot("8b-about"); press("Close");
        press("Home"); ok("Home offers the last trip", m.screen == MainActivity.HOME && sees("Go again") && sees("Koti")); clean("9-home");
        press("Go again"); ok("Go again skips the questions", m.screen == MainActivity.CHOOSE && m.b.name.startsWith("Koti, Hyderabad") && m.a.lat == 17.3217 && !m.wait.active());
        ui(new Runnable() { public void run() { m.onBackPressed(); } }); ok("phone's back button goes Home", m.screen == MainActivity.HOME);
        prefs.edit().clear().commit(); ui(new Runnable() { public void run() { m.recreate(); } }); SystemClock.sleep(3000); ok("survives a restart", m.isDestroyed());
    }
}
