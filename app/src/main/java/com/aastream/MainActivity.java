package com.aastream;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private static final int PADDING_PX = 48;
    private static final int SPACING_PX = 32;

    private ActivityResultLauncher<Intent> allFilesLauncher;
    private boolean launchedSettings = false;
    private boolean readyUiShown = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        allFilesLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> updateUiForPermissionState(true)
        );

        if (hasAllFilesAccess()) {
            showReadyUi();
        } else {
            requestAllFilesAccess();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (launchedSettings && hasAllFilesAccess()) {
            showReadyUi();
        }
    }

    private void updateUiForPermissionState(boolean showDeniedToast) {
        if (hasAllFilesAccess()) {
            showReadyUi();
        } else {
            if (showDeniedToast) {
                showToast("All files access is required to continue.");
            }
            showPermissionNeededUi();
        }
    }

    private boolean hasAllFilesAccess() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager();
    }

    private void requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            showReadyUi();
            return;
        }

        launchedSettings = true;
        Intent appIntent = new Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:" + getPackageName())
        );

        try {
            allFilesLauncher.launch(appIntent);
        } catch (Exception e) {
            allFilesLauncher.launch(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
        }
    }

    private void showReadyUi() {
        if (readyUiShown) {
            return;
        }
        readyUiShown = true;

        renderStatusScreen(
                "All files access granted.\nAAStream is ready for Android Auto.",
                18f
        );
    }

    private void showPermissionNeededUi() {
        readyUiShown = false;

        renderActionScreen(
                "All files access is required to load media on Android Auto.",
                16f,
                "Grant Permission",
                this::requestAllFilesAccess
        );
    }

    private void renderStatusScreen(String message, float textSizeSp) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(PADDING_PX, PADDING_PX, PADDING_PX, PADDING_PX);

        TextView textView = new TextView(this);
        textView.setText(message);
        textView.setTextSize(textSizeSp);
        textView.setGravity(Gravity.CENTER);

        layout.addView(textView);
        setContentView(layout);
    }

    private void renderActionScreen(String message, float textSizeSp, String buttonLabel, Runnable onButtonClick) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(PADDING_PX, PADDING_PX, PADDING_PX, PADDING_PX);

        TextView textView = new TextView(this);
        textView.setText(message);
        textView.setTextSize(textSizeSp);
        textView.setGravity(Gravity.CENTER);
        textView.setPadding(0, 0, 0, SPACING_PX);

        Button actionButton = new Button(this);
        actionButton.setText(buttonLabel);
        actionButton.setOnClickListener(v -> onButtonClick.run());

        layout.addView(textView);
        layout.addView(actionButton);
        setContentView(layout);
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
