package a.a.a;

import android.content.Context;
import android.util.Log;

import pro.sketchware.SketchApplication;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;

public class lC {
    public static DB a;

    public static ArrayList<HashMap<String, Object>> a() {
        ArrayList<HashMap<String, Object>> arrayList = new ArrayList<>();
        File[] listFiles = new File(wq.n()).listFiles();
        if (listFiles == null) {
            return arrayList;
        }
        for (File file : listFiles) {
            HashMap<String, Object> project = loadProjectDir(file);
            if (project != null) {
                arrayList.add(project);
            }
        }
        return arrayList;
    }

    /**
     * True when the project folder still contains projects (or cannot be listed right now) although
     * loading returned nothing, i.e. loading probably failed temporarily and the old list must be kept.
     */
    public static boolean isProjectListSuspicious() {
        File dir = new File(wq.n());
        if (!dir.exists()) return false;
        File[] files = dir.listFiles();
        if (files == null) return true;
        for (File f : files) {
            if (new File(f, "project").exists()) return true;
        }
        return false;
    }

    /** True if the project file (or its backup copy) of this project can be read. */
    public static boolean hasReadableProject(String id) {
        File dir = new File(wq.c(id));
        for (String name : new String[]{"project", "project.bak"}) {
            HashMap<String, Object> m = decodeProjectFile(new File(dir, name));
            if (m != null && id.equals(yB.c(m, "sc_id"))) return true;
        }
        return false;
    }

    private static HashMap<String, Object> decodeProjectFile(File file) {
        try {
            if (!file.isFile()) return null;
            oB oBVar = new oB();
            byte[] raw = oBVar.h(file.getAbsolutePath());
            if (raw == null) return null;
            return vB.a(oBVar.a(raw));
        } catch (Throwable t) {
            Log.w("lC", "Cannot read " + file + ": " + t);
            return null;
        }
    }

