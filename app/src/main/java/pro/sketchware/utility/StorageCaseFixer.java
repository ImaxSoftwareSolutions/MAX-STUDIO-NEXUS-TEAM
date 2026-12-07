package pro.sketchware.utility;

import android.os.Environment;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * The app reads its data from /storage/emulated/0/.maxlogics (lowercase). Projects that live in a
 * differently-cased folder such as ".MaxLogics" are invisible to the app on case-sensitive storage,
 * so they "disappear". This moves/merges such folders into ".maxlogics". Nothing is ever deleted
 * except directories that are empty after the move.
 */
public final class StorageCaseFixer {
    private static final String TAG = "StorageCaseFixer";
    private static final String TARGET = ".maxlogics";

    private StorageCaseFixer() {
    }

    public static synchronized void fix() {
        try {
            File root = Environment.getExternalStorageDirectory();
            String[] names = root.list();
            if (names == null) return;

            boolean hasExact = false;
            List<String> variants = new ArrayList<>();
            for (String n : names) {
                if (n.equals(TARGET)) hasExact = true;
                else if (n.equalsIgnoreCase(TARGET)) variants.add(n);
            }

            File target = new File(root, TARGET);
            for (String v : variants) {
                File src = new File(root, v);
                if (!src.isDirectory()) continue;

                if (!hasExact) {
                    // Simple case: only the wrongly-cased folder exists -> rename it (two steps so
                    // it also works on case-insensitive file systems).
                    File tmp = new File(root, TARGET + "_tmp_" + System.currentTimeMillis());
                    if (src.renameTo(tmp)) {
                        if (tmp.renameTo(target)) {
                            hasExact = true;
                            Log.i(TAG, "Renamed " + v + " -> " + TARGET);
                            continue;
                        }
                        tmp.renameTo(src); // roll back
                    }
                    // rename failed. If both names point at the same folder there is nothing to merge.
                    if (target.exists()) continue;
                    continue;
                }

                if (isSameFolder(src, target)) continue;
                merge(src, target);
                deleteEmptyDirs(src);
                Log.i(TAG, "Merged " + v + " into " + TARGET);
            }
        } catch (Throwable t) {
            Log.e(TAG, "fix failed", t);
        }
    }

    private static boolean isSameFolder(File a, File b) {
        try {
            return a.getCanonicalPath().equals(b.getCanonicalPath());
        } catch (IOException e) {
            return true; // be safe: do not touch anything
        }
    }

    private static void merge(File src, File dst) {
        if (src.isDirectory()) {
            if (!dst.exists() && !dst.mkdirs()) return;
            File[] children = src.listFiles();
            if (children == null) return;
            for (File c : children) merge(c, new File(dst, c.getName()));
            return;
        }
        // file
        if (dst.exists()) {
            if (src.lastModified() <= dst.lastModified()) return; // keep the newer copy already in place
            if (!dst.delete()) return;
        }
        File parent = dst.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) return;
        if (src.renameTo(dst)) return;
        try {
            Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
            //noinspection ResultOfMethodCallIgnored
            src.delete();
        } catch (IOException e) {
            Log.e(TAG, "copy failed: " + src, e);
        }
    }

    private static boolean deleteEmptyDirs(File dir) {
        File[] children = dir.listFiles();
        if (children != null) {
            for (File c : children) {
                if (c.isDirectory()) deleteEmptyDirs(c);
            }
        }
        String[] left = dir.list();
        return (left == null || left.length == 0) && dir.delete();
    }
}
