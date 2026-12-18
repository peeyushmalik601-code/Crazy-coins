package com.crazycoins.app;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.*;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.ListenerRegistration;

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
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import java.util.concurrent.Executor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;

public class MainActivity extends Activity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private ListenerRegistration notificationListener;
    private final Set<String> popupSeenIds = new HashSet<>();
    private final List<com.google.firebase.firestore.DocumentSnapshot>
        popupQueue = new ArrayList<>();
    private boolean popupShowing = false;

    private CredentialManager credentialManager;

    private LinearLayout root, content;
    private EditText nameInput, emailInput, passwordInput;
    private TextView message;
    private boolean signupMode = false;
    private static final int PICK_SCREENSHOT = 701;
    private String pendingTaskId;
    private String pendingTaskTitle;
    private long pendingReward;

    private int selectedTab = 0;

    private final int BG = Color.rgb(248, 246, 240);
    private final int CARD = Color.rgb(255, 255, 255);
    private final int GOLD = Color.rgb(214, 168, 79);
    private final int WHITE = Color.rgb(41, 41, 41);
    private final int MUTED = Color.rgb(119, 119, 119);

    private void showStartupSplash() {
    LinearLayout splash = new LinearLayout(this);
    splash.setOrientation(LinearLayout.VERTICAL);
    splash.setGravity(Gravity.CENTER);
    splash.setBackgroundColor(BG);
    splash.setPadding(dp(24), dp(24), dp(24), dp(24));

    TextView coin = text("🪙", 58, GOLD, true);
    coin.setGravity(Gravity.CENTER);
    splash.addView(coin);

    TextView brand = text("CRAZY COINS", 29, WHITE, true);
    brand.setGravity(Gravity.CENTER);
    brand.setPadding(0, dp(12), 0, dp(5));
    splash.addView(brand);

    TextView tagline = text("Complete tasks. Earn rewards.", 14, MUTED, false);
    tagline.setGravity(Gravity.CENTER);
    splash.addView(tagline);

    android.widget.ProgressBar progress = new android.widget.ProgressBar(this);
    LinearLayout.LayoutParams progressParams =
        new LinearLayout.LayoutParams(dp(42), dp(42));
    progressParams.gravity = Gravity.CENTER;
    progressParams.topMargin = dp(30);
    splash.addView(progress, progressParams);

    setContentView(splash);
}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);

    getWindow().setStatusBarColor(BG);
    getWindow().setNavigationBarColor(BG);

    auth = FirebaseAuth.getInstance();
    db = FirebaseFirestore.getInstance();
    credentialManager = CredentialManager.create(getBaseContext());

    showStartupSplash();

    new android.os.Handler(android.os.Looper.getMainLooper())
        .postDelayed(() -> {
            FirebaseUser user = auth.getCurrentUser();

            if (user != null && user.isEmailVerified()) {
                showDashboard(user);
            } else {
                if (user != null) auth.signOut();
                showAuth();
            }
        }, 650);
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

        FirebaseUser navUser = auth == null ? null : auth.getCurrentUser();
        if (navUser != null && navUser.isEmailVerified()) {
            addBottomNav(navUser);
        }

        setContentView(root);
    }

    private void addBottomNav(FirebaseUser user) {
    LinearLayout nav = new LinearLayout(this);
    nav.setOrientation(LinearLayout.HORIZONTAL);
    nav.setGravity(Gravity.CENTER);
    nav.setPadding(dp(7), dp(8), dp(7), dp(8));
    nav.setBackground(premiumGlassBackground());
    nav.setElevation(dp(10));

    String[] icons = {"⌂", "▦", "◈", "◷", "●"};
    String[] labels = {"Home", "Tasks", "Wallet", "Activity", "Profile"};

    for (int i = 0; i < labels.length; i++) {
        final int tab = i;
        boolean selected = selectedTab == i;

        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(2), dp(7), dp(2), dp(7));
        item.setBackground(shape(
            selected ? Color.rgb(255, 239, 204) : Color.TRANSPARENT, 16
        ));

        TextView icon = text(icons[i], 21,
            selected ? Color.rgb(157, 108, 28) : Color.rgb(125, 117, 101),
            true);
        icon.setGravity(Gravity.CENTER);
        item.addView(icon);

        TextView label = text(labels[i], 10,
            selected ? Color.rgb(145, 99, 24) : Color.rgb(105, 101, 94),
            selected);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(2), 0, 0);
        item.addView(label);

        LinearLayout.LayoutParams params =
            new LinearLayout.LayoutParams(0, dp(55), 1);
        params.setMargins(dp(2), 0, dp(2), 0);
        nav.addView(item, params);

        item.setOnClickListener(v -> {
            selectedTab = tab;
            switch (tab) {
                case 0: showDashboard(user); break;
                case 1: showTasks(user); break;
                case 2: showWallet(user); break;
                case 3: showMySubmissions(user); break;
                case 4: showProfile(user); break;
            }
        });
    }

    LinearLayout.LayoutParams navParams =
        new LinearLayout.LayoutParams(-1, -2);
    navParams.topMargin = dp(10);
    navParams.bottomMargin = dp(4);
    root.addView(nav, navParams);
}

    private void showTasks(FirebaseUser user) {
        selectedTab = 1;
        baseScreen();

        TextView heading = text("EXPLORE TASKS", 27, Color.rgb(35,43,57), true);
        heading.setPadding(0, dp(18), 0, dp(10));
        content.addView(heading);

        TextView subtitle = text(
            "Complete tasks and submit proof to earn coins.",
            14, MUTED, false);
        subtitle.setPadding(0, 0, 0, dp(22));
        content.addView(subtitle);

        TextView loading = text("Loading available tasks...",
            14, MUTED, false);
        loading.setPadding(0, dp(20), 0, dp(20));
        content.addView(loading);

        db.collection("tasks")
            .whereEqualTo("active", true)
            .get()
            .addOnSuccessListener(snapshot -> {
                content.removeView(loading);

                if (snapshot.isEmpty()) {
                    TextView empty = text(
                        "No active tasks available right now.",
                        15, MUTED, false);
                    empty.setPadding(0, dp(25), 0, dp(25));
                    content.addView(empty);
                    return;
                }

                for (com.google.firebase.firestore.DocumentSnapshot task
                        : snapshot.getDocuments()) {

                    String title = task.getString("title");
                    String description = task.getString("description");
                    String url = task.getString("url");

                    Object rewardValue = task.get("reward");
                    long reward = rewardValue instanceof Number
                        ? ((Number) rewardValue).longValue() : 0;

                    LinearLayout taskCard = new LinearLayout(this);
                    taskCard.setOrientation(LinearLayout.VERTICAL);
                    taskCard.setPadding(
                        dp(18), dp(18), dp(18), dp(18));
                    taskCard.setBackground(premiumGlassBackground());
                    taskCard.setElevation(dp(4));

                    TextView taskTitle = text(
                        title == null ? "Untitled task" : title,
                        19, Color.rgb(35,43,57), true);
                    taskCard.addView(taskTitle);

                    TextView taskDescription = text(
                        description == null
                            ? "Complete this task and submit proof."
                            : description,
                        13, MUTED, false);
                    taskDescription.setPadding(0, dp(9), 0, dp(12));
                    taskCard.addView(taskDescription);

                    TextView rewardText = text(
                        "+" + reward + " COINS",
                        16, Color.rgb(160, 112, 30), true);
                    taskCard.addView(rewardText);

                    if (url != null && !url.trim().isEmpty()) {
                        Button open = button("OPEN TASK");
                        LinearLayout.LayoutParams openParams = buttonParams();
                        openParams.topMargin = dp(14);
                        taskCard.addView(open, openParams);

                        open.setOnClickListener(v -> {
                            try {
                                android.content.Intent intent =
                                    new android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(url));
                                startActivity(intent);
                            } catch (Exception ex) {
                                Toast.makeText(this,
                                    "Unable to open task link",
                                    Toast.LENGTH_SHORT).show();
                            }
                        });
                    }

                    TextView statusLabel = text("Checking status...", 13, MUTED, true);
                    statusLabel.setPadding(0, dp(12), 0, dp(4));
                    taskCard.addView(statusLabel);

                    Button submit = button("SUBMIT PROOF");
                    applyTaskStatus(user, task.getId(), statusLabel, submit);
                    LinearLayout.LayoutParams submitParams = buttonParams();
                    submitParams.topMargin = dp(10);
                    taskCard.addView(submit, submitParams);

                    submit.setOnClickListener(v ->
                        chooseScreenshot(task.getId(),
                            title == null ? "Task" : title, reward));

                    LinearLayout.LayoutParams cardParams =
                        new LinearLayout.LayoutParams(-1, -2);
                    cardParams.bottomMargin = dp(15);
                    content.addView(taskCard, cardParams);
                }
            })
            .addOnFailureListener(e -> {
                loading.setText(
                    "Could not load tasks. Check your connection.");
            });
    }

    private void applyTaskStatus(FirebaseUser user, String taskId,
            TextView statusLabel, Button submitButton) {

        db.collection("submissions")
            .whereEqualTo("userId", user.getUid())
            .whereEqualTo("taskId", taskId)
            .get()
            .addOnSuccessListener(snapshot -> {
                String foundStatus = null;

                for (com.google.firebase.firestore.DocumentSnapshot doc
                        : snapshot.getDocuments()) {
                    String value = doc.getString("status");
                    if ("pending".equalsIgnoreCase(value)) {
                        foundStatus = "pending";
                        break;
                    }
                    if ("approved".equalsIgnoreCase(value)) {
                        foundStatus = "approved";
                    } else if ("rejected".equalsIgnoreCase(value)
                            && foundStatus == null) {
                        foundStatus = "rejected";
                    }
                }

                if ("pending".equals(foundStatus)) {
                    statusLabel.setText("PENDING - WAITING FOR ADMIN");
                    statusLabel.setTextColor(Color.rgb(190, 125, 20));
                    submitButton.setText("PENDING REVIEW");
                    submitButton.setEnabled(false);
                } else if ("approved".equals(foundStatus)) {
                    statusLabel.setText("APPROVED - REWARD CREDITED");
                    statusLabel.setTextColor(Color.rgb(35, 160, 95));
                    submitButton.setText("APPROVED");
                    submitButton.setEnabled(false);
                } else if ("rejected".equals(foundStatus)) {
                    statusLabel.setText("REJECTED - YOU CAN TRY AGAIN");
                    statusLabel.setTextColor(Color.rgb(210, 65, 65));
                    submitButton.setText("RESUBMIT PROOF");
                    submitButton.setEnabled(true);
                } else {
                    statusLabel.setText("NOT SUBMITTED");
                    submitButton.setText("SUBMIT PROOF");
                    submitButton.setEnabled(true);
                }
            })
            .addOnFailureListener(e ->
                statusLabel.setText("Status unavailable. Check connection."));
    }

    private void showLogoutConfirmation() {
        new android.app.AlertDialog.Builder(this)
            .setTitle("Log out?")
            .setMessage("Are you sure you want to log out of Crazy Coins?")
            .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
            .setPositiveButton("Log Out", (dialog, which) -> {
                auth.signOut();
                signupMode = false;
                showAuth();
            })
            .show();
    }

    private void showProfile(FirebaseUser user) {
    selectedTab = 4;
    baseScreen();

    TextView heading = text("MY PROFILE", 25, WHITE, true);
    heading.setGravity(Gravity.CENTER);
    heading.setPadding(0, dp(20), 0, dp(22));
    content.addView(heading);

    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    card.setPadding(dp(22), dp(25), dp(22), dp(25));
    card.setBackground(premiumGlassBackground());
    card.setElevation(dp(5));

    android.widget.ImageView avatar = new android.widget.ImageView(this);
    avatar.setImageResource(R.mipmap.ic_launcher);
    avatar.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);

    LinearLayout.LayoutParams avatarParams =
        new LinearLayout.LayoutParams(dp(88), dp(88));
    avatarParams.gravity = Gravity.CENTER;
    avatarParams.bottomMargin = dp(16);
    card.addView(avatar, avatarParams);

    String username = user.getDisplayName();
    if (username == null || username.trim().isEmpty()) {
        username = user.getEmail() == null
            ? "User" : user.getEmail().split("@")[0];
    }

    TextView name = text(username, 22, WHITE, true);
    name.setGravity(Gravity.CENTER);
    card.addView(name);

    TextView email = text(
        user.getEmail() == null ? "" : user.getEmail(),
        14, MUTED, false
    );
    email.setGravity(Gravity.CENTER);
    email.setPadding(0, dp(8), 0, dp(16));
    card.addView(email);

    TextView verified = text("✓  EMAIL VERIFIED", 13,
        Color.rgb(45, 140, 90), true);
    verified.setGravity(Gravity.CENTER);
    card.addView(verified);

    boolean admin = isCrazyCoinsAdmin(user);
    if (admin) {
        TextView adminBadge = text("★  ADMIN ACCOUNT", 13,
            Color.rgb(160, 112, 30), true);
        adminBadge.setGravity(Gravity.CENTER);
        adminBadge.setPadding(0, dp(15), 0, 0);
        card.addView(adminBadge);
    }

    content.addView(card, new LinearLayout.LayoutParams(-1, -2));

    TextView section = text("ACCOUNT OPTIONS", 14, MUTED, true);
    section.setPadding(dp(4), dp(24), 0, dp(10));
    content.addView(section);

    Button submissions = button("MY SUBMISSIONS");
    LinearLayout.LayoutParams bp = buttonParams();
    bp.topMargin = dp(5);
    content.addView(submissions, bp);
    submissions.setOnClickListener(v -> showMySubmissions(user));

    if (admin) {
        Button review = button("ADMIN REVIEW");
        content.addView(review, buttonParams());
        review.setOnClickListener(v -> showAdminReview());

        Button allUsers = button("ALL USERS & EARNINGS");
        content.addView(allUsers, buttonParams());
        allUsers.setOnClickListener(v -> showAdminUsers());
    }

    TextView support = text("✉  supportcrazycoins@gmail.com",
        14, Color.rgb(160, 112, 30), true);
    support.setGravity(Gravity.CENTER);
    support.setPadding(0, dp(18), 0, dp(12));
    content.addView(support);
    support.setOnClickListener(v -> openCrazyCoinsSupport());

    Button logout = button("LOG OUT");
    LinearLayout.LayoutParams lp = buttonParams();
    lp.topMargin = dp(15);
    content.addView(logout, lp);
    logout.setOnClickListener(v -> showLogoutConfirmation());
}


    private void showAuth() {
        baseScreen();

        android.widget.ImageView logo =
            new android.widget.ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams lp =
            new LinearLayout.LayoutParams(dp(112), dp(112));
        lp.gravity = Gravity.CENTER;
        lp.bottomMargin = dp(17);
        content.addView(logo,lp);

        TextView title = text("CRAZY COINS",31,Color.rgb(30,40,58),true);
        title.setGravity(Gravity.CENTER);
        content.addView(title);

        TextView subtitle = text("Complete tasks. Earn rewards.",15,MUTED,false);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0,dp(8),0,dp(28));
        content.addView(subtitle);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20),dp(23),dp(20),dp(22));
        card.setBackground(premiumGlassBackground());
        card.setElevation(dp(5));
        content.addView(card,new LinearLayout.LayoutParams(-1,-2));

        TextView heading = text(signupMode ? "Create account" : "Welcome back",
            27,Color.rgb(30,40,58),true);
        card.addView(heading);

        TextView desc = text(signupMode ? "Create your Crazy Coins account" :
            "Login to your account",15,MUTED,false);
        desc.setPadding(0,dp(7),0,dp(22));
        card.addView(desc);

        nameInput = null;
        if (signupMode) {
            nameInput = field("Your name",false);
            card.addView(nameInput,fieldParams());
        }

        emailInput = field("Email address",false);
        emailInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
            android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        card.addView(emailInput,fieldParams());

        passwordInput = field("Password (minimum 6 characters)",true);
        card.addView(passwordInput,fieldParams());

        message = text("",13,GOLD,false);
        card.addView(message);

        Button action = button(signupMode ? "CREATE ACCOUNT" : "LOGIN");
        card.addView(action,buttonParams());
        action.setOnClickListener(v -> {
            if (signupMode) signup();
            else login();
        });

        Button googleButton = button("CONTINUE WITH GOOGLE");
        googleButton.setTextColor(Color.rgb(35,45,60));
        googleButton.setBackground(shape(Color.WHITE,12));
        card.addView(googleButton,buttonParams());
        googleButton.setOnClickListener(v -> signInWithGoogle());

        if (!signupMode) {
            TextView forgot = text("Forgot password?",15,
                Color.rgb(157,113,38),true);
            forgot.setGravity(Gravity.CENTER);
            forgot.setPadding(0,dp(20),0,dp(10));
            card.addView(forgot);
            forgot.setOnClickListener(v -> resetPassword());
        }

        TextView toggle = text(signupMode ?
            "Already have an account? Login" :
            "New here? Create an account",15,
            Color.rgb(157,113,38),true);
        toggle.setGravity(Gravity.CENTER);
        toggle.setPadding(0,dp(23),0,dp(12));
        content.addView(toggle);
        toggle.setOnClickListener(v -> {
            signupMode = !signupMode;
            showAuth();
        });

        TextView footer = text("Secure account access",12,MUTED,false);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0,dp(17),0,dp(10));
        content.addView(footer);
    }



    private EditText field(String hint, boolean password) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextColor(Color.rgb(35,43,57));
        e.setHintTextColor(Color.rgb(135,135,135));
        e.setHint(hint);
        e.setTextSize(15);
        e.setPadding(dp(15),dp(12),dp(15),dp(12));
        GradientDrawable bg = shape(Color.WHITE,13);
        bg.setStroke(dp(1),Color.rgb(225,211,181));
        e.setBackground(bg);

        if (password) {
            e.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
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
        b.setTextColor(Color.rgb(41, 41, 41));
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
                profile.put("balance", 0L);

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

        GetSignInWithGoogleOption googleOption =
            new GetSignInWithGoogleOption.Builder(
                getString(R.string.default_web_client_id)
            ).build();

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
                profile.put("balance", 0L);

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
        startNotificationListener(user);
        selectedTab = 0;
        baseScreen();

        boolean admin = "peeyushmalik601@gmail.com".equalsIgnoreCase(
            user.getEmail()
        ) && user.isEmailVerified();

        String username = user.getDisplayName();
        if (username == null || username.trim().isEmpty()) {
            username = user.getEmail() != null
                ? user.getEmail().split("@")[0] : "User";
        }

        // BRAND HEADER
        TextView logo = text("🪙", 43, Color.rgb(210, 160, 45), true);
        logo.setGravity(Gravity.CENTER);
        logo.setPadding(0, dp(12), 0, 0);
        content.addView(logo);

        TextView brand = text("CRAZY COINS", 27,
            Color.rgb(30, 38, 52), true);
        brand.setGravity(Gravity.CENTER);
        brand.setPadding(0, 0, 0, dp(5));
        content.addView(brand);

        TextView tagline = text("Complete tasks. Earn rewards. ✨",
            14, MUTED, false);
        tagline.setGravity(Gravity.CENTER);
        tagline.setPadding(0, 0, 0, dp(24));
        content.addView(tagline);

        // WELCOME ROW
        LinearLayout welcomeRow = new LinearLayout(this);
        welcomeRow.setGravity(Gravity.CENTER_VERTICAL);
        welcomeRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout welcomeTexts = new LinearLayout(this);
        welcomeTexts.setOrientation(LinearLayout.VERTICAL);

        TextView welcome = text("Welcome, " + username,
            21, Color.rgb(30, 38, 52), true);
        welcomeTexts.addView(welcome);

        TextView email = text(user.getEmail() == null ? "" : user.getEmail(),
            14, MUTED, false);
        email.setPadding(0, dp(5), 0, 0);
        welcomeTexts.addView(email);

        welcomeRow.addView(welcomeTexts,
            new LinearLayout.LayoutParams(0, -2, 1));

        TextView profileIcon = text("👤", 27,
            Color.rgb(170, 125, 35), true);
        profileIcon.setGravity(Gravity.CENTER);
        profileIcon.setBackground(premiumGlassBackground());
        LinearLayout.LayoutParams profileParams =
            new LinearLayout.LayoutParams(dp(54), dp(54));
        profileParams.leftMargin = dp(10);
        welcomeRow.addView(profileIcon, profileParams);
        profileIcon.setOnClickListener(v -> showProfile(user));

        LinearLayout.LayoutParams welcomeParams =
            new LinearLayout.LayoutParams(-1, -2);
        welcomeParams.bottomMargin = dp(22);
        content.addView(welcomeRow, welcomeParams);

        // GOLD BALANCE CARD
        LinearLayout balanceCard = new LinearLayout(this);
        balanceCard.setOrientation(LinearLayout.VERTICAL);
        balanceCard.setPadding(dp(22), dp(21), dp(22), dp(20));
        balanceCard.setBackground(premiumGoldBackground());
        balanceCard.setElevation(dp(6));

        TextView balanceLabel = text("💰  YOUR COIN BALANCE",
            14, Color.rgb(100, 72, 25), true);
        balanceCard.addView(balanceLabel);

        TextView balance = text("Loading...", 39,
            Color.WHITE, true);
        balance.setPadding(0, dp(10), 0, dp(5));
        balanceCard.addView(balance);

        TextView balanceInfo = text(
            "Earn coins by completing tasks  ✨",
            14, Color.rgb(100, 72, 25), false);
        balanceCard.addView(balanceInfo);

        TextView redeem = text("Withdraw / Redeem  →",
            14, Color.rgb(90, 62, 20), true);
        redeem.setGravity(Gravity.CENTER);
        redeem.setPadding(dp(14), dp(10), dp(14), dp(10));
        redeem.setBackground(premiumGlassBackground());

        LinearLayout.LayoutParams redeemParams =
            new LinearLayout.LayoutParams(-2, -2);
        redeemParams.topMargin = dp(14);
        redeemParams.gravity = Gravity.RIGHT;
        balanceCard.addView(redeem, redeemParams);
        redeem.setOnClickListener(v -> showWallet(user));

        LinearLayout.LayoutParams balanceParams =
            new LinearLayout.LayoutParams(-1, -2);
        balanceParams.bottomMargin = dp(27);
        content.addView(balanceCard, balanceParams);

        db.collection("users").document(user.getUid()).get()
            .addOnSuccessListener(doc -> {
                Object value = doc.get("balance");
                long coins = value instanceof Number
                    ? ((Number) value).longValue() : 0;
                balance.setText(String.format("%,d", coins) + "  🪙");
            })
            .addOnFailureListener(e -> balance.setText("0"));

        // PROMO CODE ENTRY
        LinearLayout promoCard = new LinearLayout(this);
        promoCard.setOrientation(LinearLayout.VERTICAL);
        promoCard.setPadding(dp(18), dp(17), dp(18), dp(17));
        promoCard.setBackground(premiumGlassBackground());
        promoCard.setElevation(dp(4));
        promoCard.addView(text("🎁  HAVE A PROMO CODE?", 17,
            Color.rgb(35, 40, 48), true));
        TextView promoInfo = text("Enter your code and claim free coins.",
            13, MUTED, false);
        promoInfo.setPadding(0, dp(7), 0, dp(12));
        promoCard.addView(promoInfo);
        Button claimPromo = button("CLAIM PROMO CODE");
        promoCard.addView(claimPromo, buttonParams());
        claimPromo.setOnClickListener(v -> showPromoClaimDialog(user));
        LinearLayout.LayoutParams promoParams =
            new LinearLayout.LayoutParams(-1, -2);
        promoParams.bottomMargin = dp(22);
        content.addView(promoCard, promoParams);

        TextView support = text("✉  Support: supportcrazycoins@gmail.com",
            13, Color.rgb(145, 105, 35), true);
        support.setGravity(Gravity.CENTER);
        support.setPadding(0, dp(14), 0, dp(14));
        support.setOnClickListener(v -> openCrazyCoinsSupport());
        content.addView(support);

        // EXPLORE TASKS INTRO
        TextView explore = text("Explore Tasks", 22,
            Color.rgb(30, 38, 52), true);
        explore.setPadding(0, 0, 0, dp(5));
        content.addView(explore);

        TextView taskInfo = text(
            "Complete tasks and submit your proof to earn coins.",
            14, MUTED, false);
        LinearLayout.LayoutParams infoParams =
            new LinearLayout.LayoutParams(-1, -2);
        infoParams.bottomMargin = dp(18);
        content.addView(taskInfo, infoParams);

        // QUICK ACTION GRID
        String[] actionNames = {
            "NOTIFICATIONS", "MY SUBMISSIONS",
            "WALLET HISTORY", "LOG OUT"
        };
        String[] actionIcons = {"🔔", "📋", "👛", "🚪"};

        Runnable[] actions = {
            () -> showNotifications(user),
            () -> showMySubmissions(user),
            () -> showWallet(user),
            () -> showLogoutConfirmation()
        };

        for (int i = 0; i < actionNames.length; i += 2) {
            LinearLayout actionRow = new LinearLayout(this);
            actionRow.setOrientation(LinearLayout.HORIZONTAL);

            for (int j = i; j < i + 2; j++) {
                final int index = j;

                LinearLayout actionCard = new LinearLayout(this);
                actionCard.setOrientation(LinearLayout.HORIZONTAL);
                actionCard.setGravity(Gravity.CENTER_VERTICAL);
                actionCard.setPadding(dp(11), dp(15), dp(8), dp(15));
                actionCard.setBackground(premiumGlassBackground());
                actionCard.setElevation(dp(3));

                TextView icon = text(actionIcons[j], 23,
                    Color.rgb(180, 130, 35), true);
                icon.setGravity(Gravity.CENTER);
                icon.setBackground(premiumGoldBackground());

                LinearLayout.LayoutParams iconParams =
                    new LinearLayout.LayoutParams(dp(43), dp(43));
                iconParams.rightMargin = dp(9);
                actionCard.addView(icon, iconParams);

                TextView label = text(actionNames[j], 12,
                    Color.rgb(35, 40, 48), true);
                actionCard.addView(label,
                    new LinearLayout.LayoutParams(0, -2, 1));

                LinearLayout.LayoutParams actionParams =
                    new LinearLayout.LayoutParams(0, dp(82), 1);
                actionParams.setMargins(
                    dp(3), dp(3), dp(7), dp(9));
                actionRow.addView(actionCard, actionParams);

                actionCard.setOnClickListener(v -> actions[index].run());
            }

            content.addView(actionRow,
                new LinearLayout.LayoutParams(-1, -2));
        }

        if (admin) {
            Button reviewButton = button("ADMIN REVIEW");
            LinearLayout.LayoutParams adminParams = buttonParams();
            adminParams.topMargin = dp(8);
            adminParams.bottomMargin = dp(18);
            content.addView(reviewButton, adminParams);
            reviewButton.setOnClickListener(v -> showAdminReview());
        }

        // NOTIFICATION COUNT
        db.collection("notifications")
            .whereEqualTo("userId", user.getUid())
            .get()
            .addOnSuccessListener(ns -> {
                int unread = 0;
                for (com.google.firebase.firestore.DocumentSnapshot n
                        : ns.getDocuments()) {
                    if (!Boolean.TRUE.equals(n.getBoolean("read"))) {
                        unread++;
                    }
                }
                // Keep the unread count available in the notification action.
                // The notification screen remains the source of full details.
            });

        // ACTIVE TASKS
        TextView activeHeading = text("Active Tasks", 22,
            Color.rgb(30, 38, 52), true);
        activeHeading.setPadding(0, dp(22), 0, dp(15));
        content.addView(activeHeading);

        TextView loading = text("Loading available tasks...",
            14, MUTED, false);
        loading.setPadding(0, dp(12), 0, dp(18));
        content.addView(loading);

        db.collection("tasks")
            .whereEqualTo("active", true)
            .get()
            .addOnSuccessListener(snapshot -> {
                content.removeView(loading);

                if (snapshot.isEmpty()) {
                    TextView empty = text(
                        "No active tasks right now. Please check again later.",
                        14, MUTED, false);
                    empty.setPadding(0, dp(20), 0, dp(20));
                    content.addView(empty);
                    return;
                }

                for (com.google.firebase.firestore.DocumentSnapshot task
                        : snapshot.getDocuments()) {
                    String title = task.getString("title");
                    String description = task.getString("description");
                    String url = task.getString("url");
                    Object rewardValue = task.get("reward");
                    long reward = rewardValue instanceof Number
                        ? ((Number) rewardValue).longValue() : 0;

                    LinearLayout taskCard = new LinearLayout(this);
                    taskCard.setOrientation(LinearLayout.VERTICAL);
                    taskCard.setPadding(
                        dp(17), dp(17), dp(17), dp(17));
                    taskCard.setBackground(premiumGlassBackground());
                    taskCard.setElevation(dp(4));

                    // Task title and reward
                    LinearLayout titleRow = new LinearLayout(this);
                    titleRow.setGravity(Gravity.CENTER_VERTICAL);
                    titleRow.setOrientation(LinearLayout.HORIZONTAL);

                    TextView taskTitle = text(
                        "🔑  " + (title == null
                            ? "Untitled task" : title),
                        17, Color.rgb(35, 40, 48), true);
                    titleRow.addView(taskTitle,
                        new LinearLayout.LayoutParams(0, -2, 1));

                    TextView rewardText = text(
                        "🪙 +" + reward + " COINS",
                        12, Color.rgb(100, 68, 15), true);
                    rewardText.setGravity(Gravity.CENTER);
                    rewardText.setPadding(
                        dp(9), dp(7), dp(9), dp(7));
                    rewardText.setBackground(premiumGoldBackground());
                    titleRow.addView(rewardText);
                    taskCard.addView(titleRow);

                    TextView taskDescription = text(
                        description == null
                            ? "Complete this task and submit proof."
                            : description,
                        14, MUTED, false);
                    taskDescription.setPadding(
                        0, dp(13), 0, dp(12));
                    taskCard.addView(taskDescription);

                    TextView statusLabel = text(
                        "Checking status...", 12, MUTED, true);
                    statusLabel.setPadding(0, dp(5), 0, dp(10));
                    taskCard.addView(statusLabel);

                    LinearLayout taskButtons = new LinearLayout(this);
                    taskButtons.setOrientation(LinearLayout.HORIZONTAL);

                    if (url != null && !url.trim().isEmpty()) {
                        Button open = button("OPEN TASK");
                        LinearLayout.LayoutParams openParams =
                            new LinearLayout.LayoutParams(0, dp(48), 1);
                        openParams.rightMargin = dp(7);
                        taskButtons.addView(open, openParams);

                        open.setOnClickListener(v -> {
                            try {
                                android.content.Intent intent =
                                    new android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(url));
                                startActivity(intent);
                            } catch (Exception ex) {
                                Toast.makeText(this,
                                    "Unable to open task link",
                                    Toast.LENGTH_SHORT).show();
                            }
                        });
                    }

                    Button submitProofButton = button("SUBMIT PROOF");
                    LinearLayout.LayoutParams proofParams =
                        new LinearLayout.LayoutParams(0, dp(48), 1);
                    taskButtons.addView(submitProofButton, proofParams);

                    applyTaskStatus(
                        user, task.getId(), statusLabel, submitProofButton);

                    submitProofButton.setOnClickListener(v ->
                        chooseScreenshot(
                            task.getId(),
                            title == null ? "Task" : title,
                            reward));

                    taskCard.addView(taskButtons);

                    LinearLayout.LayoutParams taskParams =
                        new LinearLayout.LayoutParams(-1, -2);
                    taskParams.bottomMargin = dp(15);
                    content.addView(taskCard, taskParams);
                }
            })
            .addOnFailureListener(e -> {
                loading.setText(
                    "Could not load tasks. Check your connection.");
            });
    }



    private android.graphics.drawable.GradientDrawable premiumGoldBackground() {
        android.graphics.drawable.GradientDrawable d =
            new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[] { Color.rgb(255,232,170), Color.rgb(245,207,115), Color.rgb(220,174,76) });
        d.setCornerRadius(dp(24));
        d.setStroke(dp(1), Color.rgb(255,246,218));
        return d;
    }

    private android.graphics.drawable.GradientDrawable premiumGlassBackground() {
        android.graphics.drawable.GradientDrawable d =
            new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[] { Color.WHITE, Color.rgb(255,250,237) });
        d.setCornerRadius(dp(21));
        d.setStroke(dp(1), Color.rgb(238,216,174));
        return d;
    }


    private void chooseScreenshot(String taskId, String taskTitle, long reward) {
        pendingTaskId = taskId;
        pendingTaskTitle = taskTitle;
        pendingReward = reward;

        android.content.Intent intent = new android.content.Intent(
            android.content.Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent, PICK_SCREENSHOT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode,
                                    android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode != PICK_SCREENSHOT || resultCode != RESULT_OK
                || data == null || data.getData() == null) return;

        FirebaseUser user = auth.getCurrentUser();
        if (user == null || pendingTaskId == null) return;

        Toast.makeText(this, "Uploading screenshot...",
            Toast.LENGTH_LONG).show();

        ScreenshotStorage.upload(this, user, data.getData(),
            new ScreenshotStorage.UploadCallback() {
                @Override
                public void onSuccess(String path) {
                    submitProof(user, pendingTaskId, pendingTaskTitle,
                        pendingReward, "Screenshot proof", path);
                    pendingTaskId = null;
                    pendingTaskTitle = null;
                    pendingReward = 0;
                }

                @Override
                public void onError(String error) {
                    Toast.makeText(MainActivity.this,
                        "Upload failed: " + error,
                        Toast.LENGTH_LONG).show();
                }
            });
    }

    private void submitProof(FirebaseUser user, String taskId,
            String taskTitle, long reward, String proof, String screenshotPath) {

        db.collection("submissions")
            .whereEqualTo("userId", user.getUid())
            .get()
            .addOnSuccessListener(snapshot -> {

                com.google.firebase.firestore.DocumentSnapshot rejectedSubmission = null;

                for (com.google.firebase.firestore.DocumentSnapshot doc : snapshot.getDocuments()) {
                    if (!taskId.equals(doc.getString("taskId"))) continue;

                    String status = doc.getString("status");

                    if ("pending".equalsIgnoreCase(status)
                            || "approved".equalsIgnoreCase(status)) {
                        Toast.makeText(this,
                            "You have already submitted this task!",
                            Toast.LENGTH_LONG).show();
                        return;
                    }

                    if ("rejected".equalsIgnoreCase(status)) {
                        rejectedSubmission = doc;
                    }
                }

                final com.google.firebase.firestore.DocumentSnapshot retrySubmission = rejectedSubmission;

                Map<String, Object> data = new HashMap<>();
                data.put("userId", user.getUid());
                data.put("username", user.getDisplayName() == null
                    ? user.getEmail() : user.getDisplayName());
                data.put("taskId", taskId);
                data.put("taskTitle", taskTitle);
                data.put("reward", reward);
                data.put("proof", proof);
                data.put("screenshotPath", screenshotPath);
                data.put("status", "pending");
                data.put("createdAt", FieldValue.serverTimestamp());

                if (retrySubmission != null) {
                    retrySubmission.getReference().update(data)
                        .addOnSuccessListener(unused -> {
                            createSubmissionNotification(user, taskTitle);
                            Toast.makeText(this,
                                "Rejected task resubmitted!",
                                Toast.LENGTH_LONG).show();
                            showTasks(user);
                        })
                        .addOnFailureListener(e ->
                            Toast.makeText(this,
                                "Retry failed: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
                } else {
                    db.collection("submissions").document(user.getUid() + "_" + taskId).set(data)
                        .addOnSuccessListener(ref -> {
                            createSubmissionNotification(user, taskTitle);
                            Toast.makeText(this,
                                "Screenshot submitted for admin review!",
                                Toast.LENGTH_LONG).show();
                            showTasks(user);
                        })
                        .addOnFailureListener(e ->
                            Toast.makeText(this,
                                "Submission failed: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
                }
            })
            .addOnFailureListener(e ->
                Toast.makeText(this,
                    "Could not check previous submissions: " + e.getMessage(),
                    Toast.LENGTH_LONG).show());
    }

    private void addAdminScreenshotPreview(LinearLayout card,
            FirebaseUser admin, String path) {

        ImageView preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setBackground(shape(Color.rgb(240, 240, 240), 10));

        LinearLayout.LayoutParams params =
            new LinearLayout.LayoutParams(-1, dp(190));
        params.topMargin = dp(10);
        card.addView(preview, params);

        TextView hint = text("TAP IMAGE TO ZOOM", 12, MUTED, true);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(6), 0, dp(2));
        card.addView(hint);

        ScreenshotStorage.download(this, admin, path,
            new ScreenshotStorage.DownloadCallback() {
                @Override
                public void onSuccess(byte[] image) {
                    android.graphics.Bitmap bitmap =
                        android.graphics.BitmapFactory.decodeByteArray(
                            image, 0, image.length);

                    if (bitmap != null) {
                        preview.setImageBitmap(bitmap);
                        preview.setOnClickListener(v ->
                            showScreenshotViewer(bitmap));
                    }
                }

                @Override
                public void onError(String error) {
                    card.addView(text("Screenshot error: " + error,
                        13, MUTED, false));
                }
            });
    }

    private void showScreenshotViewer(android.graphics.Bitmap bitmap) {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(
            android.view.Window.FEATURE_NO_TITLE);

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);

        ZoomableImageView zoomView = new ZoomableImageView(this);
        zoomView.setBitmap(bitmap);

        frame.addView(zoomView, new FrameLayout.LayoutParams(
            -1, -1));

        TextView closeHint = text(
            "PINCH TO ZOOM  •  DOUBLE TAP TO ZOOM  •  BACK TO CLOSE",
            11, Color.WHITE, true);
        closeHint.setGravity(Gravity.CENTER);
        closeHint.setPadding(dp(12), dp(12), dp(12), dp(18));
        closeHint.setBackgroundColor(0x99000000);

        FrameLayout.LayoutParams hintParams =
            new FrameLayout.LayoutParams(-1, -2,
                Gravity.BOTTOM);
        frame.addView(closeHint, hintParams);

        dialog.setContentView(frame);
        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(
                android.R.color.black);
            dialog.getWindow().setLayout(-1, -1);
            dialog.getWindow().setFlags(
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }
    }

    private class ZoomableImageView extends ImageView {

        private final android.graphics.Matrix matrix =
            new android.graphics.Matrix();

        private final float[] values = new float[9];
        private float baseScale = 1f;
        private float currentScale = 1f;
        private float lastX, lastY;
        private boolean ready = false;

        private android.view.ScaleGestureDetector scaleDetector;
        private android.view.GestureDetector gestureDetector;

        ZoomableImageView(android.content.Context context) {
            super(context);

            setScaleType(ImageView.ScaleType.MATRIX);

            scaleDetector = new android.view.ScaleGestureDetector(
                context,
                new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(
                            android.view.ScaleGestureDetector detector) {

                        float factor = detector.getScaleFactor();
                        float next = currentScale * factor;

                        if (next < 1f) {
                            factor = 1f / currentScale;
                            currentScale = 1f;
                        } else if (next > 5f) {
                            factor = 5f / currentScale;
                            currentScale = 5f;
                        } else {
                            currentScale = next;
                        }

                        matrix.postScale(factor, factor,
                            detector.getFocusX(), detector.getFocusY());
                        setImageMatrix(matrix);
                        return true;
                    }
                });

            gestureDetector = new android.view.GestureDetector(
                context,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDoubleTap(android.view.MotionEvent e) {
                        if (currentScale > 1.1f) {
                            resetZoom();
                        } else {
                            float target = 2.5f;
                            matrix.postScale(target, target,
                                e.getX(), e.getY());
                            currentScale = target;
                            setImageMatrix(matrix);
                        }
                        return true;
                    }
                });
        }

        void setBitmap(android.graphics.Bitmap bitmap) {
            setImageBitmap(bitmap);
            ready = true;
            post(this::fitImage);
        }

        private void fitImage() {
            if (!ready || getDrawable() == null
                    || getWidth() == 0 || getHeight() == 0) return;

            float width = getDrawable().getIntrinsicWidth();
            float height = getDrawable().getIntrinsicHeight();

            if (width <= 0 || height <= 0) return;

            baseScale = Math.min(
                getWidth() / width,
                getHeight() / height);

            matrix.reset();
            matrix.postScale(baseScale, baseScale);

            float dx = (getWidth() - width * baseScale) / 2f;
            float dy = (getHeight() - height * baseScale) / 2f;

            matrix.postTranslate(dx, dy);
            currentScale = 1f;
            setImageMatrix(matrix);
        }

        private void resetZoom() {
            fitImage();
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent event) {
            scaleDetector.onTouchEvent(event);
            gestureDetector.onTouchEvent(event);

            switch (event.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    lastX = event.getX();
                    lastY = event.getY();
                    return true;

                case android.view.MotionEvent.ACTION_MOVE:
                    if (!scaleDetector.isInProgress()
                            && event.getPointerCount() == 1
                            && currentScale > 1f) {
                        float dx = event.getX() - lastX;
                        float dy = event.getY() - lastY;
                        matrix.postTranslate(dx, dy);
                        setImageMatrix(matrix);
                    }
                    lastX = event.getX();
                    lastY = event.getY();
                    return true;

                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    performClick();
                    return true;
            }
            return true;
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }

        @Override
        protected void onSizeChanged(int w, int h,
                int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (ready) fitImage();
        }
    }

    private void showMySubmissions(FirebaseUser user) {
    selectedTab = 3;
    baseScreen();

    TextView heading = text("MY SUBMISSIONS", 25, WHITE, true);
    heading.setPadding(0, dp(18), 0, dp(6));
    content.addView(heading);

    TextView subtitle = text("Track the progress of your task proofs",
        14, MUTED, false);
    subtitle.setPadding(0, 0, 0, dp(16));
    content.addView(subtitle);

    db.collection("submissions")
        .whereEqualTo("userId", user.getUid())
        .get()
        .addOnSuccessListener(snapshot -> {
            if (snapshot.isEmpty()) {
                LinearLayout emptyCard = new LinearLayout(this);
                emptyCard.setOrientation(LinearLayout.VERTICAL);
                emptyCard.setGravity(Gravity.CENTER);
                emptyCard.setPadding(dp(20), dp(28), dp(20), dp(28));
                emptyCard.setBackground(premiumGlassBackground());

                emptyCard.addView(text("NO SUBMISSIONS YET", 16, WHITE, true));
                TextView detail = text(
                    "Complete a task and submit proof to see your progress here.",
                    14, MUTED, false
                );
                detail.setGravity(Gravity.CENTER);
                detail.setPadding(0, dp(9), 0, 0);
                emptyCard.addView(detail);

                content.addView(emptyCard,
                    new LinearLayout.LayoutParams(-1, -2));
                return;
            }

            for (com.google.firebase.firestore.DocumentSnapshot doc
                    : snapshot.getDocuments()) {
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(17), dp(17), dp(17), dp(17));
                card.setBackground(premiumGlassBackground());
                card.setElevation(dp(3));

                String taskTitle = doc.getString("taskTitle");
                card.addView(text(
                    taskTitle == null ? "Task submission" : taskTitle,
                    17, WHITE, true
                ));

                String status = doc.getString("status");
                String displayStatus = status == null
                    ? "UNKNOWN" : status.toUpperCase();

                int statusColor = "APPROVED".equals(displayStatus)
                    ? Color.rgb(35, 160, 95)
                    : "PENDING".equals(displayStatus)
                        ? Color.rgb(205, 145, 35)
                        : "REJECTED".equals(displayStatus)
                            ? Color.rgb(215, 75, 75) : GOLD;

                TextView statusText = text(
                    "●  " + displayStatus, 14, statusColor, true
                );
                statusText.setPadding(0, dp(10), 0, 0);
                card.addView(statusText);

                LinearLayout.LayoutParams cp =
                    new LinearLayout.LayoutParams(-1, -2);
                cp.topMargin = dp(12);
                content.addView(card, cp);
            }
        })
        .addOnFailureListener(e ->
            content.addView(text("Could not load submissions.",
                14, MUTED, false)));

    Button back = button("BACK TO HOME");
    LinearLayout.LayoutParams backParams = buttonParams();
    backParams.topMargin = dp(18);
    content.addView(back, backParams);
    back.setOnClickListener(v -> showDashboard(user));
}

    private LinearLayout premiumActionCard(
        String icon, String title, String subtitle, Runnable action) {
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setGravity(Gravity.CENTER);
    card.setPadding(dp(8), dp(12), dp(8), dp(12));
    card.setBackground(premiumGlassBackground());
    card.setElevation(dp(4));

    TextView iconView = text(icon, 27, GOLD, true);
    iconView.setGravity(Gravity.CENTER);
    card.addView(iconView);

    TextView titleView = text(title, 13, WHITE, true);
    titleView.setGravity(Gravity.CENTER);
    titleView.setPadding(0, dp(7), 0, dp(3));
    card.addView(titleView);

    TextView subtitleView = text(subtitle, 11, MUTED, false);
    subtitleView.setGravity(Gravity.CENTER);
    card.addView(subtitleView);

    card.setOnClickListener(v -> action.run());
    return card;
}

