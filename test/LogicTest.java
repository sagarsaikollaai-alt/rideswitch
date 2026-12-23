package app.rideswitch.trial;
public class LogicTest {
    static int bad = 0;
    static void ok(String n, boolean v) { System.out.println((v ? "ok   " : "FAIL ") + n); if (!v) bad++; }
    public static void main(String[] x) {
        Links.Place a = new Links.Place("Meerpet, Hyderabad & more", 17.3, 78.5), b = new Links.Place("కోటి", 17.38, 78.48);
        String u = Links.trip(0, a, b), o = Links.trip(1, a, b);
        ok("Uber link", u.startsWith("https://m.uber.com/looking?pickup=%7B%22addressLine1%22%3A%22") && u.contains("&drop%5B0%5D=%7B") && u.contains("%22latitude%22%3A17.3%2C") && u.contains("%22longitude%22%3A78.48") && u.contains("Hyderabad%20%26%20more") && !u.contains(" "));
        ok("Ola link", o.equals("https://book.olacabs.com/?lat=17.3&lng=78.5&drop_lat=17.38&drop_lng=78.48"));
        ok("both links are valid", java.net.URI.create(u) != null && java.net.URI.create(o) != null);
        for (String s : new String[]{"intent://x#Intent;end", "uber://?a", "olacabs://x", "market://details", "http://m.uber.com", "file:///etc", "javascript:1", "data:text/html,x", null}) ok("blocked " + s, Links.route(s) == Links.BLOCK);
        ok("web stays", Links.route("HTTPS://auth.uber.com/v2") == Links.STAY); ok("call and UPI go out", Links.route("tel:100") == Links.OUTSIDE && Links.route("upi://pay?x") == Links.OUTSIDE);
        ok("location only for the services", Links.mayLocate("https://m.uber.com/") && Links.mayLocate("https://book.olacabs.com") && !Links.mayLocate("https://uber.com.evil.in") && !Links.mayLocate("https://notuber.com") && !Links.mayLocate("http://m.uber.com") && !Links.mayLocate("x y"));
        Wait w = new Wait(); ok("idle", !w.active() && !w.due(9e9 > 0 ? 9000000 : 0)); w.start(0, 1000); ok("not due at 59s", !w.due(60000)); ok("due at 60s", w.due(61000)); w.keep(61000); ok("asks again a minute later", !w.due(120000) && w.due(121000)); ok("total wait kept", w.seconds(121000) == 120 && Wait.clock(125).equals("2:05")); w.stop(); ok("stopped", !w.active());
        System.exit(bad);
    }
}
