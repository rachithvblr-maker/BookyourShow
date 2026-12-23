package com.bookyourshow;

import java.io.*;
import java.util.*;

/** All booking data. Lives only on the owner's phone. */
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

    public synchronized String handle(String action, Map<String, String> a, boolean owner) {
        if (!owner && !get("pin", "1234").equals(a.get("pin"))) return error("Wrong family PIN");
        switch (action) {
            case "state": return state(owner);
            case "book": return book(a);
            case "utr": return update(a.get("id"), "utr", a.get("utr"));
            case "setup":
                if (!owner) break;
                int rows = clamp(a.get("rows"), 1, 10), cols = clamp(a.get("cols"), 1, 12);
                if (hasBookings() && (rows != num("rows", 3) || cols != num("cols", 4) || !get("gaps", "").equals(a.getOrDefault("gaps", ""))))
                    return error("Tap 'New show' before changing the seats");
                for (String k : new String[]{"movie", "when", "upi", "screen", "prices", "gaps", "pin"}) p.setProperty(k, a.getOrDefault(k, "").trim());
                p.setProperty("rows", "" + rows); p.setProperty("cols", "" + cols);
                save(); return state(true);
            case "paid":
                if (!owner) break;
                return update(a.get("id"), "status", "PAID");
            case "release":
                if (!owner) break;
                p.keySet().removeIf(k -> ((String) k).startsWith("b." + a.get("id") + "."));
                save(); return state(true);
            case "newshow":
                if (!owner) break;
                p.keySet().removeIf(k -> ((String) k).startsWith("b."));
                save(); return state(true);
        }
        return error("Not allowed");
    }

    private static int clamp(String s, int lo, int hi) {
        try { return Math.max(lo, Math.min(hi, Integer.parseInt(s.trim()))); } catch (Exception e) { return lo; }
    }

    private boolean hasBookings() { return !ids().isEmpty(); }

    private List<String> ids() {
        List<String> out = new ArrayList<>();
        for (String k : p.stringPropertyNames()) if (k.startsWith("b.") && k.endsWith(".seats")) out.add(k.split("\\.")[1]);
        Collections.sort(out);
        return out;
    }

    private int price(int row) {
        String[] parts = get("prices", "100").split(",");
        try { return Integer.parseInt(parts[Math.min(row, parts.length - 1)].trim()); } catch (Exception e) { return 100; }
    }

    private String book(Map<String, String> a) {
        String name = a.getOrDefault("name", "").trim(), seats = a.getOrDefault("seats", "");
        if (name.isEmpty() || seats.isEmpty()) return error("Enter your name and pick a seat");
        Set<String> taken = new HashSet<>(Arrays.asList(get("gaps", "").split(",")));
        for (String id : ids()) taken.addAll(Arrays.asList(get("b." + id + ".seats", "").split(",")));
        int total = 0;
        for (String s : seats.split(",")) {
            if (!s.matches("\\d{1,2}-\\d{1,2}")) return error("Bad seat");
            int r = Integer.parseInt(s.split("-")[0]), c = Integer.parseInt(s.split("-")[1]);
            if (r >= num("rows", 3) || c >= num("cols", 4) || !taken.add(s)) return error("That seat was just taken");
            total += price(r);
        }
        String id = "" + System.currentTimeMillis(), k = "b." + id + ".";
        p.setProperty(k + "name", name); p.setProperty(k + "seats", seats);
        p.setProperty(k + "amount", "" + total); p.setProperty(k + "status", "PENDING");
        save();
        return "{\"ok\":true,\"id\":" + q(id) + ",\"amount\":" + total + ",\"upi\":" + q(get("upi", "")) + "}";
    }

    private String update(String id, String field, String value) {
        if (!p.containsKey("b." + id + ".seats") || value == null) return error("Booking not found");
        p.setProperty("b." + id + "." + field, value); save();
        return "{\"ok\":true}";
    }

    private String state(boolean owner) {
        StringBuilder s = new StringBuilder("{\"ok\":true");
        String[][] d = {{"movie", "Movie Night"}, {"when", "Tonight 8 PM"}, {"upi", ""}, {"screen", "top"}, {"prices", "100"}, {"gaps", ""}};
        for (String[] f : d) s.append(",\"").append(f[0]).append("\":").append(q(get(f[0], f[1])));
        if (owner) s.append(",\"pin\":").append(q(get("pin", "1234")));
        s.append(",\"rows\":").append(num("rows", 3)).append(",\"cols\":").append(num("cols", 4)).append(",\"bookings\":[");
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
