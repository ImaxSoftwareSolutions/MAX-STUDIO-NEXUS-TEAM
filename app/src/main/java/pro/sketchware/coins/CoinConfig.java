package pro.sketchware.coins;

public final class CoinConfig {
    private CoinConfig() {
    }

    /** Your AdMob rewarded ad unit. */
    public static final String ADMOB_REWARDED_UNIT_ID = "ca-app-pub-5520231822477362/8548105550";
    /** Google's official TEST rewarded unit: always fills, never earns money. */
    public static final String ADMOB_TEST_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917";
    /**
     * true = Google test ads (they always show, so you can check the whole flow; NO earnings).
     * Set to false for real ads once your AdMob App ID is in donottranslate.xml.
     */
    public static final boolean ADMOB_TEST_MODE = false;

    public static String rewardedUnitId() {
        return ADMOB_TEST_MODE ? ADMOB_TEST_REWARDED_UNIT_ID : ADMOB_REWARDED_UNIT_ID;
    }

    /** Shows a short toast when an ad fails to initialize / load / show, so the reason is visible. */
    public static final boolean DEBUG_MESSAGES = false;

    /** An ad is shown every 30 minutes. */
    public static final long AD_INTERVAL_MS = 30 * 60 * 1000L;
    /** The user gets a notification this long before the ad. */
    public static final long WARNING_BEFORE_MS = 2 * 60 * 1000L;

    /** Display only. The server decides how many coins are really added (config.php -> COINS_PER_AD). */
    public static final int COINS_PER_AD = 2;

    public static final String REASON_SCHEDULED = "scheduled";
    public static final String REASON_PROJECT_CREATE = "project_create";
    public static final String REASON_PROJECT_OPEN = "project_open";
    public static final String REASON_PROJECT_BACK = "project_back";
}
