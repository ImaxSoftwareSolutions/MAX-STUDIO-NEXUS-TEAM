package pro.sketchware.coins;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import pro.sketchware.R;

/** Talks to the PHP + MySQL backend (maxstudio/api/*.php). Callbacks run on the main thread. */
public final class CoinApi {
    public interface Callback {
        void onResult(boolean ok, JSONObject json, String error);
    }

    private static final ExecutorService EXEC = Executors.newCachedThreadPool();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private CoinApi() {
    }

    private static String baseUrl(Context c) {
        String u = c.getString(R.string.link_coin_api).trim();
        return u.endsWith("/") ? u : u + "/";
    }

    public static void register(Context c, String username, String password, Callback cb) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("username", username);
        p.put("password", password);
        post(c, "register.php", p, cb);
    }

    public static void login(Context c, String username, String password, Callback cb) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("username", username);
        p.put("password", password);
        post(c, "login.php", p, cb);
    }

    public static void fetchCoins(Context c, Callback cb) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("token", AccountStore.getToken());
        post(c, "coins.php", p, cb);
    }

    public static void addCoin(Context c, String reason, Callback cb) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("token", AccountStore.getToken());
        p.put("reason", reason);
        post(c, "add_coin.php", p, cb);
    }

    private static void post(Context context, String endpoint, Map<String, String> params, Callback cb) {
        final String url = baseUrl(context) + endpoint;
        EXEC.execute(() -> {
            HttpURLConnection conn = null;
            try {
                StringBuilder body = new StringBuilder();
                for (Map.Entry<String, String> e : params.entrySet()) {
                    if (body.length() > 0) body.append('&');
                    body.append(URLEncoder.encode(e.getKey(), "UTF-8")).append('=')
                            .append(URLEncoder.encode(e.getValue(), "UTF-8"));
                }
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(15000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
                int code = conn.getResponseCode();
                InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String text = is == null ? "" : readAll(is);
                JSONObject json = new JSONObject(text);
                boolean ok = json.optBoolean("ok", false);
                deliver(cb, ok, json, ok ? null : json.optString("error", "Error " + code));
            } catch (Exception e) {
                deliver(cb, false, null, "Network error. Check internet connection.");
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static String readAll(InputStream is) throws Exception {
        try (InputStream in = is; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }

    private static void deliver(Callback cb, boolean ok, JSONObject json, String error) {
        if (cb == null) return;
        MAIN.post(() -> cb.onResult(ok, json, error));
    }
}
