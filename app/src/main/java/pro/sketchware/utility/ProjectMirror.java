package pro.sketchware.utility;

import android.util.Log;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import a.a.a.lC;
import a.a.a.wq;
import pro.sketchware.SketchApplication;

/**
 * Keeps a second copy of every project (project file, data, images, sounds, fonts, icons) in the app's
 * private internal storage. Nothing outside the app (cleaner apps, file managers, storage glitches)
 * can touch that copy. If a project's files vanish from ".maxlogics", they are copied back
 * automatically the next time the project list loads.
 */
public final class ProjectMirror {
    private static final String TAG = "ProjectMirror";
    private static final String[] NAMES = {"list", "data", "images", "sounds", "fonts", "icons"};

    private ProjectMirror() {
    }

    private static File root() {
        return new File(SketchApplication.getContext().getFilesDir(), "project_mirror");
    }

    private static File realDir(String name, String id) {
        switch (name) {
            case "list":
                return new File(wq.c(id));
            case "data":
                return new File(wq.b(id));
            case "images":
                return new File(wq.g(), id);
            case "sounds":
                return new File(wq.t(), id);
            case "fonts":
                return new File(wq.d(), id);
            default:
                return new File(wq.e(), id);
        }
    }

    /** Copies new / changed files of one healthy project into the mirror. Never deletes anything. */
    public static synchronized void mirror(String id) {
        try {
            if (id == null || !id.matches("\\d+")) return;
            if (!lC.hasReadableProject(id)) return; // never mirror a damaged project over a good copy
            for (String name : NAMES) {
                File src = realDir(name, id);
                if (src.isDirectory()) {
                    copyChanged(src, new File(new File(root(), id), name));
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "mirror failed for " + id + ": " + t);
        }
    }

    /** Forget a project that the user deleted on purpose. */
    public static synchronized void delete(String id) {
        try {
            if (id == null || !id.matches("\\d+")) return;
            deleteTree(new File(root(), id));
        } catch (Throwable t) {
            Log.w(TAG, "delete failed for " + id + ": " + t);
        }
    }

    /**
     * Restores every mirrored project whose project file is missing or unreadable in ".maxlogics".
     *
     * @return number of restored projects
     */
    public static synchronized int restoreMissing() {
        int restored = 0;
        File[] ids = root().listFiles();
        if (ids == null) return 0;
        for (File idDir : ids) {
            String id = idDir.getName();
            if (!idDir.isDirectory() || !id.matches("\\d+")) continue;
            try {
                if (lC.hasReadableProject(id)) continue;
                Thread.sleep(300); // make sure it is not just a temporary read problem
                if (lC.hasReadableProject(id)) continue;

                File mirrorProject = new File(new File(idDir, "list"), "project");
                if (!mirrorProject.isFile() || mirrorProject.length() == 0) continue;

                for (String name : NAMES) {
                    File src = new File(idDir, name);
                    if (src.isDirectory()) {
                        restoreTree(src, realDir(name, id), "list".equals(name));
                    }
                }
                restored++;
                Log.w(TAG, "Restored project " + id + " from internal backup");
            } catch (Throwable t) {
                Log.w(TAG, "restore failed for " + id + ": " + t);
            }
        }
        return restored;
    }

    private static void copyChanged(File src, File dst) throws Exception {
        if (src.isDirectory()) {
            File[] children = src.listFiles();
            if (children == null) return;
            if (!dst.exists() && !dst.mkdirs()) return;
            for (File c : children) {
                copyChanged(c, new File(dst, c.getName()));
            }
            return;
        }
        if (src.getName().endsWith(".tmp")) return;
        if (dst.exists() && dst.length() == src.length() && dst.lastModified() >= src.lastModified()) return;
        Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
        //noinspection ResultOfMethodCallIgnored
        dst.setLastModified(src.lastModified());
    }

    private static void restoreTree(File src, File dst, boolean overwriteProjectFile) throws Exception {
        if (src.isDirectory()) {
            File[] children = src.listFiles();
            if (children == null) return;
            if (!dst.exists() && !dst.mkdirs()) return;
            for (File c : children) {
                restoreTree(c, new File(dst, c.getName()), overwriteProjectFile);
            }
            return;
        }
        boolean forced = overwriteProjectFile && src.getName().equals("project");
        if (!forced && dst.exists() && dst.length() > 0) return; // fill gaps only, never overwrite existing data
        File parent = dst.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) return;
        Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static void deleteTree(File f) {
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) deleteTree(c);
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
