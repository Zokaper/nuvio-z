package lab;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.lang.instrument.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.ProtectionDomain;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import javax.accessibility.*;
import javax.swing.SwingUtilities;

/**
 * Loaded into an unmodified desktop build by the lab (JAVA_TOOL_OPTIONS=-javaagent:...). It is never part of the app.
 *
 * 1. Rewrites string constants while classes load, so a published build talks to the lab's backend.
 * 2. Serves a loopback port that reads the screen (accessibility tree) and sends clicks and keys as AWT events,
 *    so a client needs neither the real mouse nor the foreground, and several can run at once.
 */
public final class Agent {
    private static Map<String, String> swaps = new LinkedHashMap<>();

    public static void premain(String args, Instrumentation inst) throws Exception {
        String swapFile = System.getenv("NUVIO_LAB_SWAPS");
        if (swapFile != null) for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(swapFile))) {
            int t = line.indexOf('\t');
            if (t > 0) swaps.put(line.substring(0, t), line.substring(t + 1));
        }
        if (!swaps.isEmpty()) inst.addTransformer(new ClassFileTransformer() {
            @Override public byte[] transform(ClassLoader l, String name, Class<?> c, ProtectionDomain d, byte[] b) {
                if (name == null || !name.startsWith("com/nuvio/")) return null;
                try { return rewrite(b); } catch (Throwable t) { System.err.println("lab: " + name + " " + t); return null; }
            }
        });
        int port = Integer.parseInt(System.getenv().getOrDefault("NUVIO_LAB_PORT", "0"));
        if (port == 0) return;
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        s.setExecutor(Executors.newCachedThreadPool(r -> { Thread t = new Thread(r, "lab"); t.setDaemon(true); return t; }));
        s.createContext("/", Agent::handle);
        s.start();
    }

    /** Swaps UTF-8 constants in a class file's constant pool. A value ending in * matches as a prefix. */
    static byte[] rewrite(byte[] b) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(b.length + 256);
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(in.readInt()); out.writeInt(in.readInt());
        int n = in.readUnsignedShort(); out.writeShort(n);
        boolean changed = false;
        for (int i = 1; i < n; i++) {
            int tag = in.readUnsignedByte(); out.writeByte(tag);
            switch (tag) {
                case 1 -> {
                    byte[] raw = new byte[in.readUnsignedShort()]; in.readFully(raw);
                    String v = new String(raw, StandardCharsets.ISO_8859_1), w = v;
                    for (var e : swaps.entrySet()) {
                        String k = e.getKey();
                        if (k.endsWith("*")) { if (v.startsWith(k.substring(0, k.length() - 1))) w = e.getValue(); }
                        else if (w.contains(k)) w = w.replace(k, e.getValue());
                    }
                    if (!w.equals(v)) { changed = true; raw = w.getBytes(StandardCharsets.ISO_8859_1); }
                    out.writeShort(raw.length); out.write(raw);
                }
                case 3, 4, 9, 10, 11, 12, 17, 18 -> out.write(in.readNBytes(4));
                case 5, 6 -> { out.write(in.readNBytes(8)); i++; }
                case 7, 8, 16, 19, 20 -> out.write(in.readNBytes(2));
                case 15 -> out.write(in.readNBytes(3));
                default -> throw new IOException("constant tag " + tag);
            }
        }
        if (!changed) return null;
        in.transferTo(out);
        return bytes.toByteArray();
    }

    // ---- the screen

    record Node(int window, String role, String name, String desc, Rectangle at, String states, AccessibleContext ctx) {}

    static <T> T onUi(Callable<T> c) throws Exception {
        FutureTask<T> f = new FutureTask<>(c);
        SwingUtilities.invokeLater(f);
        return f.get(15, TimeUnit.SECONDS);
    }

    static List<Window> windows() {
        List<Window> r = new ArrayList<>();
        for (Window w : Window.getWindows()) if (w.isShowing() && w.getWidth() > 0) r.add(w);
        return r;
    }

    static List<Node> tree() {
        List<Node> out = new ArrayList<>();
        List<Window> ws = windows();
        for (int i = 0; i < ws.size(); i++) walk(i, ws.get(i).getAccessibleContext(), out, 0, Collections.newSetFromMap(new IdentityHashMap<>()));
        return out;
    }

    static void walk(int w, AccessibleContext c, List<Node> out, int depth, Set<Object> seen) {
        if (c == null || depth > 120 || out.size() > 6000 || !seen.add(c)) return;
        try {
            Rectangle r = null;
            AccessibleComponent ac = c.getAccessibleComponent();
            if (ac != null) { Point p = ac.getLocationOnScreen(); Dimension d = ac.getSize(); if (p != null && d != null) r = new Rectangle(p, d); }
            String name = c.getAccessibleName(), desc = c.getAccessibleDescription();
            AccessibleEditableText et = c.getAccessibleEditableText();
            if (et != null && et.getCharCount() > 0) desc = et.getTextRange(0, et.getCharCount());
            out.add(new Node(w, String.valueOf(c.getAccessibleRole()), name, desc, r, String.valueOf(c.getAccessibleStateSet()), c));
        } catch (Throwable ignored) { }
        int n = 0;
        try { n = c.getAccessibleChildrenCount(); } catch (Throwable ignored) { }
        for (int i = 0; i < n; i++) {
            try { Accessible a = c.getAccessibleChild(i); if (a != null) walk(w, a.getAccessibleContext(), out, depth + 1, seen); } catch (Throwable ignored) { }
        }
    }

    // ---- input

    static Component deepest(Window w, Point onScreen) {
        Point p = new Point(onScreen); SwingUtilities.convertPointFromScreen(p, w);
        Component c = SwingUtilities.getDeepestComponentAt(w, p.x, p.y);
        while (c != null && c.getMouseListeners().length == 0 && c.getParent() != null && !(c instanceof Canvas)) c = c.getParent();
        return c == null ? w : c;
    }

    static void mouse(Window w, Point s, int id, int button, int mods, int clicks) {
        Component c = deepest(w, s);
        Point p = new Point(s); SwingUtilities.convertPointFromScreen(p, c);
        c.dispatchEvent(new MouseEvent(c, id, System.currentTimeMillis(), mods, p.x, p.y, s.x, s.y, clicks, false, button));
    }

    static void click(Window w, Point s, int button) throws Exception {
        int down = InputEvent.getMaskForButton(button);
        onUi(() -> { mouse(w, s, MouseEvent.MOUSE_MOVED, 0, 0, 0); return 0; });
        Thread.sleep(40);
        onUi(() -> { mouse(w, s, MouseEvent.MOUSE_PRESSED, button, down, 1); return 0; });
        Thread.sleep(50);
        onUi(() -> { mouse(w, s, MouseEvent.MOUSE_RELEASED, button, 0, 1); return 0; });
    }

    static void key(Window w, int code, char ch, int mods) throws Exception {
        onUi(() -> {
            Component c = w.getMostRecentFocusOwner() != null ? w.getMostRecentFocusOwner() : deepest(w, new Point(w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2));
            long t = System.currentTimeMillis();
            KeyboardFocusManager m = KeyboardFocusManager.getCurrentKeyboardFocusManager();
            KeyEvent down = new KeyEvent(c, KeyEvent.KEY_PRESSED, t, mods, code, ch);
            // A real key goes past the app's own listeners first (its shortcuts), and redispatchEvent does not.
            if (code != KeyEvent.VK_UNDEFINED && mods != 0) {
                var get = KeyboardFocusManager.class.getDeclaredMethod("getKeyEventDispatchers"); get.setAccessible(true);
                var all = (java.util.List<?>) get.invoke(m);
                if (all != null) for (Object d : all) if (((KeyEventDispatcher) d).dispatchKeyEvent(down)) return 0;
            }
            if (code != KeyEvent.VK_UNDEFINED) m.redispatchEvent(c, down);
            if (ch != KeyEvent.CHAR_UNDEFINED) m.redispatchEvent(c, new KeyEvent(c, KeyEvent.KEY_TYPED, t, mods, KeyEvent.VK_UNDEFINED, ch));
            if (code != KeyEvent.VK_UNDEFINED) m.redispatchEvent(c, new KeyEvent(c, KeyEvent.KEY_RELEASED, t, mods, code, ch));
            return 0;
        });
    }

    // ---- http

    static String q(String s) {
        if (s == null) return "null";
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) switch (c) {
            case '"' -> b.append("\\\""); case '\\' -> b.append("\\\\"); case '\n' -> b.append("\\n"); case '\r' -> b.append("\\r"); case '\t' -> b.append("\\t");
            default -> { if (c < 32) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
        }
        return b.append('"').toString();
    }

    static void handle(HttpExchange x) throws IOException {
        Map<String, String> a = new HashMap<>();
        String raw = x.getRequestURI().getRawQuery();
        if (raw != null) for (String kv : raw.split("&")) { int i = kv.indexOf('='); if (i > 0) a.put(kv.substring(0, i), URLDecoder.decode(kv.substring(i + 1), StandardCharsets.UTF_8)); }
        String body; int code = 200;
        try { body = run(x.getRequestURI().getPath(), a); }
        catch (Throwable t) { code = 500; Throwable c = t.getCause() != null ? t.getCause() : t; body = "{\"error\":" + q(String.valueOf(c)) + "}"; }
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().add("content-type", "application/json");
        x.sendResponseHeaders(code, b.length); x.getResponseBody().write(b); x.close();
    }

    static Window win(Map<String, String> a) { return windows().get(Integer.parseInt(a.getOrDefault("w", "0"))); }

    static String run(String path, Map<String, String> a) throws Exception {
        switch (path) {
            case "/tree": {
                List<Node> ns = onUi(Agent::tree);
                StringBuilder b = new StringBuilder("[");
                for (Node n : ns) {
                    if (b.length() > 1) b.append(",\n");
                    b.append("{\"w\":").append(n.window).append(",\"role\":").append(q(n.role)).append(",\"name\":").append(q(n.name)).append(",\"desc\":").append(q(n.desc)).append(",\"st\":").append(q(n.states));
                    if (n.at != null) b.append(",\"x\":").append(n.at.x).append(",\"y\":").append(n.at.y).append(",\"cw\":").append(n.at.width).append(",\"ch\":").append(n.at.height);
                    b.append("}");
                }
                return b.append("]").toString();
            }
            case "/windows": {
                return onUi(() -> {
                    StringBuilder b = new StringBuilder("[");
                    for (Window w : windows()) { if (b.length() > 1) b.append(","); b.append("{\"class\":").append(q(w.getClass().getName())).append(",\"title\":").append(q(w instanceof Frame f ? f.getTitle() : w.getName())).append(",\"x\":").append(w.getX()).append(",\"y\":").append(w.getY()).append(",\"cw\":").append(w.getWidth()).append(",\"ch\":").append(w.getHeight()).append("}"); }
                    return b.append("]").toString();
                });
            }
            case "/click": { click(win(a), new Point(Integer.parseInt(a.get("x")), Integer.parseInt(a.get("y"))), Integer.parseInt(a.getOrDefault("b", "1"))); return "{}"; }
            case "/hover": { Window w = win(a); onUi(() -> { mouse(w, new Point(Integer.parseInt(a.get("x")), Integer.parseInt(a.get("y"))), MouseEvent.MOUSE_MOVED, 0, 0, 0); return 0; }); return "{}"; }
            case "/wheel": {
                Window w = win(a); Point s = new Point(Integer.parseInt(a.get("x")), Integer.parseInt(a.get("y")));
                int n = Integer.parseInt(a.get("n"));
                for (int i = 0; i < Math.abs(n); i++) { onUi(() -> { Component c = deepest(w, s); Point p = new Point(s); SwingUtilities.convertPointFromScreen(p, c);
                    c.dispatchEvent(new MouseWheelEvent(c, MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(), 0, p.x, p.y, s.x, s.y, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, Integer.signum(n), Integer.signum(n))); return 0; }); Thread.sleep(40); }
                return "{}";
            }
            case "/type": { for (char c : a.get("text").toCharArray()) { key(win(a), KeyEvent.getExtendedKeyCodeForChar(c), c, Character.isUpperCase(c) ? InputEvent.SHIFT_DOWN_MASK : 0); Thread.sleep(15); } return "{}"; }
            case "/key": { key(win(a), KeyEvent.class.getField("VK_" + a.get("k")).getInt(null), "ENTER".equals(a.get("k")) ? '\n' : KeyEvent.CHAR_UNDEFINED, Integer.parseInt(a.getOrDefault("m", "0"))); return "{}"; }
            case "/place": { Window w = win(a); onUi(() -> { if (w instanceof Frame f) f.setExtendedState(Frame.NORMAL); w.setBounds(Integer.parseInt(a.get("x")), Integer.parseInt(a.get("y")), Integer.parseInt(a.get("cw")), Integer.parseInt(a.get("ch"))); return 0; }); return "{}"; }
            case "/threads": {
                StringBuilder b = new StringBuilder();
                for (var e : Thread.getAllStackTraces().entrySet()) { b.append(e.getKey().getName()).append(' ').append(e.getKey().getState()).append('\n'); for (var f : e.getValue()) b.append("  ").append(f).append('\n'); }
                return "{\"dump\":" + q(b.toString()) + "}";
            }
            case "/health": { long t = System.nanoTime(); onUi(() -> 0); Runtime r = Runtime.getRuntime(); return "{\"uiMs\":" + (System.nanoTime() - t) / 1_000_000 + ",\"heapMb\":" + (r.totalMemory() - r.freeMemory()) / 1048576 + "}"; }
            default: return "{\"error\":\"unknown\"}";
        }
    }
}
