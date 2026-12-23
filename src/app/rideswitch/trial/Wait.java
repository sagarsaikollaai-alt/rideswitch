package app.rideswitch.trial;

/** One ride request at a time: which service it is on, and how long it has waited. */
final class Wait {
    static final long LIMIT = 60000;
    int on = -1;
    private long since, askAt;

    boolean active() { return on >= 0; }
    void start(int service, long now) { on = service; since = now; askAt = now + LIMIT; }
    void keep(long now) { askAt = now + LIMIT; }
    boolean due(long now) { return active() && now >= askAt; }
    int seconds(long now) { return active() ? (int) ((now - since) / 1000) : 0; }
    /** Seconds from the start of the wait to the next time the app asks. */
    int askSecond() { return active() ? (int) ((askAt - since) / 1000) : 60; }
    void stop() { on = -1; }
    static String clock(int s) { return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60; }
}
