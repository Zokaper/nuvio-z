package lab;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.prefs.*;

/** Java preferences in a file per client. The default store is one registry key shared by every Nuvio on the PC, sign-in included. */
public final class FilePreferencesFactory implements PreferencesFactory {
    private static final Node ROOT = new Node(null, "");
    public Preferences userRoot() { return ROOT; }
    public Preferences systemRoot() { return ROOT; }

    static final class Node extends AbstractPreferences {
        private final Path file; private final Properties p = new Properties();
        Node(Node parent, String name) {
            super(parent, name);
            Path base = parent == null ? Path.of(System.getenv("NUVIO_LAB_PREFS")) : parent.file.getParent().resolve(name.replaceAll("[^A-Za-z0-9._-]", "_"));
            file = base.resolve("prefs.properties");
            try { Files.createDirectories(base); if (Files.exists(file)) try (InputStream i = Files.newInputStream(file)) { p.load(i); } } catch (IOException e) { throw new UncheckedIOException(e); }
        }
        private void save() { try (OutputStream o = Files.newOutputStream(file)) { p.store(o, null); } catch (IOException e) { throw new UncheckedIOException(e); } }
        protected void putSpi(String k, String v) { p.setProperty(k, v); save(); }
        protected String getSpi(String k) { return p.getProperty(k); }
        protected void removeSpi(String k) { p.remove(k); save(); }
        protected void removeNodeSpi() { p.clear(); save(); }
        protected String[] keysSpi() { return p.stringPropertyNames().toArray(new String[0]); }
        protected String[] childrenNamesSpi() { File[] d = file.getParent().toFile().listFiles(File::isDirectory); return d == null ? new String[0] : Arrays.stream(d).map(File::getName).toArray(String[]::new); }
        protected AbstractPreferences childSpi(String n) { return new Node(this, n); }
        protected void syncSpi() { } protected void flushSpi() { }
    }
}
