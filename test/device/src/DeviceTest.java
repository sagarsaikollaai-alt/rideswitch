package app.rideswitch.trial;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Instrumentation;
import android.content.*;
import android.os.*;
import android.view.View;

/** Presses through the app on a phone or emulator. It never requests a real ride. */
public class DeviceTest extends Instrumentation {
    MainActivity m; int bad = 0; final StringBuilder out = new StringBuilder();
    @Override public void onCreate(Bundle b) { super.onCreate(b); start(); }
    void ok(String n, boolean v) { out.append(v ? "ok   " : "FAIL ").append(n).append('\n'); if (!v) bad++; }
    void ui(Runnable r) { runOnMainSync(r); SystemClock.sleep(700); }
    void tap(final View v) { ui(new Runnable() { public void run() { v.performClick(); } }); }
    void press(final int which) { ui(new Runnable() { public void run() { m.ask.getButton(which).performClick(); } }); }
    void shot(String n) throws Exception {
        SystemClock.sleep(1500); android.graphics.Bitmap b = getUiAutomation().takeScreenshot(); if (b == null) { out.append("no screenshot ").append(n).append('\n'); return; }
        java.io.FileOutputStream f = new java.io.FileOutputStream(new java.io.File(m.getExternalFilesDir(null), n + ".png")); b.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, f); f.close();
    }
    @Override public void onStart() {
        try { go(); } catch (Throwable t) { bad++; out.append("FAIL ").append(android.util.Log.getStackTraceString(t)); }
        Bundle r = new Bundle(); r.putString("stream", out + (bad == 0 ? "ALL PASSED" : bad + " FAILED") + "\n"); finish(bad == 0 ? Activity.RESULT_OK : 1, r);
    }
    void go() throws Exception {
        getTargetContext().getSharedPreferences("app", 0).edit().clear().commit();
        m = (MainActivity) startActivitySync(new Intent(getTargetContext(), MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        ok("starts on the trip screen", m.trip.getVisibility() == View.VISIBLE && m.ride.getVisibility() == View.GONE); shot("1-trip");
        tap(m.find); ok("asks for a drop", m.status.getText().toString().startsWith("Enter where"));
        ui(new Runnable() { public void run() { m.a = new Links.Place("Meerpet, Hyderabad", 17.3217, 78.529); m.b = new Links.Place("Koti, Hyderabad", 17.385, 78.4867); m.openRide(); } });
        ok("opens Uber first", m.shown == 0 && m.web[0].getVisibility() == View.VISIBLE && m.web[1].getVisibility() != View.VISIBLE); shot("2-uber");
        tap(m.swap); ok("looks at Ola without a warning", m.shown == 1 && !m.wait.active()); tap(m.tab[0]);
        tap(m.asked); ok("waiting on Uber", m.wait.active() && m.wait.on == 0 && m.asked.getText().equals("Captain accepted") && m.swap.getText().equals("Switch to Ola")); shot("3-waiting");
        tap(m.tab[1]); ok("can look at Ola while still waiting on Uber", m.shown == 1 && m.wait.on == 0 && m.waiting.getText().toString().startsWith("Waiting on Uber"));
        ui(new Runnable() { public void run() { m.wait.start(0, m.now() - 61000); m.tick(); } });
        ok("asks after a minute", m.ask != null && m.ask.isShowing()); shot("4-no-captain");
        press(AlertDialog.BUTTON_POSITIVE); ok("goes back to Uber to cancel", m.shown == 0 && m.wait.active());
        SystemClock.sleep(2500); ok("does not nag straight away", !m.ask.isShowing());
        tap(m.swap); ok("will not switch without asking", m.ask.isShowing() && m.shown == 0 && m.wait.active()); shot("5-confirm");
        press(AlertDialog.BUTTON_NEGATIVE); ok("not yet: stays on Uber", m.shown == 0 && m.wait.active());
        tap(m.swap); press(AlertDialog.BUTTON_POSITIVE); ok("cancelled: opens Ola", m.shown == 1 && !m.wait.active());
        tap(m.asked); ok("waiting on Ola", m.wait.on == 1); tap(m.asked); ok("captain accepted ends the wait", !m.wait.active());
        String log = m.prefs.getString("log", ""); ok("two results saved", m.lines().length == 2 && log.contains("Uber | no captain, switched | 1:") && log.contains("Ola | captain accepted")); ok("no places in the results", !log.contains("Koti") && !log.contains("Meerpet"));
        ui(new Runnable() { public void run() { m.showTrip(); } }); ok("count shown", m.count.getText().toString().contains("2 saved"));
        ui(new Runnable() { public void run() { m.results(); } }); shot("6-results");
        ui(new Runnable() { public void run() { m.recreate(); } }); SystemClock.sleep(3000); ok("survives a restart", m.isDestroyed());
    }
}
