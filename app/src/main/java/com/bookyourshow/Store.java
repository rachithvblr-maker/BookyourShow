package com.bookyourshow;

import java.io.*;
import java.util.*;

/** All booking data. Kept on the Studio phone. */
public class Store {
    private final File file;
    private final Properties p = new Properties();

    public Store(File file) {
        this.file = file;
        if (file.exists()) try (InputStream in = new FileInputStream(file)) { p.load(in); } catch (IOException ignored) {}
    }

    private String get(String k, String d) { return p.getProperty(k, d); }
    private int num(String k, int d) { try { return Integer.parseInt(get(k, "" + d).trim()); } catch (Exception e) { return d; } }

    private void save() {
        File tmp = new File(file.getPath() + ".tmp");
        try (OutputStream out = new FileOutputStream(tmp)) { p.store(out, null); } catch (IOException e) { throw new RuntimeException(e); }
        if (!tmp.renameTo(file)) throw new RuntimeException("Could not save");
    }

    public synchronized String handle(String action, Map<String, String> a, boolean admin) {
        if (!admin && !get("pin", "1234").equals(a.get("pin"))) return error("Wrong PIN");
        switch (action) {
            case "state": return state(admin);
            case "book": return book(a);
            case "utr": return update(a.get("id"), "utr", a.get("utr"));
            case "show":
                if (!admin) break;
                for (String k : new String[]{"movie", "when", "upi", "pin"}) p.setProperty(k, a.getOrDefault(k, "").trim());
                save(); return state(true);
            case "layout":
                if (!admin) break;
                return layout(a.getOrDefault("seats", ""), a.getOrDefault("screen", "top"));
            case "paid":
                if (!admin) break;
                return update(a.get("id"), "status", "PAID");
            case "release":
                if (!admin) break;
                p.keySet().removeIf(k -> ((String) k).startsWith("b." + a.get("id") + "."));
                save(); return state(true);
            case "newshow":
                if (!admin) break;
                p.keySet().removeIf(k -> ((String) k).startsWith("b."));
                save(); return state(true);
        }
        return error("Not allowed");
    }

    /** Seats are stored as "id:x:y:price;..." on a grid of COLS x ROWS. */
    private static final int COLS = 8, ROWS = 10;
    private static final String DEFAULT_SEATS = "1:2:2:100;2:3:2:100;3:4:2:100;4:5:2:100";

    private Map<String, int[]> seats(String layout) {
        Map<String, int[]> m = new LinkedHashMap<>();
        for (String s : layout.split(";")) {
            if (!s.matches("\\d{1,4}:\\d:\\d:\\d{1,6}")) continue;
            String[] f = s.split(":");
            int x = Integer.parseInt(f[1]), y = Integer.parseInt(f[2]);
            if (x < COLS && y < ROWS) m.put(f[0], new int[]{x, y, Integer.parseInt(f[3])});
        }
        return m;
    }

    private Set<String> taken() {
        Set<String> taken = new HashSet<>();
        for (String id : ids()) taken.addAll(Arrays.asList(get("b." + id + ".seats", "").split(",")));
        return taken;
    }

    private String layout(String layout, String screen) {
        if (!seats(layout).keySet().containsAll(taken())) return error("A booked seat can't be removed. Cancel its booking first.");
        p.setProperty("seats", layout);
        p.setProperty("screen", screen);
        save(); return state(true);
    }

    private String book(Map<String, String> a) {
        String name = a.getOrDefault("name", "").trim(), chosen = a.getOrDefault("seats", "");
        if (name.isEmpty() || chosen.isEmpty()) return error("Enter your name and pick a seat");
        Map<String, int[]> all = seats(get("seats", DEFAULT_SEATS));
        Set<String> taken = taken();
        int total = 0;
        for (String s : chosen.split(",")) {
            if (!all.containsKey(s) || !taken.add(s)) return error("That seat is not available");
            total += all.get(s)[2];
        }
        String id = "" + System.currentTimeMillis(), k = "b." + id + ".";
        p.setProperty(k + "name", name); p.setProperty(k + "seats", chosen);
        p.setProperty(k + "amount", "" + total); p.setProperty(k + "status", "PENDING");
        save();
        return "{\"ok\":true,\"id\":" + q(id) + ",\"amount\":" + total + ",\"upi\":" + q(get("upi", "")) + "}";
    }

    private List<String> ids() {
        List<String> out = new ArrayList<>();
        for (String k : p.stringPropertyNames()) if (k.startsWith("b.") && k.endsWith(".seats")) out.add(k.split("\\.")[1]);
        Collections.sort(out);
        return out;
    }

    private String update(String id, String field, String value) {
        if (!p.containsKey("b." + id + ".seats") || value == null) return error("Booking not found");
        p.setProperty("b." + id + "." + field, value); save();
        return "{\"ok\":true}";
    }

    private String state(boolean admin) {
        StringBuilder s = new StringBuilder("{\"ok\":true");
        String[][] d = {{"movie", "Movie Night"}, {"when", "Tonight 8 PM"}, {"upi", ""}, {"screen", "top"}, {"seats", DEFAULT_SEATS}};
        for (String[] f : d) s.append(",\"").append(f[0]).append("\":").append(q(get(f[0], f[1])));
        if (admin) s.append(",\"pin\":").append(q(get("pin", "1234")));
        s.append(",\"bookings\":[");
        String sep = "";
        for (String id : ids()) {
            s.append(sep).append("{\"id\":").append(q(id));
            for (String f : new String[]{"name", "seats", "amount", "status", "utr"}) s.append(",\"").append(f).append("\":").append(q(get("b." + id + "." + f, "")));
            s.append('}'); sep = ",";
        }
        return s.append("]}").toString();
    }

    static String error(String m) { return "{\"ok\":false,\"error\":" + q(m) + "}"; }

    static String q(String v) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : v.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32 || c == '<') b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }
}