    /** Loads one project folder. Restores the project file from its backup (or rebuilds it) when it is damaged. */
    private static HashMap<String, Object> loadProjectDir(File dir) {
        if (!dir.isDirectory()) return null;
        String id = dir.getName();
        File project = new File(dir, "project");
        File bak = new File(dir, "project.bak");
        if (!project.exists() && !bak.exists()) return null; // not a project folder

        HashMap<String, Object> map = decodeProjectFile(project);
        if (map != null) {
            if (!id.equals(yB.c(map, "sc_id"))) return null;
            if (!bak.exists()) backupProjectFile(dir);
            return map;
        }

        // main file empty / unreadable: try the backup copy
        HashMap<String, Object> fromBackup = decodeProjectFile(bak);
        if (fromBackup != null && id.equals(yB.c(fromBackup, "sc_id"))) {
            try {
                File tmp = new File(dir, "project.restore.tmp");
                Files.copy(bak.toPath(), tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
                if (!tmp.renameTo(project)) tmp.delete();
            } catch (Throwable t) {
                Log.w("lC", "Restoring project file failed for " + id + ": " + t);
            }
            return fromBackup;
        }

        return rebuildProject(dir, id, project);
    }

    private static void backupProjectFile(File dir) {
        try {
            File src = new File(dir, "project");
            if (!src.isFile() || src.length() == 0) return;
            File tmp = new File(dir, "project.bak.tmp");
            Files.copy(src.toPath(), tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
            if (!tmp.renameTo(new File(dir, "project.bak"))) tmp.delete();
        } catch (Throwable t) {
            Log.w("lC", "Backing up project file failed: " + t);
        }
    }

    /**
     * Last resort for projects whose project file is empty/corrupt and that have no backup: the project's
     * data folder still exists, so a minimal project file is created and the project shows up again.
     * A damaged non-empty file is kept as "project.corrupt".
     */
    private static HashMap<String, Object> rebuildProject(File dir, String id, File project) {
        try {
            if (!id.matches("\\d+")) return null;
            if (!new File(wq.b(id)).isDirectory() && !new File(wq.d(id)).isDirectory()) return null;
            if (project.exists()) {
                // never touch a file that was written moments ago (a save may be running)
                if (System.currentTimeMillis() - project.lastModified() < 10_000) return null;
                if (project.length() > 0) {
                    Thread.sleep(400);
                    if (decodeProjectFile(project) != null) return null; // was only a temporary read problem
                    project.renameTo(new File(dir, "project.corrupt"));
                }
            }
            HashMap<String, Object> map = new HashMap<>();
            map.put("sc_id", id);
            map.put("my_sc_pkg_name", "com.my.recovered" + id);
            map.put("my_ws_name", "RecoveredProject" + id);
            map.put("my_app_name", "Recovered project " + id);
            map.put("my_sc_reg_dt", new nB().a("yyyyMMddHHmmss"));
            map.put("custom_icon", false);
            map.put("isIconAdaptive", false);
            map.put("sc_ver_code", "1");
            map.put("sc_ver_name", "1.0");
            map.put("sketchware_ver", GB.d(SketchApplication.getContext()));
            oB oBVar = new oB();
            oBVar.a(project.getAbsolutePath(), oBVar.d(vB.a(map)));
            backupProjectFile(dir);
            Log.w("lC", "Rebuilt damaged project file of project " + id);
            return map;
        } catch (Throwable t) {
            Log.w("lC", "Rebuilding project " + id + " failed: " + t);
            return null;
        }
    }

    public static HashMap<String, Object> a(String str) {
        for (HashMap<String, Object> stringObjectHashMap : a()) {
            if (yB.c(stringObjectHashMap, "my_sc_pkg_name").equals(str) && yB.b(stringObjectHashMap, "proj_type") == 1) {
                return stringObjectHashMap;
            }
        }
        return null;
    }

    public static void a(Context context, String str) {
        pro.sketchware.utility.ProjectMirror.delete(str); // user deleted it on purpose: drop the internal backup too
        File file = new File(wq.c(str));
        if (file.exists()) {
            oB oBVar = new oB();
            oBVar.a(file);
            oBVar.b(wq.d(str));
            StringBuilder stringBuilder = new StringBuilder();
            stringBuilder.append(wq.g());
            stringBuilder.append(File.separator);
            stringBuilder.append(str);
            oBVar.b(stringBuilder.toString());
            stringBuilder = new StringBuilder();
            stringBuilder.append(wq.t());
            stringBuilder.append(File.separator);
            stringBuilder.append(str);
            oBVar.b(stringBuilder.toString());
            stringBuilder = new StringBuilder();
            stringBuilder.append(wq.d());
            stringBuilder.append(File.separator);
            stringBuilder.append(str);
            oBVar.b(stringBuilder.toString());
            stringBuilder = new StringBuilder();
            stringBuilder.append(wq.e());
            stringBuilder.append(File.separator);
            stringBuilder.append(str);
            oBVar.b(stringBuilder.toString());
            oBVar.b(wq.b(str));
            oBVar.b(wq.a(str));
            stringBuilder = new StringBuilder();
            stringBuilder.append("D01_");
            stringBuilder.append(str);
            new DB(context, stringBuilder.toString()).a();
            stringBuilder = new StringBuilder();
            stringBuilder.append("D02_");
            stringBuilder.append(str);
            new DB(context, stringBuilder.toString()).a();
            stringBuilder = new StringBuilder();
            stringBuilder.append("D03_");
            stringBuilder.append(str);
            new DB(context, stringBuilder.toString()).a();
            stringBuilder = new StringBuilder();
            stringBuilder.append("D04_");
            stringBuilder.append(str);
            new DB(context, stringBuilder.toString()).a();
        }
    }

    public static void a(Context context, boolean z) {
        if (a == null) {
            a = new DB(context, "P15");
        }
    }

    public static void a(String str, HashMap<String, Object> hashMap) {
        File file = new File(wq.n());
        if (!file.exists()) {
            file.mkdirs();
        }
        str = wq.c(str);
        str = str + File.separator + "project";
        String a = vB.a(hashMap);
        oB oBVar = new oB();
        try {
            oBVar.a(str, oBVar.d(a));
            backupProjectFile(new File(str).getParentFile());
        } catch (Throwable e) {
            Log.e("ERROR", e.getMessage(), e);
        }
    }

    public static String b() {
        int parseInt = Integer.parseInt("600") + 1;
        for (HashMap<String, Object> stringObjectHashMap : a()) {
            parseInt = Math.max(parseInt, Integer.parseInt(yB.c(stringObjectHashMap, "sc_id")) + 1);
        }
        return String.valueOf(parseInt);
    }

    public static HashMap<String, Object> b(String str) {
        Throwable e;
        oB oBVar = new oB();
        HashMap<String, Object> hashMap = null;
        try {
            String c = wq.c(str);
            if (!new File(c).exists()) {
                return null;
            }
            String path = c + File.separator + "project";
            HashMap<String, Object> a = vB.a(oBVar.a(oBVar.h(path)));
            try {
                return !yB.c(a, "sc_id").equals(str) ? null : a;
            } catch (Exception e2) {
                e = e2;
                hashMap = a;
                Log.e("ERROR", e.getMessage(), e);
                return hashMap;
            }
        } catch (Exception e3) {
            e = e3;
            Log.e("ERROR", e.getMessage(), e);
            return hashMap;
        }
    }

    public static void b(String str, HashMap<String, Object> hashMap) {
        File file = new File(wq.c(str));
        if (file.exists()) {
            String path = file + File.separator + "project";
            oB fileUtil = new oB();
            try {
                HashMap<String, Object> a = vB.a(fileUtil.a(fileUtil.h(path)));
                if (yB.c(a, "sc_id").equals(str)) {
                    if (hashMap.containsKey("isIconAdaptive")) {
                        a.put("isIconAdaptive", hashMap.get("isIconAdaptive"));
                    }
                    if (hashMap.containsKey("custom_icon")) {
                        a.put("custom_icon", hashMap.get("custom_icon"));
                    }
                    a.put("my_sc_pkg_name", hashMap.get("my_sc_pkg_name"));
                    a.put("my_ws_name", hashMap.get("my_ws_name"));
                    a.put("my_app_name", hashMap.get("my_app_name"));
                    a.put("sc_ver_code", hashMap.get("sc_ver_code"));
                    a.put("sc_ver_name", hashMap.get("sc_ver_name"));
                    a.put("sketchware_ver", hashMap.get("sketchware_ver"));
                    a.put("color_accent", hashMap.get("color_accent"));
                    a.put("color_primary", hashMap.get("color_primary"));
                    a.put("color_primary_dark", hashMap.get("color_primary_dark"));
                    a.put("color_control_highlight", hashMap.get("color_control_highlight"));
                    a.put("color_control_normal", hashMap.get("color_control_normal"));
                    fileUtil.a(path, fileUtil.d(vB.a(a)));
                    backupProjectFile(file);
                }
            } catch (Throwable e) {
                Log.e("DEBUG", e.getMessage(), e);
            }
        }
    }

    public static String c() {
        ArrayList<HashMap<String, Object>> var0 = a();
        ArrayList<Integer> projectIndices = new ArrayList<>();

        for (HashMap<String, Object> stringObjectHashMap : var0) {
            String workspaceName = yB.c(stringObjectHashMap, "my_ws_name");
            if (workspaceName.equals("NewProject")) {
                projectIndices.add(1);
            } else if (workspaceName.indexOf("NewProject") == 0) {
                try {
                    projectIndices.add(Integer.parseInt(workspaceName.substring(10)));
                } catch (Exception ignored) {
                }
            }
        }

        projectIndices.sort(new IntegerComparator());
        int var3 = 0;

        for (int nextProjectIndex : projectIndices) {
            int var5 = var3 + 1;
            if (nextProjectIndex == var5) {
                var3 = var5;
            } else {
                if (nextProjectIndex == var3) {
                    continue;
                }
                break;
            }
        }

        if (var3 == 0) {
            return "NewProject";
        } else {
            return "NewProject" + (var3 + 1);
        }
    }

    public static void d() {
        for (String str : a.c().keySet()) {
            a(str, a.g(str));
        }
        a.a();
    }

    private static class IntegerComparator implements Comparator<Integer> {

        @Override
        public int compare(Integer first, Integer second) {
            return first.compareTo(second);
        }
    }
}
