package pro.sketchware.coins;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.concurrent.CopyOnWriteArrayList;

import pro.sketchware.SketchApplication;

/** Local copy of the logged-in account (token + last known coin balance). */
public final class AccountStore {
    public interface Listener {
        void onCoinsChanged(int coins);
    }

    private static final String PREFS = "max_account";
    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private AccountStore() {
    }

    private static SharedPreferences sp() {
        return SketchApplication.getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isLoggedIn() {
        return !getToken().isEmpty();
    }

    public static String getToken() {
        return sp().getString("token", "");
    }

    public static String getUsername() {
        return sp().getString("username", "");
    }

    public static int getCoins() {
        return sp().getInt("coins", 0);
    }

    public static void save(String username, String token, int coins) {
        sp().edit().putString("username", username).putString("token", token).putInt("coins", coins).apply();
        notifyCoins(coins);
    }

    public static void setCoins(int coins) {
        sp().edit().putInt("coins", coins).apply();
        notifyCoins(coins);
    }

    public static void clear() {
        sp().edit().clear().apply();
    }

    public static void addListener(Listener l) {
        if (!LISTENERS.contains(l)) LISTENERS.add(l);
    }

    public static void removeListener(Listener l) {
        LISTENERS.remove(l);
    }

    private static void notifyCoins(int coins) {
        for (Listener l : LISTENERS) l.onCoinsChanged(coins);
    }
}
