package fr.lecandy.horamix;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Recherche des morceaux dans un dossier et tous ses sous-dossiers. */
final class Library {
    private Library() {}

    private static final String[] EXT = {".mp3", ".m4a", ".aac", ".ogg", ".oga", ".flac", ".wav", ".mp4", ".3gp", ".mka"};
    private static final Map<String, List<File>> cache = new HashMap<>();

    static boolean isAudio(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (String e : EXT) if (n.endsWith(e)) return true;
        return false;
    }

    /** Liste (mise en cache) de tous les morceaux du dossier. À appeler hors du fil principal. */
    static List<File> load(String folder) {
        synchronized (cache) {
            List<File> l = cache.get(folder);
            if (l != null) return l;
        }
        List<File> out = new ArrayList<>();
        collect(new File(folder), out, 0);
        Collections.sort(out);
        synchronized (cache) {
            cache.put(folder, out);
        }
        return out;
    }

    /** Nombre de morceaux déjà connu, ou -1 si le dossier n'a pas encore été parcouru. */
    static int cachedCount(String folder) {
        synchronized (cache) {
            List<File> l = cache.get(folder);
            return l == null ? -1 : l.size();
        }
    }

    static void invalidate() {
        synchronized (cache) {
            cache.clear();
        }
    }

    private static void collect(File dir, List<File> out, int depth) {
        if (depth > 25) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            String n = f.getName();
            if (n.startsWith(".")) continue;
            if (f.isDirectory()) collect(f, out, depth + 1);
            else if (isAudio(n)) out.add(f);
        }
    }

    /** Compte les morceaux (récursif), pour l'écran de choix du dossier. */
    static int count(File dir, int depth) {
        if (depth > 25) return 0;
        File[] files = dir.listFiles();
        if (files == null) return 0;
        int n = 0;
        for (File f : files) {
            if (f.getName().startsWith(".")) continue;
            if (f.isDirectory()) n += count(f, depth + 1);
            else if (isAudio(f.getName())) n++;
        }
        return n;
    }

    /** Sous-dossiers visibles, triés par nom. */
    static List<File> subdirs(File dir) {
        List<File> out = new ArrayList<>();
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) if (f.isDirectory() && !f.getName().startsWith(".")) out.add(f);
        }
        Collections.sort(out, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return out;
    }
}
