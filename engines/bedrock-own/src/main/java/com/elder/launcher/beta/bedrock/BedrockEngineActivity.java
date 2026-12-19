package com.elder.launcher.beta.bedrock;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import com.movtery.zalithlauncher.R;

public final class BedrockEngineActivity extends Activity {
    private static final String MINECRAFT_PACKAGE = "com.mojang.minecraftpe";
    private static final int BACKGROUND = Color.rgb(10, 10, 10);
    private static final int CARD = Color.rgb(26, 26, 26);
    private static final int GREEN = Color.rgb(0, 255, 140);
    private static final int WHITE = Color.WHITE;
    private static final int MUTED = Color.rgb(170, 170, 170);
    private LinearLayout content;
    private Boolean minecraftInstalled;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        content.setPadding(padding, dp(18), padding, dp(28));
        scroll.addView(content);
        setContentView(scroll);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        logo.setContentDescription("Elder Launcher BETA logo");
        header.addView(logo, new LinearLayout.LayoutParams(dp(54), dp(54)));
        LinearLayout title = new LinearLayout(this);
        title.setOrientation(LinearLayout.VERTICAL);
        title.setPadding(dp(12), 0, 0, 0);
        title.addView(text("ELDER LAUNCHER BETA", 17, GREEN, true));
        title.addView(text("BEDROCK INTEGRATION", 12, MUTED, true));
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        content.addView(header);
        addText("MADE BY HAMID | MADE IN PAKISTAN", 13, MUTED, true);
        addSpace(18);

        boolean installed = isMinecraftInstalled();
        minecraftInstalled = installed;
        addCard("BEDROCK STATUS",
                installed
                        ? "Minecraft is installed. Launch it with the button below."
                        : "Minecraft was not found. Install the official game to play Bedrock Edition.");
        addSpace(10);
        addButton(installed ? "PLAY MINECRAFT" : "INSTALL MINECRAFT", true,
                installed ? this::launchMinecraft : this::openMinecraftListing);
        addSpace(18);

        addText("VERSION MANAGER", 17, GREEN, true);
        addFeature("Version Manager", "Bedrock versions are supplied and updated by the installed Minecraft app.");
        addFeature("Worlds / Maps", "Choose worlds inside Minecraft. This beta does not import maps or select a world automatically.");
        addFeature("Skins & Capes", "Manage skins and capes through Minecraft's own profile and dressing room.");
        addFeature("Shaders", "Graphics options are managed by Minecraft. External shader installation is not provided here.");
        addFeature("Resource Packs", "Manage installed resource packs in Minecraft. This engine does not import pack files.");
        addSpace(8);

        addText("SMART CONTROLS", 17, GREEN, true);
        addText("Local preferences only; Minecraft does not currently consume these settings.", 13, MUTED, false);
        addSpace(8);
        addControlSwitch("Touch controls hidden", "touch_hidden", false);
        addControlSwitch("Touch mode", "touch_mode", true);
        addMouseModeChoices();

        addSpace(18);
        addText("Minecraft by Mojang. Elder Launcher is not affiliated with Mojang.", 12, MUTED, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (minecraftInstalled != null && minecraftInstalled != isMinecraftInstalled()) {
            recreate();
        }
    }

