package app.rideswitch.trial;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** Web addresses for each service, with the trip filled in where the service allows it. No Android code here, so it can be tested alone. */
final class Links {
    static final String[] NAME = {"Uber", "Ola"};
    static final int STAY = 0, OUTSIDE = 1, BLOCK = 2;

    static final class Place {
        final String name; final double lat, lng;
        Place(String name, double lat, double lng) { this.name = name; this.lat = lat; this.lng = lng; }
    }

    static String trip(int service, Place from, Place to) {
        if (service == 0) return "https://m.uber.com/looking?pickup=" + uber(from) + "&drop%5B0%5D=" + uber(to);
        return "https://book.olacabs.com/?lat=" + from.lat + "&lng=" + from.lng + "&drop_lat=" + to.lat + "&drop_lng=" + to.lng;
    }
    /** Uber reads each place as a small piece of JSON. */
    private static String uber(Place p) {
        int c = p.name.indexOf(','); String a = c < 0 ? p.name : p.name.substring(0, c), b = c < 0 ? "" : p.name.substring(c + 1).trim();
        return enc("{\"addressLine1\":" + quote(a) + ",\"addressLine2\":" + quote(b) + ",\"latitude\":" + p.lat + ",\"longitude\":" + p.lng + "}");
    }
    private static String quote(String s) { return "\"" + s.replaceAll("\\p{Cntrl}", " ").replace("\\", "\\\\").replace("\"", "\\\"") + "\""; }
    private static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (UnsupportedEncodingException e) { throw new AssertionError(e); }
    }

    /** Web pages stay inside. Calls, messages and UPI payments open the phone's own app. Links that try to open the ride apps are ignored. */
    static int route(String url) {
        String s = url == null ? "" : url.toLowerCase(java.util.Locale.ROOT);
        if (s.startsWith("https://") || s.startsWith("about:blank")) return STAY;
        for (String k : new String[]{"tel:", "sms:", "smsto:", "mailto:", "upi:"}) if (s.startsWith(k)) return OUTSIDE;
        return BLOCK;
    }

    /** Only the services' own pages may ask for the phone's location. */
    static boolean mayLocate(String origin) {
        try {
            java.net.URI u = new java.net.URI(origin); String h = u.getHost();
            if (h == null || !"https".equals(u.getScheme())) return false;
            for (String d : new String[]{"uber.com", "olacabs.com"}) if (h.equals(d) || h.endsWith("." + d)) return true;
            return false;
        } catch (java.net.URISyntaxException e) { return false; }
    }
    private Links() {}
}
