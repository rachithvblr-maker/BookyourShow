package com.bookyourshow;

import java.io.*;
import java.net.*;
import java.net.URLDecoder;
import java.util.*;

/** Tiny home Wi-Fi server: POST /action with a form body. */
public class Server implements Closeable {
    public static final int PORT = 8765;
    public static final int FIND_PORT = 8766;
    private final ServerSocket socket;
    private final DatagramSocket finder;

    public Server(Store store) throws IOException {
        socket = new ServerSocket(PORT);
        finder = new DatagramSocket(FIND_PORT);
        new Thread(() -> {
            byte[] buf = new byte[16];
            while (!finder.isClosed()) {
                try {
                    DatagramPacket in = new DatagramPacket(buf, buf.length);
                    finder.receive(in);
                    if (new String(buf, 0, in.getLength(), "UTF-8").equals("BYS?"))
                        finder.send(new DatagramPacket("BYS!".getBytes("UTF-8"), 4, in.getSocketAddress()));
                } catch (IOException ignored) {}
            }
        }).start();
        new Thread(() -> {
            while (!socket.isClosed()) {
                try { Socket c = socket.accept(); new Thread(() -> serve(c, store)).start(); }
                catch (IOException ignored) {}
            }
        }).start();
    }

    private void serve(Socket c, Store store) {
        try (Socket s = c) {
            s.setSoTimeout(5000);
            InputStream in = s.getInputStream();
            String first = line(in), h;
            int len = 0;
            while (!(h = line(in)).isEmpty()) if (h.toLowerCase().startsWith("content-length:")) len = Integer.parseInt(h.substring(15).trim());
            if (len < 0 || len > 8192 || !first.startsWith("POST /")) return;
            byte[] body = new byte[len];
            new DataInputStream(in).readFully(body);
            String action = first.split(" ")[1].substring(1);
            byte[] out = store.handle(action, parse(new String(body, "UTF-8")), false).getBytes("UTF-8");
            OutputStream o = s.getOutputStream();
            o.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: " + out.length + "\r\nConnection: close\r\n\r\n").getBytes());
            o.write(out);
        } catch (Exception ignored) {}
    }

    private static String line(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        int c;
        while ((c = in.read()) != -1 && c != '\n') { if (c != '\r') b.append((char) c); if (b.length() > 2000) break; }
        return b.toString();
    }

    public static Map<String, String> parse(String form) throws UnsupportedEncodingException {
        Map<String, String> m = new HashMap<>();
        for (String pair : form.split("&")) {
            int i = pair.indexOf('=');
            if (i > 0) m.put(URLDecoder.decode(pair.substring(0, i), "UTF-8"), URLDecoder.decode(pair.substring(i + 1), "UTF-8"));
        }
        return m;
    }

    /** Looks for the Studio phone on this Wi-Fi. Returns "" if none answers. */
    public static String find() {
        try (DatagramSocket s = new DatagramSocket()) {
            s.setBroadcast(true);
            s.setSoTimeout(2500);
            List<InetAddress> targets = new ArrayList<>();
            targets.add(InetAddress.getByName("255.255.255.255"));
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (InterfaceAddress a : n.getInterfaceAddresses())
                    if (a.getBroadcast() != null) targets.add(a.getBroadcast());
            for (InetAddress t : targets)
                try { s.send(new DatagramPacket("BYS?".getBytes("UTF-8"), 4, t, FIND_PORT)); } catch (IOException ignored) {}
            byte[] buf = new byte[16];
            DatagramPacket in = new DatagramPacket(buf, buf.length);
            s.receive(in);
            if (new String(buf, 0, in.getLength(), "UTF-8").equals("BYS!")) return in.getAddress().getHostAddress();
        } catch (IOException ignored) {}
        return "";
    }

    public static String address() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                if (n.getName().startsWith("wlan") || n.getName().startsWith("ap") || n.getName().startsWith("swlan"))
                    for (InetAddress a : Collections.list(n.getInetAddresses()))
                        if (a instanceof Inet4Address) return a.getHostAddress();
        } catch (SocketException ignored) {}
        return "No Wi-Fi";
    }

    @Override public void close() throws IOException { finder.close(); socket.close(); }
}