    private boolean isMinecraftInstalled() {
        try {
            getPackageManager().getPackageInfo(MINECRAFT_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException notInstalled) {
            return false;
        }
    }

    private void launchMinecraft() {
        Intent launchIntent;
        try {
            launchIntent = getPackageManager().getLaunchIntentForPackage(MINECRAFT_PACKAGE);
        } catch (SecurityException error) {
            showError(error.getLocalizedMessage() == null
                    ? "Android denied access to Minecraft."
                    : error.getLocalizedMessage());
            return;
        }
        if (launchIntent == null) {
            if (isMinecraftInstalled()) {
                showError("Minecraft is installed, but Android could not find its launch activity.");
            } else {
                openMinecraftListing();
            }
            return;
        }
        try {
            startActivity(launchIntent);
        } catch (ActivityNotFoundException | SecurityException error) {
            showError(error.getLocalizedMessage() == null
                    ? "Android could not open Minecraft."
                    : error.getLocalizedMessage());
        }
    }

    private void openMinecraftListing() {
        Uri storeUri = Uri.parse("market://details?id=" + MINECRAFT_PACKAGE);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, storeUri));
        } catch (ActivityNotFoundException | SecurityException storeError) {
            Uri webUri = Uri.parse("https://play.google.com/store/apps/details?id=" + MINECRAFT_PACKAGE);
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, webUri));
            } catch (ActivityNotFoundException | SecurityException webError) {
                showError(webError.getLocalizedMessage() == null
                        ? "No app is available to open the Minecraft listing."
                        : webError.getLocalizedMessage());
            }
        }
    }

    private void addFeature(String title, String detail) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(14));
        card.setBackground(rounded(CARD, 14, GREEN));
        card.addView(text(title, 15, WHITE, true));

        TextView description = text(detail, 13, MUTED, false);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(-1, -2);
        descriptionParams.topMargin = dp(6);
        descriptionParams.bottomMargin = dp(8);
        card.addView(description, descriptionParams);
        card.addView(createButton("OPEN IN MINECRAFT", false, this::launchMinecraft),
                new LinearLayout.LayoutParams(-1, dp(48)));
        content.addView(card);
        addSpace(8);
    }

    private void addControlSwitch(String title, String key, boolean defaultValue) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(12), dp(10));
        row.setBackground(rounded(CARD, 12, GREEN));

        TextView label = text(title, 14, WHITE, true);
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));

        Switch toggle = new Switch(this);
        toggle.setButtonTintList(ColorStateList.valueOf(GREEN));
        toggle.setChecked(getSharedPreferences("elder_beta", MODE_PRIVATE).getBoolean(key, defaultValue));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            getSharedPreferences("elder_beta", MODE_PRIVATE).edit().putBoolean(key, checked).apply();
        });
        row.addView(toggle);
        content.addView(row);
        addSpace(7);
    }

    private void addMouseModeChoices() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(12), dp(10));
        card.setBackground(rounded(CARD, 12, GREEN));
        card.addView(text("Mouse mode", 14, WHITE, true));

        RadioGroup choices = new RadioGroup(this);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        RadioButton automatic = new RadioButton(this);
        automatic.setId(View.generateViewId());
        automatic.setText("Auto");
        automatic.setTextColor(WHITE);
        automatic.setButtonTintList(ColorStateList.valueOf(GREEN));
        RadioButton manual = new RadioButton(this);
        manual.setId(View.generateViewId());
        manual.setText("Manual");
        manual.setTextColor(WHITE);
        manual.setButtonTintList(ColorStateList.valueOf(GREEN));
        choices.addView(automatic);
        choices.addView(manual);

        boolean useAutomatic = getSharedPreferences("elder_beta", MODE_PRIVATE)
                .getBoolean("mouse_auto", true);
        choices.check(useAutomatic ? automatic.getId() : manual.getId());
        choices.setOnCheckedChangeListener((group, checkedId) -> {
            getSharedPreferences("elder_beta", MODE_PRIVATE).edit()
                    .putBoolean("mouse_auto", checkedId == automatic.getId())
                    .putBoolean("mouse_manual", checkedId == manual.getId())
                    .apply();
        });
        card.addView(choices);
        content.addView(card);
        addSpace(7);
    }

    private void addCard(String title, String detail) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(14));
        card.setBackground(rounded(CARD, 14, GREEN));
        card.addView(text(title, 15, WHITE, true));
        TextView description = text(detail, 13, MUTED, false);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(-1, -2);
        descriptionParams.topMargin = dp(6);
        card.addView(description, descriptionParams);
        content.addView(card);
    }

    private void addButton(String title, boolean primary, Runnable action) {
        Button button = createButton(title, primary, action);
        content.addView(button, new LinearLayout.LayoutParams(-1, dp(52)));
    }

    private Button createButton(String title, boolean primary, Runnable action) {
        Button button = new Button(this);
        button.setText(title);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setTextColor(primary ? BACKGROUND : WHITE);
        button.setBackground(rounded(primary ? GREEN : CARD, 12, GREEN));
        button.setOnClickListener(view -> action.run());
        return button;
    }

    private void addText(String value, int size, int color, boolean bold) {
        content.addView(text(value, size, color, bold));
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        if (bold) {
            label.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        }
        label.setLineSpacing(dp(2), 1f);
        return label;
    }

    private void addSpace(int height) {
        content.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }

    private GradientDrawable rounded(int fill, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private void showError(String message) {
        new AlertDialog.Builder(this)
                .setTitle("Unable to open Minecraft")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }
}
