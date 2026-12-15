package com.crazycoins.app;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;

import android.os.CancellationSignal;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;
import java.util.concurrent.Executor;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private CredentialManager credentialManager;

    private LinearLayout root, content;
    private EditText nameInput, emailInput, passwordInput;
    private TextView message;
    private boolean signupMode = false;

    private final int BG = Color.rgb(12, 18, 36);
    private final int CARD = Color.rgb(25, 35, 59);
    private final int GOLD = Color.rgb(245, 184, 65);
    private final int WHITE = Color.WHITE;
    private final int MUTED = Color.rgb(170, 183, 205);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        credentialManager = CredentialManager.create(getBaseContext());

        FirebaseUser user = auth.getCurrentUser();

        if (user != null && user.isEmailVerified()) {
            showDashboard(user);
        } else {
            if (user != null) auth.signOut();
            showAuth();
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private void baseScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(24), dp(20), dp(24), dp(20));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);

        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(root);
    }

    private void showAuth() {
        baseScreen();

        TextView logo = text("CC", 34, BG, true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(shape(GOLD, 22));

        LinearLayout.LayoutParams logoParams =
            new LinearLayout.LayoutParams(dp(76), dp(76));
        logoParams.gravity = Gravity.CENTER;
        logoParams.bottomMargin = dp(18);
        content.addView(logo, logoParams);

        TextView title = text("CRAZY COINS", 27, WHITE, true);
        title.setGravity(Gravity.CENTER);
        content.addView(title);

        TextView subtitle = text(
            "Complete tasks. Earn rewards.",
            14, MUTED, false
        );
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(8), 0, dp(28));
        content.addView(subtitle);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(22), dp(20), dp(22));
        card.setBackground(shape(CARD, 20));

        content.addView(card, new LinearLayout.LayoutParams(-1, -2));

        TextView heading = text(
            signupMode ? "Create account" : "Welcome back",
            22, WHITE, true
        );
        card.addView(heading);

        TextView desc = text(
            signupMode ? "Join Crazy Coins today" : "Login to your account",
            13, MUTED, false
        );
        desc.setPadding(0, dp(6), 0, dp(20));
        card.addView(desc);

        nameInput = null;

        if (signupMode) {
            nameInput = field("Your name", false);
            card.addView(nameInput, fieldParams());
        }

        emailInput = field("Email address", false);
        emailInput.setInputType(
            android.text.InputType.TYPE_CLASS_TEXT |
            android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        );
        card.addView(emailInput, fieldParams());

        passwordInput = field("Password (minimum 6 characters)", true);
        card.addView(passwordInput, fieldParams());

        message = text("", 13, GOLD, false);
        message.setPadding(0, dp(8), 0, dp(8));
        card.addView(message);

        Button action = button(
            signupMode ? "CREATE ACCOUNT" : "LOGIN"
        );
        card.addView(action, buttonParams());

        action.setOnClickListener(v -> {
            if (signupMode) signup();
            else login();
        });

        if (!signupMode) {
            Button googleButton = button("CONTINUE WITH GOOGLE");
            googleButton.setTextColor(WHITE);
            googleButton.setBackground(shape(BG, 12));
            card.addView(googleButton, buttonParams());
            googleButton.setOnClickListener(v -> signInWithGoogle());
            TextView forgot = text("Forgot password?", 14, GOLD, true);
            forgot.setGravity(Gravity.CENTER);
            forgot.setPadding(0, dp(18), 0, dp(12));
            card.addView(forgot);

            forgot.setOnClickListener(v -> resetPassword());
        }

        TextView toggle = text(
            signupMode
                ? "Already have an account? Login"
                : "New here? Create an account",
            14, WHITE, true
        );
        toggle.setGravity(Gravity.CENTER);
        toggle.setPadding(0, dp(22), 0, dp(8));
        content.addView(toggle);

        toggle.setOnClickListener(v -> {
            signupMode = !signupMode;
            showAuth();
        });

        TextView footer = text(
            "Secure account access",
            12, MUTED, false
        );
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(24), 0, 0);
        content.addView(footer);
    }

    private EditText field(String hint, boolean password) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextColor(WHITE);
        e.setHintTextColor(MUTED);
        e.setHint(hint);
        e.setTextSize(14);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setBackground(shape(BG, 12));

        if (password) {
            e.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            );
        }
        return e;
    }

    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(-1, dp(52));
        p.bottomMargin = dp(13);
        return p;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(BG);
        b.setTextSize(14);
        b.setTypeface(null, Typeface.BOLD);
        b.setAllCaps(false);
        b.setBackground(shape(GOLD, 12));
        return b;
    }

    private LinearLayout.LayoutParams buttonParams() {
        LinearLayout.LayoutParams p =
            new LinearLayout.LayoutParams(-1, dp(54));
        p.topMargin = dp(8);
        return p;
    }

    private void signup() {
        String name = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (name.isEmpty() || email.isEmpty() || password.length() < 6) {
            message.setText("Enter your name, valid email and password (6+ characters).");
            return;
        }

        setLoading(true, "Creating account...");

        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this, task -> {
                if (!task.isSuccessful()) {
                    setLoading(false, task.getException().getMessage());
                    return;
                }

                FirebaseUser user = auth.getCurrentUser();

                if (user == null) {
                    setLoading(false, "Account created. Please login.");
                    return;
                }

                Map<String, Object> profile = new HashMap<>();
                profile.put("username", name);
                profile.put("email", user.getEmail());
                profile.put("createdAt", FieldValue.serverTimestamp());

                String uid = user.getUid();

                db.collection("users").document(uid)
                    .set(profile)
                    .addOnSuccessListener(result -> {
                        user.sendEmailVerification()
                            .addOnCompleteListener(mailTask -> {
                                auth.signOut();
                                signupMode = false;
                                showAuth();

                                if (mailTask.isSuccessful()) {
                                    message.setText(
                                        "Account created! Verify your email, then login."
                                    );
                                } else {
                                    message.setText(
                                        "Account created. Login and request verification email."
                                    );
                                }
                            });
                    })
                    .addOnFailureListener(e -> {
                        setLoading(false,
                            "Profile save failed: " + e.getMessage());
                    });
            });
    }

    private void login() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (email.isEmpty() || password.isEmpty()) {
            message.setText("Enter email and password.");
            return;
        }

        setLoading(true, "Logging in...");

        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this, task -> {
                if (!task.isSuccessful()) {
                    setLoading(false, "Login failed: " +
                        task.getException().getMessage());
                    return;
                }

                FirebaseUser user = auth.getCurrentUser();

                if (user != null && !user.isEmailVerified()) {
                    user.sendEmailVerification();
                    auth.signOut();
                    setLoading(false,
                        "Please verify your email. Verification email sent.");
                    return;
                }

                if (user != null) showDashboard(user);
            });
    }

    private void signInWithGoogle() {
        setLoading(true, "Opening Google account chooser...");

        GetGoogleIdOption googleOption =
            new GetGoogleIdOption.Builder()
                .setServerClientId(getString(R.string.default_web_client_id))
                .setFilterByAuthorizedAccounts(false)
                .build();

        GetCredentialRequest request =
            new GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build();

        Executor executor = ContextCompat.getMainExecutor(this);

        credentialManager.getCredentialAsync(
            this,
            request,
            new CancellationSignal(),
            executor,
            new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                @Override
                public void onResult(GetCredentialResponse result) {
                    handleGoogleCredential(result.getCredential());
                }

                @Override
                public void onError(GetCredentialException e) {
                    setLoading(false,
                        "Google sign-in failed: " + e.getMessage());
                }
            }
        );
    }

    private void handleGoogleCredential(Credential credential) {
        if (!(credential instanceof CustomCredential) ||
            !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                .equals(credential.getType())) {
            setLoading(false, "Google account credential was not returned.");
            return;
        }

        try {
            GoogleIdTokenCredential googleCredential =
                GoogleIdTokenCredential.createFrom(
                    ((CustomCredential) credential).getData()
                );

            AuthCredential firebaseCredential =
                GoogleAuthProvider.getCredential(
                    googleCredential.getIdToken(), null
                );

            auth.signInWithCredential(firebaseCredential)
                .addOnCompleteListener(this, task -> {
                    if (!task.isSuccessful()) {
                        setLoading(false, "Firebase Google login failed: " +
                            (task.getException() == null
                                ? "Unknown error"
                                : task.getException().getMessage()));
                        return;
                    }

                    FirebaseUser user = auth.getCurrentUser();
                    if (user == null) {
                        setLoading(false, "Google login completed, but user was not found.");
                        return;
                    }

                    saveGoogleProfileAndOpenDashboard(user);
                });

        } catch (GoogleIdTokenParsingException e) {
            setLoading(false, "Could not read Google account. Please try again.");
        }
    }

    private void saveGoogleProfileAndOpenDashboard(FirebaseUser user) {
        String uid = user.getUid();

        db.collection("users").document(uid).get()
            .addOnSuccessListener(snapshot -> {
                if (snapshot.exists()) {
                    showDashboard(user);
                    return;
                }

                String username = user.getDisplayName();
                if (username == null || username.trim().isEmpty()) {
                    username = user.getEmail() == null
                        ? "User"
                        : user.getEmail().split("@")[0];
                }

                Map<String, Object> profile = new HashMap<>();
                profile.put("username", username);
                profile.put("email", user.getEmail());
                profile.put("createdAt", FieldValue.serverTimestamp());

                db.collection("users").document(uid).set(profile)
                    .addOnSuccessListener(v -> showDashboard(user))
                    .addOnFailureListener(e -> {
                        setLoading(false,
                            "Profile save failed: " + e.getMessage());
                    });
            })
            .addOnFailureListener(e -> {
                setLoading(false,
                    "Could not load your profile: " + e.getMessage());
            });
    }

    private void resetPassword() {
        String email = emailInput.getText().toString().trim();

        if (email.isEmpty()) {
            message.setText("Enter your email address first.");
            return;
        }

        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener(v ->
                message.setText("Password reset email sent."))
            .addOnFailureListener(e ->
                message.setText(e.getMessage()));
    }

    private void setLoading(boolean loading, String msg) {
        if (message != null) message.setText(msg);
    }

    private void showDashboard(FirebaseUser user) {
        baseScreen();

        TextView title = text("CRAZY COINS", 27, GOLD, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(35), 0, dp(25));
        content.addView(title);

        TextView welcome = text(
            "Welcome, " + user.getDisplayName(),
            21, WHITE, true
        );
        welcome.setGravity(Gravity.CENTER);
        content.addView(welcome);

        TextView email = text(user.getEmail(), 14, MUTED, false);
        email.setGravity(Gravity.CENTER);
        email.setPadding(0, dp(12), 0, dp(25));
        content.addView(email);

        boolean admin = "peeyushmalik601@gmail.com".equalsIgnoreCase(
            user.getEmail()
        );

        TextView role = text(
            admin ? "ADMIN ACCOUNT" : "USER ACCOUNT",
            14, admin ? GOLD : WHITE, true
        );
        role.setGravity(Gravity.CENTER);
        role.setBackground(shape(CARD, 14));
        role.setPadding(dp(22), dp(18), dp(22), dp(18));
        content.addView(role, new LinearLayout.LayoutParams(-1, -2));

        TextView info = text(
            "Your account is connected to Firebase.",
            14, MUTED, false
        );
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, dp(25), 0, dp(25));
        content.addView(info);

        Button logout = button("LOG OUT");
        content.addView(logout, buttonParams());

        logout.setOnClickListener(v -> {
            auth.signOut();
            signupMode = false;
            showAuth();
        });
    }
}
