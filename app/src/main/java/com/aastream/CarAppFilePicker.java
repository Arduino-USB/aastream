package com.aastream;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import android.util.Log;
import android.view.ViewGroup;
import java.util.Locale;

public class CarAppFilePicker extends CarAppModule {

    private static final String PREFS_NAME = "carapp_file_picker_prefs";
    private static final String KEY_LAST_DIR = "last_dir";

    public interface OnFileSelectedListener {
        void onFileSelected(File file);
    }

    private final OnFileSelectedListener listener;
    private final StorageManager storageManager;
    private final SharedPreferences prefs;

    private File volumeRoot;
    private File currentDir;

    public CarAppFilePicker(Context context, ViewGroup containerRoot, OnFileSelectedListener listener) {
        super(context, containerRoot);
        this.listener = listener;
        this.storageManager = context != null
                ? (StorageManager) context.getSystemService(Context.STORAGE_SERVICE)
                : null;
        this.prefs = context != null
                ? context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                : null;
    }

    @Override
    public void open() {
        if (inflateScreen(R.layout.carapp_file_picker_screen) == null) {
            return;
        }

        if (prefs != null) {
            String savedPath = prefs.getString(KEY_LAST_DIR, null);
            if (savedPath != null) {
                File savedDir = new File(savedPath);
                if (savedDir.exists() && savedDir.isDirectory() && savedDir.canRead()) {
                    volumeRoot = findVolumeRootFor(savedDir);
                    renderFiles(savedDir);
                    return;
                }
            }
        }

        renderVolumes();
    }


	@Override
	public void close() {
		getContainerRoot().removeAllViews();
	}


    private void renderVolumes() {
        LinearLayout container = getListContainer();
        if (container == null || storageManager == null) return;

        volumeRoot = null;
        currentDir = null;
        container.removeAllViews();

        List<StorageVolume> volumes = storageManager.getStorageVolumes();
        if (volumes == null) return;

        Context ctx = getContext();
        for (int i = 0; i < volumes.size(); i++) {
            StorageVolume volume = volumes.get(i);
            if (volume == null) continue;

            String state = volume.getState();
            if (!Environment.MEDIA_MOUNTED.equals(state)
                    && !Environment.MEDIA_MOUNTED_READ_ONLY.equals(state)) {
                continue;
            }

            File rootDir = resolveVolumeDirectory(volume);
            if (rootDir == null || !rootDir.isDirectory() || !rootDir.canRead()) {
                continue;
            }

            String label = ctx != null ? volume.getDescription(ctx) : null;
            View row = addRow(
                    container,
                    android.R.drawable.ic_menu_save,
                    label != null ? label : rootDir.getName()
            );

            row.setOnClickListener(v -> {
                volumeRoot = rootDir;
                renderFiles(rootDir);
            });
        }
    }

    private void renderFiles(File dir) {
        LinearLayout container = getListContainer();
        if (container == null || dir == null || !dir.isDirectory() || !dir.canRead()) {
            renderVolumes();
            return;
        }

        currentDir = dir;
        if (prefs != null) {
            prefs.edit().putString(KEY_LAST_DIR, dir.getAbsolutePath()).apply();
        }

        container.removeAllViews();

        View upRow = addRow(container, android.R.drawable.ic_menu_revert, "..");
        upRow.setOnClickListener(v -> {
            if (volumeRoot == null
                    || currentDir.getAbsolutePath().equals(volumeRoot.getAbsolutePath())) {
                renderVolumes();
            } else {
                File parent = currentDir.getParentFile();
                if (parent != null && parent.canRead()) {
                    renderFiles(parent);
                } else {
                    renderVolumes();
                }
            }
        });

        File[] children = dir.listFiles();
        if (children == null) return;

        Arrays.sort(children, (a, b) -> {
            if (a.isDirectory() != b.isDirectory()) {
                return a.isDirectory() ? -1 : 1;
            }
            return a.getName().compareToIgnoreCase(b.getName());
        });

        for (int i = 0; i < children.length; i++) {
            File entry = children[i];
            boolean isDir = entry.isDirectory();
            int iconRes = isDir
                    ? android.R.drawable.ic_menu_agenda
                    : android.R.drawable.ic_menu_info_details;

            View row = addRow(container, iconRes, entry.getName());
            row.setOnClickListener(v -> {
                if (entry.isDirectory()) {
                    renderFiles(entry);
                } else if (listener != null) {		
                    listener.onFileSelected(entry);
                }
            });
        }
    }

    private LinearLayout getListContainer() {
        View screen = getScreen();
        if (screen == null) return null;
        LinearLayout container = screen.findViewById(R.id.file_list_container);
        if (container != null) {
            container.setVisibility(View.VISIBLE);
        }
        return container;
    }

    private View addRow(LinearLayout container, int iconRes, String text) {
        View row = getInflater().inflate(R.layout.item_file_row, container, false);
        ImageView icon = row.findViewById(R.id.file_icon);
        TextView label = row.findViewById(R.id.file_label);

        if (icon != null) {
            icon.setImageResource(iconRes);
        }
        if (label != null) {
            label.setText(text);
        }

        container.addView(row);
        return row;
    }

    private File resolveVolumeDirectory(StorageVolume volume) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            File dir = volume.getDirectory();
            if (dir != null) return dir;
        }
        if (volume.isPrimary()) {
            return Environment.getExternalStorageDirectory();
        }
        String uuid = volume.getUuid();
        if (uuid != null) {
            File candidate = new File("/storage/" + uuid);
            if (candidate.exists()) return candidate;
        }
        return null;
    }


    private File findVolumeRootFor(File dir) {
        if (storageManager == null || dir == null) return null;
        String targetPath = dir.getAbsolutePath();
        List<StorageVolume> volumes = storageManager.getStorageVolumes();
        if (volumes == null) return null;

        for (int i = 0; i < volumes.size(); i++) {
            StorageVolume volume = volumes.get(i);
            if (volume == null) continue;
            File root = resolveVolumeDirectory(volume);
            if (root != null) {
                String rootPath = root.getAbsolutePath();
                if (targetPath.equals(rootPath) || targetPath.startsWith(rootPath + File.separator)) {
                    return root;
                }
            }
        }
        return null;
    }
}