private void addPremiumCardRow(
        LinearLayout parent, LinearLayout first, LinearLayout second) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER);

    LinearLayout.LayoutParams a =
        new LinearLayout.LayoutParams(0, dp(125), 1);
    a.setMargins(0, dp(5), dp(6), dp(5));
    row.addView(first, a);

    LinearLayout.LayoutParams b =
        new LinearLayout.LayoutParams(0, dp(125), 1);
    b.setMargins(dp(6), dp(5), 0, dp(5));
    row.addView(second, b);

    parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
}

private void copyVoucherCode(String code) {
    if (code == null || code.trim().isEmpty()) {
        Toast.makeText(this, "Voucher code is unavailable.",
            Toast.LENGTH_SHORT).show();
        return;
    }

    android.content.ClipboardManager clipboard =
        (android.content.ClipboardManager)
            getSystemService(CLIPBOARD_SERVICE);

    if (clipboard != null) {
        clipboard.setPrimaryClip(
            android.content.ClipData.newPlainText("Voucher code", code.trim())
        );
        Toast.makeText(this, "Voucher code copied!",
            Toast.LENGTH_SHORT).show();
    } else {
        Toast.makeText(this, "Could not access clipboard.",
            Toast.LENGTH_SHORT).show();
    }
}

    private void showWallet(FirebaseUser user) {
    selectedTab = 2;
    baseScreen();

    TextView heading = text("MY WALLET", 25, WHITE, true);
    heading.setPadding(0, dp(16), 0, dp(5));
    content.addView(heading);

    TextView subtitle = text("Your coins, rewards and account activity",
        14, MUTED, false);
    subtitle.setPadding(0, 0, 0, dp(17));
    content.addView(subtitle);

    addPremiumCardRow(content,
        premiumActionCard("₹", "REDEEM COINS", "Exchange your coins",
            () -> showWithdrawals(user)),
        premiumActionCard("🎁", "MY REWARDS", "View voucher codes",
            () -> showRewards(user)));

    addPremiumCardRow(content,
        premiumActionCard("🔔", "NOTIFICATIONS", "Updates and messages",
            () -> showNotifications(user)),
        premiumActionCard("📋", "MY ACTIVITY", "Track submissions",
            () -> showMySubmissions(user)));

    TextView historyTitle = text("TRANSACTION HISTORY", 18, WHITE, true);
    historyTitle.setPadding(0, dp(23), 0, dp(9));
    content.addView(historyTitle);

    db.collection("transactions")
        .whereEqualTo("userId", user.getUid())
        .get()
        .addOnSuccessListener(snapshot -> {
            if (snapshot.isEmpty()) {
                LinearLayout empty = new LinearLayout(this);
                empty.setPadding(dp(16), dp(19), dp(16), dp(19));
                empty.setBackground(premiumGlassBackground());
                empty.addView(text("No transactions yet. Complete tasks to earn coins.",
                    14, MUTED, false));
                content.addView(empty,
                    new LinearLayout.LayoutParams(-1, -2));
                return;
            }

            for (com.google.firebase.firestore.DocumentSnapshot doc
                    : snapshot.getDocuments()) {
                Object amountValue = doc.get("amount");
                long amount = amountValue instanceof Number
                    ? ((Number) amountValue).longValue() : 0;
                String description = doc.getString("description");
                if (description == null || description.trim().isEmpty()) {
                    description = "Task reward";
                }

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(15), dp(14), dp(15), dp(14));
                card.setBackground(premiumGlassBackground());
                card.setElevation(dp(2));
                card.addView(text(description, 14, WHITE, true));
                TextView amountText = text("+" + amount + " coins",
                    16, Color.rgb(35, 150, 95), true);
                amountText.setPadding(0, dp(6), 0, 0);
                card.addView(amountText);

                LinearLayout.LayoutParams cp =
                    new LinearLayout.LayoutParams(-1, -2);
                cp.topMargin = dp(9);
                content.addView(card, cp);
            }
        })
        .addOnFailureListener(e ->
            content.addView(text("Could not load wallet history.",
                14, MUTED, false)));
}


    private void showAdminUsers() {
        FirebaseUser admin = auth.getCurrentUser();
        if (!isCrazyCoinsAdmin(admin)) return;

        baseScreen();
        content.addView(text("ALL USERS", 25, WHITE, true));
        content.addView(text(
            "Registered accounts and their coin earnings.",
            14, MUTED, false));

        db.collection("users").get()
            .addOnSuccessListener(snapshot -> {
                content.addView(text(
                    "TOTAL USERS: " + snapshot.size(),
                    16, GOLD, true));

                for (com.google.firebase.firestore.DocumentSnapshot d
                        : snapshot.getDocuments()) {
                    String uid = d.getId();
                    String username = d.getString("username");
                    String email = d.getString("email");
                    Object value = d.get("balance");
                    long balance = value instanceof Number
                        ? ((Number) value).longValue() : 0;

                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(16), dp(16), dp(16), dp(16));
                    card.setBackground(premiumGlassBackground());
                    card.setElevation(dp(3));

                    card.addView(text(
                        username == null ? "User" : username,
                        18, WHITE, true));

                    card.addView(text(
                        email == null ? "Email unavailable" : email,
                        13, MUTED, false));

                    card.addView(text(
                        "COIN BALANCE: " + balance,
                        16, GOLD, true));

                    Button history = button("VIEW EARNING HISTORY");
                    card.addView(history, buttonParams());
                    history.setOnClickListener(v ->
                        showAdminUserEarnings(uid,
                            username == null ? "User" : username));

                    LinearLayout.LayoutParams cp =
                        new LinearLayout.LayoutParams(-1, -2);
                    cp.topMargin = dp(12);
                    content.addView(card, cp);
                }
            })
            .addOnFailureListener(e ->
                content.addView(text(
                    "Could not load users: " + e.getMessage(),
                    14, MUTED, false)));

        Button back = button("BACK TO ADMIN REVIEW");
        content.addView(back, buttonParams());
        back.setOnClickListener(v -> showAdminReview());
    }

    private void showAdminUserEarnings(String uid, String username) {
        FirebaseUser admin = auth.getCurrentUser();
        if (!isCrazyCoinsAdmin(admin)) return;

        baseScreen();
        content.addView(text("USER EARNINGS", 24, WHITE, true));
        content.addView(text(username, 17, GOLD, true));

        db.collection("transactions")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener(snapshot -> {
                long total = 0;

                for (com.google.firebase.firestore.DocumentSnapshot d
                        : snapshot.getDocuments()) {
                    Object value = d.get("amount");
                    if (value instanceof Number) {
                        total += ((Number) value).longValue();
                    }
                }

                content.addView(text(
                    "TOTAL RECORDED EARNINGS: " + total + " COINS",
                    16, GOLD, true));

                if (snapshot.isEmpty()) {
                    content.addView(text(
                        "No earning transactions found.",
                        14, MUTED, false));
                }

                for (com.google.firebase.firestore.DocumentSnapshot d
                        : snapshot.getDocuments()) {
                    Object value = d.get("amount");
                    long amount = value instanceof Number
                        ? ((Number) value).longValue() : 0;

                    String description = d.getString("description");
                    String type = d.getString("type");

                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(14), dp(14), dp(14), dp(14));
                    card.setBackground(premiumGlassBackground());

                    card.addView(text(
                        description == null ? "Transaction" : description,
                        16, WHITE, true));

                    card.addView(text(
                        "+" + amount + " coins",
                        15, GOLD, true));

                    card.addView(text(
                        "Type: " + (type == null ? "Unknown" : type),
                        12, MUTED, false));

                    LinearLayout.LayoutParams cp =
                        new LinearLayout.LayoutParams(-1, -2);
                    cp.topMargin = dp(10);
                    content.addView(card, cp);
                }
            })
            .addOnFailureListener(e ->
                content.addView(text(
                    "Could not load earnings: " + e.getMessage(),
                    14, MUTED, false)));

        Button back = button("BACK TO USERS");
        content.addView(back, buttonParams());
        back.setOnClickListener(v -> showAdminUsers());
    }


    private void openCrazyCoinsSupport() {
        try {
            android.content.Intent intent = new android.content.Intent(
                android.content.Intent.ACTION_SENDTO,
                android.net.Uri.parse("mailto:supportcrazycoins@gmail.com"));
            intent.putExtra(android.content.Intent.EXTRA_SUBJECT,
                "Crazy Coins Support");
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "No email app found.",
                Toast.LENGTH_SHORT).show();
        }
    }

    private void showPromoClaimDialog(FirebaseUser user) {
        if (user == null) return;

        android.widget.EditText input = new android.widget.EditText(this);
        input.setSingleLine(true);
        input.setHint("ENTER PROMO CODE");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setPadding(dp(14), dp(12), dp(14), dp(12));

        new android.app.AlertDialog.Builder(this)
            .setTitle("🎁 Claim Promo Coins")
            .setMessage("Enter your promo code below.")
            .setView(input)
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("CLAIM", (dialog, which) -> {
                String code = input.getText().toString()
                    .trim().toUpperCase(java.util.Locale.ROOT);
                if (code.isEmpty() || !code.matches("[A-Z0-9_-]{3,30}")) {
                    Toast.makeText(this, "Enter a valid promo code.",
                        Toast.LENGTH_LONG).show();
                    return;
                }
                claimPromoCode(user, code);
            })
            .show();
    }

    private void claimPromoCode(FirebaseUser user, String code) {
        if (user == null) return;

        com.google.firebase.firestore.DocumentReference promoRef =
            db.collection("promo_codes").document(code);
        com.google.firebase.firestore.DocumentReference claimRef =
            promoRef.collection("claims").document(user.getUid());
        com.google.firebase.firestore.DocumentReference userRef =
            db.collection("users").document(user.getUid());
        com.google.firebase.firestore.DocumentReference ledgerRef =
            db.collection("transactions").document("promo_" + code + "_" + user.getUid());

        db.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot promo =
                transaction.get(promoRef);
            com.google.firebase.firestore.DocumentSnapshot claim =
                transaction.get(claimRef);
            com.google.firebase.firestore.DocumentSnapshot profile =
                transaction.get(userRef);

            if (!promo.exists())
                throw new IllegalStateException("Invalid promo code.");

            if (claim.exists())
                throw new IllegalStateException("You have already claimed this code.");

            if (!Boolean.TRUE.equals(promo.getBoolean("active")))
                throw new IllegalStateException("This promo code is inactive or expired.");

            if (!profile.exists())
                throw new IllegalStateException("User profile not found.");

            Object rewardValue = promo.get("rewardCoins");
            Object maxValue = promo.get("maxClaims");
            Object usedValue = promo.get("usedCount");
            Object balanceValue = profile.get("balance");

            long reward = rewardValue instanceof Number
                ? ((Number) rewardValue).longValue() : 0;
            long max = maxValue instanceof Number
                ? ((Number) maxValue).longValue() : 0;
            long used = usedValue instanceof Number
                ? ((Number) usedValue).longValue() : 0;
            long balance = balanceValue instanceof Number
                ? ((Number) balanceValue).longValue() : 0;

            if (reward <= 0 || reward > 1000000 || max <= 0
                    || used < 0 || used >= max || balance < 0
                    || balance > Long.MAX_VALUE - reward) {
                throw new IllegalStateException("Promo limit reached or promo settings invalid.");
            }

            Object expiryValue = promo.get("expiresAt");
            if (expiryValue instanceof com.google.firebase.Timestamp
                    && ((com.google.firebase.Timestamp) expiryValue)
                        .toDate().getTime() <= System.currentTimeMillis()) {
                throw new IllegalStateException("This promo code has expired.");
            }

            long nextUsed = used + 1;
            Map<String, Object> claimData = new HashMap<>();
            claimData.put("userId", user.getUid());
            claimData.put("code", code);
            claimData.put("rewardCoins", reward);
            claimData.put("createdAt", FieldValue.serverTimestamp());

            Map<String, Object> ledger = new HashMap<>();
            ledger.put("userId", user.getUid());
            ledger.put("type", "promo");
            ledger.put("promoCode", code);
            ledger.put("amount", reward);
            ledger.put("description", "Promo code: " + code);
            ledger.put("createdAt", FieldValue.serverTimestamp());

            transaction.set(claimRef, claimData);
            transaction.update(promoRef,
                "usedCount", nextUsed,
                "active", nextUsed < max);
            transaction.update(userRef, "balance", balance + reward,
                "lastPromoCode", code);
            transaction.set(ledgerRef, ledger);
            return reward;
        }).addOnSuccessListener(reward -> {
            Toast.makeText(this, "Success! +" + reward + " coins added.",
                Toast.LENGTH_LONG).show();
            showDashboard(user);
        }).addOnFailureListener(e -> {
            String message = e.getMessage() == null
                ? e.toString() : e.getMessage();

            String errorCode = e instanceof com.google.firebase.firestore.FirebaseFirestoreException
                ? ((com.google.firebase.firestore.FirebaseFirestoreException) e).getCode().name()
                : e.getClass().getSimpleName();

            new android.app.AlertDialog.Builder(this)
                .setTitle("Promo Claim Failed")
                .setMessage("Error Code: " + errorCode + "\n\nDetails: " + message)
                .setPositiveButton("OK", null)
                .show();
        });
    }

    private void showAdminPromos() {
        FirebaseUser admin = auth.getCurrentUser();
        if (!isCrazyCoinsAdmin(admin)) return;

        baseScreen();
        content.addView(text("PROMO CODE MANAGER", 24, WHITE, true));

        Button create = button("+ CREATE PROMO CODE");
        content.addView(create, buttonParams());
        create.setOnClickListener(v -> showCreatePromoDialog());

        TextView loading = text("Loading promo codes...", 14, MUTED, false);
        loading.setPadding(0, dp(15), 0, dp(15));
        content.addView(loading);

        db.collection("promo_codes").get()
            .addOnSuccessListener(snapshot -> {
                content.removeView(loading);
                if (snapshot.isEmpty()) {
                    content.addView(text("No promo codes created yet.",
                        14, MUTED, false));
                    return;
                }

                for (com.google.firebase.firestore.DocumentSnapshot doc
                        : snapshot.getDocuments()) {
                    String code = doc.getId();
                    long reward = doc.getLong("rewardCoins") == null
                        ? 0 : doc.getLong("rewardCoins");
                    long max = doc.getLong("maxClaims") == null
                        ? 0 : doc.getLong("maxClaims");
                    long used = doc.getLong("usedCount") == null
                        ? 0 : doc.getLong("usedCount");
                    boolean active = Boolean.TRUE.equals(doc.getBoolean("active"));

                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(16), dp(16), dp(16), dp(16));
                    card.setBackground(premiumGlassBackground());
                    card.setElevation(dp(3));

                    card.addView(text("🎁  " + code, 19, WHITE, true));
                    card.addView(text("Reward: " + reward + " coins",
                        14, MUTED, false));
                    card.addView(text("Claims: " + used + " / " + max,
                        14, MUTED, false));
                    card.addView(text(active ? "● ACTIVE" : "○ INACTIVE",
                        13, active ? Color.rgb(35, 145, 85) : MUTED, true));

                    Button toggle = button(active ? "DEACTIVATE" : "ACTIVATE");
                    card.addView(toggle, buttonParams());
                    toggle.setOnClickListener(v ->
                        doc.getReference().update("active", !active)
                            .addOnSuccessListener(x -> showAdminPromos())
                            .addOnFailureListener(e ->
                                Toast.makeText(this, "Update failed: "
                                    + e.getMessage(), Toast.LENGTH_LONG).show()));

                    LinearLayout.LayoutParams params =
                        new LinearLayout.LayoutParams(-1, -2);
                    params.topMargin = dp(12);
                    content.addView(card, params);
                }
            })
            .addOnFailureListener(e ->
                loading.setText("Could not load promo codes: " + e.getMessage()));
    }

    private void showCreatePromoDialog() {
        FirebaseUser admin = auth.getCurrentUser();
        if (!isCrazyCoinsAdmin(admin)) return;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(8), dp(8), dp(8), dp(4));

        android.widget.EditText codeInput = new android.widget.EditText(this);
        codeInput.setHint("Promo code (e.g. CRAZY50)");
        codeInput.setSingleLine(true);
        codeInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);

        android.widget.EditText rewardInput = new android.widget.EditText(this);
        rewardInput.setHint("Reward coins (e.g. 50)");
        rewardInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        android.widget.EditText limitInput = new android.widget.EditText(this);
        limitInput.setHint("Maximum claims (e.g. 50)");
        limitInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        form.addView(codeInput);
        form.addView(rewardInput);
        form.addView(limitInput);

        new android.app.AlertDialog.Builder(this)
            .setTitle("Create Promo Code")
            .setView(form)
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("CREATE", (dialog, which) -> {
                String code = codeInput.getText().toString()
                    .trim().toUpperCase(java.util.Locale.ROOT);
                long reward, max;
                try {
                    reward = Long.parseLong(rewardInput.getText().toString().trim());
                    max = Long.parseLong(limitInput.getText().toString().trim());
                } catch (Exception ex) {
                    Toast.makeText(this, "Enter valid numbers.",
                        Toast.LENGTH_LONG).show();
                    return;
                }

                if (!code.matches("[A-Z0-9_-]{3,30}")
                        || reward <= 0 || reward > 1000000
                        || max <= 0 || max > 1000000) {
                    Toast.makeText(this, "Invalid code, reward or claim limit.",
                        Toast.LENGTH_LONG).show();
                    return;
                }

                com.google.firebase.firestore.DocumentReference ref =
                    db.collection("promo_codes").document(code);

                ref.get().addOnSuccessListener(existing -> {
                    if (existing.exists()) {
                        Toast.makeText(this, "This promo code already exists.",
                            Toast.LENGTH_LONG).show();
                        return;
                    }

                    Map<String, Object> data = new HashMap<>();
                    data.put("code", code);
                    data.put("rewardCoins", reward);
                    data.put("maxClaims", max);
                    data.put("usedCount", 0L);
                    data.put("active", true);
                    data.put("createdAt", FieldValue.serverTimestamp());

                    ref.set(data)
                        .addOnSuccessListener(x -> {
                            Toast.makeText(this, "Promo created: " + code,
                                Toast.LENGTH_LONG).show();
                            showAdminPromos();
                        })
                        .addOnFailureListener(e ->
                            Toast.makeText(this, "Create failed: "
                                + e.getMessage(), Toast.LENGTH_LONG).show());
                }).addOnFailureListener(e ->
                    Toast.makeText(this, "Could not check code: "
                        + e.getMessage(), Toast.LENGTH_LONG).show());
            })
            .show();
    }

    private void showAdminReview() {
        FirebaseUser current = auth.getCurrentUser();
        if (current == null ||
            !"peeyushmalik601@gmail.com".equalsIgnoreCase(current.getEmail()) ||
            !current.isEmailVerified()) {
            return;
        }

        baseScreen();
        content.addView(text("ADMIN REVIEW", 23, WHITE, true));
        TextView taskHeading = text("TASK MANAGEMENT", 20, WHITE, true);
        taskHeading.setPadding(0, dp(22), 0, dp(10));
        content.addView(taskHeading);

        Button createTask = button("+ CREATE NEW TASK");
        content.addView(createTask, buttonParams());
        createTask.setOnClickListener(v -> showTaskEditor(null));

        Button usersButton = button("ALL USERS & EARNINGS");
        content.addView(usersButton, buttonParams());
        usersButton.setOnClickListener(v -> showAdminUsers());

        Button promoButton = button("🎁  PROMO CODE MANAGER");
        content.addView(promoButton, buttonParams());
        promoButton.setOnClickListener(v -> showAdminPromos());

        loadAdminTasks();
        loadWithdrawalRequests();


        db.collection("submissions")
            .whereEqualTo("status", "pending")
            .get()
            .addOnSuccessListener(snapshot -> {
                if (snapshot.isEmpty()) {
                    content.addView(text("No pending submissions.",
                        15, MUTED, false));
                    return;
                }

                for (com.google.firebase.firestore.DocumentSnapshot doc
                        : snapshot.getDocuments()) {
                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(15), dp(15), dp(15), dp(15));
                    card.setBackground(shape(CARD, 16));

                    card.addView(text(
                        doc.getString("taskTitle") == null
                            ? "Task" : doc.getString("taskTitle"),
                        17, WHITE, true));

                    card.addView(text(
                        "User: " + doc.getString("username"),
                        13, MUTED, false));

                    card.addView(text(
                        "Proof: " + doc.getString("proof"),
                        13, MUTED, false));

                    String screenshotPath = doc.getString("screenshotPath");
                    if (screenshotPath != null && !screenshotPath.isEmpty()) {
                        addAdminScreenshotPreview(card, current, screenshotPath);
                    }


                    Object rv = doc.get("reward");
                    long reward = rv instanceof Number
                        ? ((Number) rv).longValue() : 0;
                    card.addView(text("Reward: " + reward + " coins",
                        14, GOLD, true));

                    Button approve = button("APPROVE");
                    card.addView(approve, buttonParams());
                    approve.setOnClickListener(v ->
                        approveSubmission(doc.getId()));

                    Button reject = button("REJECT");
                    card.addView(reject, buttonParams());
                    reject.setOnClickListener(v ->
                        rejectSubmission(doc.getId()));

                    LinearLayout.LayoutParams cp =
                        new LinearLayout.LayoutParams(-1, -2);
                    cp.topMargin = dp(12);
                    content.addView(card, cp);
                }
            })
            .addOnFailureListener(e ->
                content.addView(text("Could not load pending submissions.",
                    14, MUTED, false)));
    }


    private void loadAdminTasks() {
        db.collection("tasks").get()
            .addOnSuccessListener(snapshot -> {
                if (snapshot.isEmpty()) {
                    content.addView(text("No tasks created yet.",
                        14, MUTED, false));
                    return;
                }

                for (com.google.firebase.firestore.DocumentSnapshot doc
                        : snapshot.getDocuments()) {
                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(14), dp(14), dp(14), dp(14));
                    card.setBackground(premiumGlassBackground());

                    String title = doc.getString("title");
                    Object rv = doc.get("reward");
                    long reward = rv instanceof Number
                        ? ((Number) rv).longValue() : 0;
                    boolean active = Boolean.TRUE.equals(doc.get("active"));

                    card.addView(text(title == null ? "Untitled task" : title,
                        16, WHITE, true));
                    card.addView(text("Reward: " + reward + " coins",
                        13, MUTED, false));
                    card.addView(text(active ? "● ACTIVE" : "○ INACTIVE",
                        13, active ? Color.rgb(35, 135, 80) : MUTED, true));

                    Button edit = button("EDIT TASK");
                    card.addView(edit, buttonParams());
                    edit.setOnClickListener(v -> showTaskEditor(doc));

                    Button toggle = button(active ? "DEACTIVATE" : "ACTIVATE");
                    card.addView(toggle, buttonParams());
                    toggle.setOnClickListener(v ->
                        db.collection("tasks").document(doc.getId())
                            .update("active", !active)
                            .addOnSuccessListener(x -> {
                                Toast.makeText(this, "Task status updated",
                                    Toast.LENGTH_SHORT).show();
                                showAdminReview();
                            })
                            .addOnFailureListener(e ->
                                Toast.makeText(this, "Update failed: " + e.getMessage(),
                                    Toast.LENGTH_LONG).show()));

                    LinearLayout.LayoutParams cp =
                        new LinearLayout.LayoutParams(-1, -2);
                    cp.topMargin = dp(10);
                    content.addView(card, cp);
                }
            })
            .addOnFailureListener(e ->
                Toast.makeText(this, "Could not load tasks",
                    Toast.LENGTH_SHORT).show());
    }

    private void showTaskEditor(
            com.google.firebase.firestore.DocumentSnapshot existing) {

        boolean editing = existing != null;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(8), dp(5), dp(8), dp(5));

        EditText title = new EditText(this);
        title.setHint("Task title");
        EditText description = new EditText(this);
        description.setHint("Task description");
        EditText url = new EditText(this);
        url.setHint("Task URL");
        url.setInputType( android.text.InputType.TYPE_TEXT_VARIATION_URI);
        EditText reward = new EditText(this);
        reward.setHint("Reward coins");
        reward.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        if (editing) {
            title.setText(existing.getString("title"));
            description.setText(existing.getString("description"));
            url.setText(existing.getString("url"));
            Object oldReward = existing.get("reward");
            if (oldReward instanceof Number)
                reward.setText(String.valueOf(((Number) oldReward).longValue()));
        }

        form.addView(title);
        form.addView(description);
        form.addView(url);
        form.addView(reward);

        new android.app.AlertDialog.Builder(this)
            .setTitle(editing ? "Edit Task" : "Create New Task")
            .setView(form)
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("SAVE", (dialog, which) -> {
                String taskTitle = title.getText().toString().trim();
                String taskDescription = description.getText().toString().trim();
                String taskUrl = url.getText().toString().trim();
                String rewardText = reward.getText().toString().trim();

                if (taskTitle.isEmpty() || rewardText.isEmpty()) {
                    Toast.makeText(this, "Title and reward are required",
                        Toast.LENGTH_SHORT).show();
                    return;
                }

                long coins;
                try {
                    coins = Long.parseLong(rewardText);
                    if (coins <= 0 || coins > 1000000) throw new NumberFormatException();
                } catch (NumberFormatException ex) {
                    Toast.makeText(this, "Enter a valid reward amount",
                        Toast.LENGTH_SHORT).show();
                    return;
                }

                Map<String, Object> data = new HashMap<>();
                data.put("title", taskTitle);
                data.put("description", taskDescription);
                data.put("url", taskUrl);
                data.put("reward", coins);

                if (editing) {
                    db.collection("tasks").document(existing.getId())
                        .update(data)
                        .addOnSuccessListener(x -> {
                            Toast.makeText(this, "Task updated",
                                Toast.LENGTH_SHORT).show();
                            showAdminReview();
                        })
                        .addOnFailureListener(e ->
                            Toast.makeText(this, "Save failed: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
                } else {
                    data.put("active", true);
                    data.put("createdAt", FieldValue.serverTimestamp());
                    db.collection("tasks").add(data)
                        .addOnSuccessListener(x -> {
                            Toast.makeText(this, "Task created successfully",
                                Toast.LENGTH_SHORT).show();
                            showAdminReview();
                        })
                        .addOnFailureListener(e ->
                            Toast.makeText(this, "Create failed: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
                }
            })
            .show();
    }

    private void approveSubmission(String submissionId) {
        FirebaseUser current = auth.getCurrentUser();
        if (current == null ||
            !"peeyushmalik601@gmail.com".equalsIgnoreCase(current.getEmail()) ||
            !current.isEmailVerified()) {
            return;
        }

        com.google.firebase.firestore.DocumentReference submissionRef =
            db.collection("submissions").document(submissionId);

        com.google.firebase.firestore.DocumentReference transactionRef =
            db.collection("transactions").document();

        db.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot submission =
                transaction.get(submissionRef);

            if (!submission.exists() ||
                !"pending".equals(submission.getString("status"))) {
                throw new IllegalStateException("Already reviewed or missing.");
            }

            String uid = submission.getString("userId");
            String taskId = submission.getString("taskId");

            if (uid == null || taskId == null) {
                throw new IllegalStateException("Missing user or task.");
            }

            com.google.firebase.firestore.DocumentReference taskRef =
                db.collection("tasks").document(taskId);

            com.google.firebase.firestore.DocumentSnapshot task =
                transaction.get(taskRef);

            if (!task.exists()) {
                throw new IllegalStateException("Original task not found.");
            }

            Object rv = task.get("reward");
            long reward = rv instanceof Number
                ? ((Number) rv).longValue() : 0;

            if (reward <= 0 || reward > 1000000) {
                throw new IllegalStateException("Invalid original task reward.");
            }

            com.google.firebase.firestore.DocumentReference userRef =
                db.collection("users").document(uid);

            com.google.firebase.firestore.DocumentSnapshot userDoc =
                transaction.get(userRef);

            if (!userDoc.exists()) {
                throw new IllegalStateException("User account not found.");
            }

            Object bv = userDoc.get("balance");
            long oldBalance = bv instanceof Number
                ? ((Number) bv).longValue() : 0;

            if (oldBalance < 0 || oldBalance > Long.MAX_VALUE - reward) {
                throw new IllegalStateException("Invalid user balance.");
            }

            transaction.update(userRef, "balance", oldBalance + reward);

            transaction.update(submissionRef,
                "status", "approved",
                "reviewedAt", FieldValue.serverTimestamp());

            Map<String, Object> ledger = new HashMap<>();
            ledger.put("userId", uid);
            ledger.put("type", "task_reward");
            ledger.put("amount", reward);
            ledger.put("taskId", taskId);
            ledger.put("description",
                "Approved task: " + task.getString("title"));
            ledger.put("createdAt", FieldValue.serverTimestamp());

            transaction.set(transactionRef, ledger);

            com.google.firebase.firestore.DocumentReference notificationRef =
                db.collection("notifications").document();
            Map<String, Object> notification = new HashMap<>();
            notification.put("userId", uid);
            notification.put("type", "task_approved");
            notification.put("title", "Task approved!");
            notification.put("message", "Your task was approved. " + reward + " coins credited.");
            notification.put("read", false);
            notification.put("createdAt", FieldValue.serverTimestamp());
            transaction.set(notificationRef, notification);

            return null;

        }).addOnSuccessListener(result -> {
            Toast.makeText(this, "Approved and coins credited!",
                Toast.LENGTH_LONG).show();
            showAdminReview();
        }).addOnFailureListener(e ->
            Toast.makeText(this, "Approval failed: " + e.getMessage(),
                Toast.LENGTH_LONG).show());
    }

    private void rejectSubmission(String submissionId) {
        FirebaseUser current = auth.getCurrentUser();
        if (current == null ||
            !"peeyushmalik601@gmail.com".equalsIgnoreCase(current.getEmail()) ||
            !current.isEmailVerified()) {
            return;
        }

        db.collection("submissions").document(submissionId)
            .update("status", "rejected",
                    "reviewedAt", FieldValue.serverTimestamp())
            .addOnSuccessListener(v -> {
                db.collection("submissions").document(submissionId).get()
                    .addOnSuccessListener(doc -> createNotification(
                        doc.getString("userId"),
                        "task_rejected",
                        "Task rejected",
                        "Your proof was rejected. You can submit again."
                    ));
                android.widget.Toast.makeText(this, "Submission rejected.",
                    android.widget.Toast.LENGTH_SHORT).show();
                showAdminReview();
            })
            .addOnFailureListener(e ->
                android.widget.Toast.makeText(this,
                    "Could not reject: " + e.getMessage(),
                    android.widget.Toast.LENGTH_LONG).show());
    }



    // ===== CRAZY COINS NOTIFICATIONS & REWARDS =====

    private boolean isCrazyCoinsAdmin(FirebaseUser user) {
        return user != null
            && "peeyushmalik601@gmail.com".equalsIgnoreCase(user.getEmail())
            && user.isEmailVerified();
    }

    private void createSubmissionNotification(FirebaseUser user, String taskTitle) {
        if (user == null) return;
        Map<String, Object> n = new HashMap<>();
        n.put("userId", user.getUid());
        n.put("type", "task_submitted");
        n.put("title", "Task submitted");
        n.put("message", "Your proof for " + taskTitle + " is waiting for review.");
        n.put("read", false);
        n.put("createdAt", FieldValue.serverTimestamp());
        db.collection("notifications").add(n);
    }

    // Called only by admin-side actions.
    private void createNotification(String uid, String type,
                                    String title, String messageText) {
        if (uid == null || uid.trim().isEmpty()) return;
        Map<String, Object> n = new HashMap<>();
        n.put("userId", uid);
        n.put("type", type);
        n.put("title", title);
        n.put("message", messageText);
        n.put("read", false);
        n.put("createdAt", FieldValue.serverTimestamp());
        db.collection("notifications").add(n);
    }



    private void startNotificationListener(FirebaseUser user) {
        if (user == null || !user.isEmailVerified()
                || isCrazyCoinsAdmin(user)
                || notificationListener != null) {
            return;
        }

        notificationListener = db.collection("notifications")
            .whereEqualTo("userId", user.getUid())
            .addSnapshotListener((snapshot, error) -> {
                if (error != null || snapshot == null
                        || isFinishing() || isDestroyed()) {
                    return;
                }

                for (com.google.firebase.firestore.DocumentSnapshot d
                        : snapshot.getDocuments()) {
                    String type = d.getString("type");
                    boolean read = Boolean.TRUE.equals(d.getBoolean("read"));

                    if (!read && ("voucher_ready".equals(type)
                            || "broadcast".equals(type))
                            && popupSeenIds.add(d.getId())) {
                        popupQueue.add(d);
                    }
                }

                showNextQueuedNotificationPopup();
            });
    }

    private void showNextQueuedNotificationPopup() {
        if (popupShowing || popupQueue.isEmpty()
                || isFinishing() || isDestroyed()) {
            return;
        }

        com.google.firebase.firestore.DocumentSnapshot d =
            popupQueue.remove(0);

        popupShowing = true;

        android.app.AlertDialog dialog =
            new android.app.AlertDialog.Builder(this)
                .setTitle(d.getString("title") == null
                    ? "Crazy Coins" : d.getString("title"))
                .setMessage(d.getString("message") == null
                    ? "" : d.getString("message"))
                .setCancelable(false)
                .setPositiveButton("GOT IT", null)
                .setNegativeButton("LATER", null)
                .create();

        dialog.setOnShowListener(unused -> {
            dialog.getButton(-1).setOnClickListener(v -> {
                dialog.getButton(-1).setEnabled(false);
                d.getReference().update("read", true)
                    .addOnCompleteListener(task -> {
                        popupShowing = false;
                        dialog.dismiss();
                        showNextQueuedNotificationPopup();
                    });
            });

            dialog.getButton(-2).setOnClickListener(v -> {
                popupShowing = false;
                dialog.dismiss();
                showNextQueuedNotificationPopup();
            });
        });

        dialog.show();
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        startNotificationListener(user);
    }

    @Override
    protected void onStop() {
        if (notificationListener != null) {
            notificationListener.remove();
            notificationListener = null;
        }

        popupQueue.clear();
        popupSeenIds.clear();
        popupShowing = false;

        super.onStop();
    }

    private void showBroadcastDialog(FirebaseUser admin) {
        if (!isCrazyCoinsAdmin(admin)) return;

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(8), dp(8), dp(8), dp(4));

        EditText titleInput = new EditText(this);
        titleInput.setSingleLine(true);
        titleInput.setHint("Notification title");

        EditText messageInput = new EditText(this);
        messageInput.setHint("Write message for all users");
        messageInput.setMinLines(3);
        messageInput.setGravity(Gravity.TOP);

        form.addView(titleInput);
        form.addView(messageInput);

        new android.app.AlertDialog.Builder(this)
            .setTitle("Broadcast to all users")
            .setView(form)
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("SEND TO ALL", (dialog, which) -> {
                String title = titleInput.getText().toString().trim();
                String msg = messageInput.getText().toString().trim();

                if (title.isEmpty() || msg.isEmpty()
                        || title.length() > 100 || msg.length() > 1000) {
                    Toast.makeText(this,
                        "Enter a valid title and message (max 1000 characters).",
                        Toast.LENGTH_LONG).show();
                    return;
                }
                sendBroadcastToAllUsers(admin, title, msg);
            })
            .show();
    }

    private void sendBroadcastToAllUsers(
            FirebaseUser admin, String title, String msg) {
        if (!isCrazyCoinsAdmin(admin)) return;

        db.collection("users").get()
            .addOnSuccessListener(snapshot -> {
                if (snapshot.isEmpty()) {
                    Toast.makeText(this, "No users found.",
                        Toast.LENGTH_LONG).show();
                    return;
                }
                List<com.google.firebase.firestore.DocumentSnapshot> users =
                    snapshot.getDocuments();
                sendBroadcastChunk(users, 0, title, msg);
            })
            .addOnFailureListener(e ->
                Toast.makeText(this, "Could not load users: "
                    + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void sendBroadcastChunk(
            List<com.google.firebase.firestore.DocumentSnapshot> users,
            int start, String title, String msg) {
        if (start >= users.size()) {
            Toast.makeText(this, "Broadcast sent to " + users.size()
                + " users.", Toast.LENGTH_LONG).show();
            return;
        }

        int end = Math.min(start + 450, users.size());
        com.google.firebase.firestore.WriteBatch batch = db.batch();

        for (int i = start; i < end; i++) {
            String uid = users.get(i).getId();
            com.google.firebase.firestore.DocumentReference ref =
                db.collection("notifications").document();

            Map<String, Object> n = new HashMap<>();
            n.put("userId", uid);
            n.put("type", "broadcast");
            n.put("title", title);
            n.put("message", msg);
            n.put("read", false);
            n.put("createdAt", FieldValue.serverTimestamp());
            batch.set(ref, n);
        }

        batch.commit()
            .addOnSuccessListener(unused ->
                sendBroadcastChunk(users, end, title, msg))
            .addOnFailureListener(e ->
                Toast.makeText(this, "Broadcast failed: "
                    + e.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void showNotifications(FirebaseUser user) {
        if (user == null) return;
        baseScreen();
        TextView notificationHeading = text("NOTIFICATION CENTRE", 25, Color.rgb(35,43,57), true);
        notificationHeading.setPadding(0, dp(18), 0, dp(16));
        content.addView(notificationHeading);

        if (isCrazyCoinsAdmin(user)) {
            TextView adminAlerts = text("ADMIN ALERTS", 17, Color.rgb(157,113,38), true);
            adminAlerts.setPadding(0, dp(8), 0, dp(12));
            content.addView(adminAlerts);

            LinearLayout broadcastCard = new LinearLayout(this);
            broadcastCard.setOrientation(LinearLayout.VERTICAL);
            broadcastCard.setPadding(dp(16), dp(15), dp(16), dp(15));
            broadcastCard.setBackground(premiumGlassBackground());
            broadcastCard.setElevation(dp(3));
            broadcastCard.addView(text("SEND MESSAGE TO ALL USERS",
                16, Color.rgb(35,43,57), true));
            broadcastCard.addView(text(
                "Users will see a popup when they open the app.",
                13, MUTED, false));

            Button broadcastButton = button("CREATE BROADCAST");
            broadcastCard.addView(broadcastButton, buttonParams());
            broadcastButton.setOnClickListener(v ->
                showBroadcastDialog(user));

            LinearLayout.LayoutParams broadcastParams =
                new LinearLayout.LayoutParams(-1, -2);
            broadcastParams.bottomMargin = dp(16);
            content.addView(broadcastCard, broadcastParams);

            db.collection("submissions")
                .whereEqualTo("status", "pending")
                .get()
                .addOnSuccessListener(snapshot -> {
                    content.addView(text(
                        "Pending task submissions: " + snapshot.size(),
                        15, Color.rgb(35,43,57), true));
                    for (com.google.firebase.firestore.DocumentSnapshot d
                            : snapshot.getDocuments()) {
                        content.addView(text(
                            "Task: " + d.getString("taskTitle")
                                + "\nUser: " + d.getString("username"),
                            14, MUTED, false));
                    }
                });

            db.collection("withdrawals")
                .whereEqualTo("status", "pending")
                .get()
                .addOnSuccessListener(snapshot -> {
                    content.addView(text(
                        "Pending withdrawal requests: " + snapshot.size(),
                        15, GOLD, true));
                });

            Button review = button("OPEN ADMIN REVIEW");
            content.addView(review, buttonParams());
            review.setOnClickListener(v -> showAdminReview());
        } else {
            db.collection("notifications")
                .whereEqualTo("userId", user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        content.addView(text("No notifications yet.",
                            15, MUTED, false));
                        return;
                    }

                    for (com.google.firebase.firestore.DocumentSnapshot d
                            : snapshot.getDocuments()) {
                        String title = d.getString("title");
                        String messageText = d.getString("message");
                        boolean read = Boolean.TRUE.equals(d.getBoolean("read"));

                        LinearLayout card = new LinearLayout(this);
                        card.setOrientation(LinearLayout.VERTICAL);
                        card.setPadding(dp(14), dp(14), dp(14), dp(14));
                        card.setBackground(premiumGlassBackground());
                        card.setElevation(dp(3));

                        card.addView(text(
                            (read ? "" : "● NEW  ") +
                            (title == null ? "Notification" : title),
                            16, read ? Color.rgb(112,119,132) : Color.rgb(157,113,38), true));
                        card.addView(text(
                            messageText == null ? "" : messageText,
                            14, Color.rgb(65,73,87), false));

                        LinearLayout.LayoutParams lp =
                            new LinearLayout.LayoutParams(-1, -2);
                        lp.topMargin = dp(10);
                        content.addView(card, lp);
                    }
                })
                .addOnFailureListener(e ->
                    content.addView(text("Could not load notifications: "
                        + e.getMessage(), 13, MUTED, false)));
        }

        Button back = button("BACK");
        content.addView(back, buttonParams());
        back.setOnClickListener(v -> showDashboard(user));
    }

    // 200 coins = ₹1. Request is only charged when admin delivers a voucher.
    private void showWithdrawals(FirebaseUser user) {
    selectedTab = 2;
    baseScreen();

    TextView heading = text("REDEEM COINS", 25, WHITE, true);
    heading.setPadding(0, dp(18), 0, dp(5));
    content.addView(heading);

    TextView rate = text("200 coins = ₹1", 17, GOLD, true);
    rate.setPadding(0, dp(5), 0, dp(5));
    content.addView(rate);

    TextView info = text(
        "Choose a voucher amount and provider. Your request will be sent for admin processing.",
        13, MUTED, false);
    info.setPadding(0, 0, 0, dp(18));
    content.addView(info);

    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER);

    int[] rupees = {10, 20, 50};
    long[] coins = {2000L, 4000L, 10000L};

    for (int i = 0; i < rupees.length; i++) {
        final int amount = rupees[i];
        final long coinAmount = coins[i];

        LinearLayout option = premiumActionCard(
            "₹" + amount,
            "REDEEM",
            String.format(java.util.Locale.US, "%,d coins", coinAmount),
            () -> {
                String[] providers = {"Google Play", "Amazon Pay"};
                new android.app.AlertDialog.Builder(this)
                    .setTitle("Choose voucher type")
                    .setItems(providers, (dialog, which) ->
                        createWithdrawalRequest(
                            user, amount, coinAmount, providers[which]))
                    .show();
            });

        LinearLayout.LayoutParams op =
            new LinearLayout.LayoutParams(0, dp(125), 1);
        op.setMargins(dp(3), dp(4), dp(3), dp(4));
        row.addView(option, op);
    }

    content.addView(row, new LinearLayout.LayoutParams(-1, -2));

    TextView history = text("MY WITHDRAWAL REQUESTS", 17, WHITE, true);
    history.setPadding(0, dp(24), 0, dp(9));
    content.addView(history);

    db.collection("withdrawals")
        .whereEqualTo("userId", user.getUid())
        .get()
        .addOnSuccessListener(snapshot -> {
            if (snapshot.isEmpty()) {
                content.addView(text("No withdrawal requests yet.",
                    14, MUTED, false));
                return;
            }

            for (com.google.firebase.firestore.DocumentSnapshot d
                    : snapshot.getDocuments()) {
                String status = d.getString("status");
                String provider = d.getString("voucherType");
                Object amount = d.get("amount");
                Object coinValue = d.get("coins");

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(15), dp(14), dp(15), dp(14));
                card.setBackground(premiumGlassBackground());

                card.addView(text(
                    (provider == null ? "Voucher" : provider)
                        + " • ₹" + amount,
                    15, WHITE, true));
                card.addView(text(
                    String.valueOf(coinValue) + " coins",
                    13, MUTED, false));

                String state = status == null ? "UNKNOWN" : status.toUpperCase();
                int stateColor = "DELIVERED".equals(state)
                    ? Color.rgb(35, 150, 95)
                    : "PENDING".equals(state)
                        ? Color.rgb(205, 145, 35)
                        : "REJECTED".equals(state)
                            ? Color.rgb(215, 75, 75) : MUTED;

                TextView stateText = text("●  " + state, 13, stateColor, true);
                stateText.setPadding(0, dp(8), 0, 0);
                card.addView(stateText);

                LinearLayout.LayoutParams cp =
                    new LinearLayout.LayoutParams(-1, -2);
                cp.topMargin = dp(10);
                content.addView(card, cp);
            }
        })
        .addOnFailureListener(e ->
            content.addView(text("Could not load withdrawal requests.",
                14, MUTED, false)));

    Button back = button("BACK TO WALLET");
    LinearLayout.LayoutParams bp = buttonParams();
    bp.topMargin = dp(17);
    content.addView(back, bp);
    back.setOnClickListener(v -> showWallet(user));
}

    private void createWithdrawalRequest(FirebaseUser user, int rupees,
                                         long coins, String provider) {
        if (user == null) return;

        long expectedCoins = rupees * 200L;
        if ((rupees != 10 && rupees != 20 && rupees != 50)
                || coins != expectedCoins
                || (!"Google Play".equals(provider)
                    && !"Amazon Pay".equals(provider))) {
            Toast.makeText(this, "Invalid withdrawal request.",
                Toast.LENGTH_LONG).show();
            return;
        }

        com.google.firebase.firestore.DocumentReference userRef =
            db.collection("users").document(user.getUid());
        com.google.firebase.firestore.DocumentReference requestRef =
            db.collection("withdrawals").document();

        db.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot profile =
                transaction.get(userRef);

            if (!profile.exists()) {
                throw new IllegalStateException("User profile not found.");
            }

            Object value = profile.get("balance");
            long balance = value instanceof Number
                ? ((Number) value).longValue() : 0;

            if (balance < coins) {
                throw new IllegalStateException("Not enough coins.");
            }

            Map<String, Object> request = new HashMap<>();
            request.put("userId", user.getUid());
            request.put("amount", rupees);
            request.put("coins", coins);
            request.put("voucherType", provider);
            request.put("status", "pending");
            request.put("createdAt", FieldValue.serverTimestamp());

            transaction.set(requestRef, request);
            transaction.update(userRef,
                "balance", balance - coins,
                "lastWithdrawalId", requestRef.getId());

            return null;
        }).addOnSuccessListener(result -> {
            Toast.makeText(this, "Request submitted. Coins deducted.",
                Toast.LENGTH_LONG).show();
            showWithdrawals(user);
        }).addOnFailureListener(e ->
            Toast.makeText(this, "Request failed: " + e.getMessage(),
                Toast.LENGTH_LONG).show());
    }

    private void showRewards(FirebaseUser user) {
    selectedTab = 2;
    baseScreen();

    TextView heading = text("MY REWARDS", 25, WHITE, true);
    heading.setPadding(0, dp(18), 0, dp(5));
    content.addView(heading);

    TextView subtitle = text("Your delivered vouchers are stored here",
        14, MUTED, false);
    subtitle.setPadding(0, 0, 0, dp(15));
    content.addView(subtitle);

    db.collection("user_vouchers")
        .whereEqualTo("userId", user.getUid())
        .get()
        .addOnSuccessListener(snapshot -> {
            if (snapshot.isEmpty()) {
                LinearLayout empty = new LinearLayout(this);
                empty.setOrientation(LinearLayout.VERTICAL);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(dp(20), dp(28), dp(20), dp(28));
                empty.setBackground(premiumGlassBackground());
                empty.addView(text("🎁", 34, GOLD, true));
                TextView emptyTitle = text("NO VOUCHERS YET", 16, WHITE, true);
                emptyTitle.setPadding(0, dp(10), 0, dp(5));
                empty.addView(emptyTitle);
                TextView emptyMessage = text(
                    "Your delivered vouchers will appear here.",
                    13, MUTED, false);
                emptyMessage.setGravity(Gravity.CENTER);
                empty.addView(emptyMessage);
                content.addView(empty,
                    new LinearLayout.LayoutParams(-1, -2));
                return;
            }

            for (com.google.firebase.firestore.DocumentSnapshot d
                    : snapshot.getDocuments()) {
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(17), dp(17), dp(17), dp(17));
                card.setBackground(premiumGlassBackground());
                card.setElevation(dp(4));

                String provider = d.getString("voucherType");
                if (provider == null) provider = "Voucher";

                Object amount = d.get("amount");
                String code = d.getString("code");

                TextView providerText = text(provider.toUpperCase(),
                    17, GOLD, true);
                card.addView(providerText);

                TextView valueText = text("Voucher value: ₹" + amount,
                    14, WHITE, true);
                valueText.setPadding(0, dp(6), 0, dp(13));
                card.addView(valueText);

                TextView codeLabel = text("YOUR REDEEM CODE", 11, MUTED, true);
                card.addView(codeLabel);

                TextView codeText = text(
                    code == null || code.trim().isEmpty()
                        ? "Code unavailable" : code,
                    16, WHITE, true);
                codeText.setPadding(dp(12), dp(13), dp(12), dp(13));
                codeText.setBackground(shape(Color.rgb(242, 238, 228), 12));
                codeText.setGravity(Gravity.CENTER);
                card.addView(codeText);

                codeText.setOnClickListener(v -> copyVoucherCode(code));

                Button copy = button("COPY CODE");
                LinearLayout.LayoutParams copyParams = buttonParams();
                copyParams.topMargin = dp(10);
                card.addView(copy, copyParams);
                copy.setOnClickListener(v -> copyVoucherCode(code));

                LinearLayout.LayoutParams cp =
                    new LinearLayout.LayoutParams(-1, -2);
                cp.topMargin = dp(13);
                content.addView(card, cp);
            }
        })
        .addOnFailureListener(e ->
            content.addView(text("Could not load rewards: " + e.getMessage(),
                14, MUTED, false)));

    Button back = button("BACK TO WALLET");
    LinearLayout.LayoutParams bp = buttonParams();
    bp.topMargin = dp(17);
    content.addView(back, bp);
    back.setOnClickListener(v -> showWallet(user));
}

    // Admin-only queue. Voucher codes are entered manually by the admin.
    private void loadWithdrawalRequests() {
        content.addView(text("WITHDRAWAL REQUESTS", 20, GOLD, true));

        db.collection("withdrawals")
            .whereEqualTo("status", "pending")
            .get()
            .addOnSuccessListener(snapshot -> {
                if (snapshot.isEmpty()) {
                    content.addView(text("No pending withdrawal requests.",
                        14, MUTED, false));
                    return;
                }

                for (com.google.firebase.firestore.DocumentSnapshot d
                        : snapshot.getDocuments()) {
                    String id = d.getId();
                    String uid = d.getString("userId");
                    String provider = d.getString("voucherType");
                    Object amount = d.get("amount");
                    Object coins = d.get("coins");

                    LinearLayout card = new LinearLayout(this);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setPadding(dp(14), dp(14), dp(14), dp(14));
                    card.setBackground(shape(CARD, 14));

                    card.addView(text(
                        "User: " + uid + "\n" + provider
                            + "\n₹" + amount + " • " + coins + " coins",
                        14, WHITE, true));

                    Button deliver = button("ENTER CODE & DELIVER");
                    card.addView(deliver, buttonParams());
                    deliver.setOnClickListener(v ->
                        showVoucherCodeDialog(id, uid));

                    Button reject = button("REJECT REQUEST");
                    card.addView(reject, buttonParams());
                    reject.setOnClickListener(v -> rejectWithdrawal(id, uid));

                    LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(-1, -2);
                    lp.topMargin = dp(10);
                    content.addView(card, lp);
                }
            })
            .addOnFailureListener(e ->
                content.addView(text("Could not load withdrawals: "
                    + e.getMessage(), 14, MUTED, false)));
    }

    private void showVoucherCodeDialog(String withdrawalId, String uid) {
        EditText codeInput = new EditText(this);
        codeInput.setSingleLine(true);
        codeInput.setHint("Enter actual purchased voucher code");

        new android.app.AlertDialog.Builder(this)
            .setTitle("Deliver voucher")
            .setMessage("Only enter a genuine voucher code purchased by the admin.")
            .setView(codeInput)
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("DELIVER", (dialog, which) -> {
                String code = codeInput.getText().toString().trim();
                if (code.isEmpty()) {
                    Toast.makeText(this, "Voucher code is required.",
                        Toast.LENGTH_LONG).show();
                    return;
                }
                deliverVoucher(withdrawalId, uid, code);
            })
            .show();
    }

    private void deliverVoucher(String withdrawalId, String uid, String code) {
        FirebaseUser admin = auth.getCurrentUser();
        if (!isCrazyCoinsAdmin(admin)) return;

        if (code == null || code.trim().isEmpty()) {
            Toast.makeText(this, "Enter a valid voucher code.",
                Toast.LENGTH_SHORT).show();
            return;
        }

        com.google.firebase.firestore.DocumentReference requestRef =
            db.collection("withdrawals").document(withdrawalId);
        com.google.firebase.firestore.DocumentReference voucherRef =
            db.collection("user_vouchers").document(withdrawalId);
        com.google.firebase.firestore.DocumentReference notificationRef =
            db.collection("notifications").document();

        db.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot request =
                transaction.get(requestRef);
            com.google.firebase.firestore.DocumentSnapshot existingVoucher =
                transaction.get(voucherRef);

            if (!request.exists()
                    || !"pending".equals(request.getString("status"))
                    || !uid.equals(request.getString("userId"))
                    || existingVoucher.exists()) {
                throw new IllegalStateException("Request already processed or invalid.");
            }

            Object coinValue = request.get("coins");
            Object rupeeValue = request.get("amount");
            long coins = coinValue instanceof Number
                ? ((Number) coinValue).longValue() : 0;
            long rupees = rupeeValue instanceof Number
                ? ((Number) rupeeValue).longValue() : 0;

            if ((rupees != 10 && rupees != 20 && rupees != 50)
                    || coins != rupees * 200L) {
                throw new IllegalStateException("Invalid withdrawal amount.");
            }

            String provider = request.getString("voucherType");
            if (!"Google Play".equals(provider)
                    && !"Amazon Pay".equals(provider)) {
                throw new IllegalStateException("Invalid voucher provider.");
            }

            transaction.update(requestRef,
                "status", "delivered",
                "deliveredAt", FieldValue.serverTimestamp());

            Map<String, Object> voucher = new HashMap<>();
            voucher.put("userId", uid);
            voucher.put("withdrawalId", withdrawalId);
            voucher.put("voucherType", provider);
            voucher.put("amount", rupees);
            voucher.put("code", code.trim());
            voucher.put("createdAt", FieldValue.serverTimestamp());
            transaction.set(voucherRef, voucher);

            Map<String, Object> notification = new HashMap<>();
            notification.put("userId", uid);
            notification.put("type", "voucher_ready");
            notification.put("title", "Your voucher is ready!");
            notification.put("message", provider + " voucher worth ₹"
                + rupees + " has been delivered to My Rewards.");
            notification.put("read", false);
            notification.put("createdAt", FieldValue.serverTimestamp());
            transaction.set(notificationRef, notification);

            return null;
        }).addOnSuccessListener(result -> {
            Toast.makeText(this, "Voucher delivered successfully.",
                Toast.LENGTH_LONG).show();
            showAdminReview();
        }).addOnFailureListener(e ->
            Toast.makeText(this, "Delivery failed: " + e.getMessage(),
                Toast.LENGTH_LONG).show());
    }

    private void rejectWithdrawal(String withdrawalId, String uid) {
        FirebaseUser admin = auth.getCurrentUser();
        if (!isCrazyCoinsAdmin(admin)) return;

        com.google.firebase.firestore.DocumentReference requestRef =
            db.collection("withdrawals").document(withdrawalId);
        com.google.firebase.firestore.DocumentReference userRef =
            db.collection("users").document(uid);
        com.google.firebase.firestore.DocumentReference notificationRef =
            db.collection("notifications").document();

        db.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot request =
                transaction.get(requestRef);
            com.google.firebase.firestore.DocumentSnapshot profile =
                transaction.get(userRef);

            if (!request.exists()
                    || !"pending".equals(request.getString("status"))
                    || !uid.equals(request.getString("userId"))
                    || !profile.exists()) {
                throw new IllegalStateException("Request already processed or invalid.");
            }

            Object coinValue = request.get("coins");
            long coins = coinValue instanceof Number
                ? ((Number) coinValue).longValue() : 0;
            Object balanceValue = profile.get("balance");
            long balance = balanceValue instanceof Number
                ? ((Number) balanceValue).longValue() : 0;

            if (coins <= 0 || balance < 0
                    || balance > Long.MAX_VALUE - coins) {
                throw new IllegalStateException("Invalid refund balance.");
            }

            transaction.update(userRef, "balance", balance + coins);
            transaction.update(requestRef,
                "status", "rejected",
                "reviewedAt", FieldValue.serverTimestamp());

            Map<String, Object> notification = new HashMap<>();
            notification.put("userId", uid);
            notification.put("type", "withdrawal_rejected");
            notification.put("title", "Withdrawal rejected");
            notification.put("message", coins + " coins have been refunded.");
            notification.put("read", false);
            notification.put("createdAt", FieldValue.serverTimestamp());
            transaction.set(notificationRef, notification);

            return null;
        }).addOnSuccessListener(result -> {
            Toast.makeText(this, "Rejected. Coins refunded.",
                Toast.LENGTH_LONG).show();
            showAdminReview();
        }).addOnFailureListener(e ->
            Toast.makeText(this, "Could not reject: " + e.getMessage(),
                Toast.LENGTH_LONG).show());
    }


}
