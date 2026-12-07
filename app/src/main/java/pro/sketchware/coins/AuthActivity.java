package pro.sketchware.coins;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import pro.sketchware.R;

/** Create-account / login screen. Opened automatically while no account exists on this device. */
public class AuthActivity extends AppCompatActivity {
    private boolean createMode = true;
    private TextView title;
    private TextView toggle;
    private Button submit;
    private EditText username;
    private EditText password;
    private boolean busy;

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(dp(28), dp(28), dp(28), dp(28));

        title = new TextView(this);
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(6));
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Watch ads and collect coins \uD83E\uDE99");
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, dp(24));
        root.addView(sub);

        username = new EditText(this);
        username.setHint("Username (3-20: a-z, 0-9, _)");
        username.setSingleLine(true);
        username.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        root.addView(username, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        password = new EditText(this);
        password.setHint("Password (min 6 characters)");
        password.setSingleLine(true);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(password, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        submit = new Button(this);
        submit.setOnClickListener(v -> submit());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20);
        root.addView(submit, lp);

        toggle = new TextView(this);
        toggle.setGravity(Gravity.CENTER);
        toggle.setPadding(0, dp(18), 0, dp(8));
        toggle.setTextSize(15);
        toggle.setOnClickListener(v -> {
            createMode = !createMode;
            render();
        });
        root.addView(toggle);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(scroll);

        // No account -> the user must not skip this screen.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                moveTaskToBack(true);
            }
        });

        render();
    }

    private void render() {
        title.setText(createMode ? "Create account" : "Login");
        submit.setText(createMode ? "Create account" : "Login");
        toggle.setText(createMode ? "Already have an account? Login" : "New here? Create account");
    }

    private void submit() {
        if (busy) return;
        String u = username.getText().toString().trim();
        String p = password.getText().toString();
        if (u.length() < 3) {
            Toast.makeText(this, "Username is too short", Toast.LENGTH_SHORT).show();
            return;
        }
        if (p.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return;
        }
        busy = true;
        submit.setEnabled(false);
        submit.setText("Please wait...");

        CoinApi.Callback cb = (ok, json, error) -> {
            busy = false;
            submit.setEnabled(true);
            render();
            if (!ok || json == null) {
                Toast.makeText(this, error != null ? error : "Failed", Toast.LENGTH_LONG).show();
                return;
            }
            AccountStore.save(json.optString("username", u), json.optString("token"), json.optInt("coins", 0));
            Toast.makeText(this, "Welcome " + json.optString("username", u) + "!", Toast.LENGTH_SHORT).show();
            finish();
        };
        if (createMode) CoinApi.register(this, u, p, cb);
        else CoinApi.login(this, u, p, cb);
    }
}
