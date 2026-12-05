package com.aastream;

import android.app.Presentation;
import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.view.Display;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;

import java.io.File;
import java.util.Locale;

public class CarAppPresentation extends Presentation {

    private FrameLayout rootLayout;
    private LayoutInflater inflater;
    private View screen;

	private Type type;

	private CarAppFilePicker filePicker;
	private CarAppVideoPlayer videoPlayer;

    public enum Type {
        SERVER,
        CLIENT
    }

    public CarAppPresentation(Context outerContext, Display display, Type type) {
        super(outerContext, display);
        this.inflater = LayoutInflater.from(getContext());
		this.type = type;

        if (type == Type.CLIENT) {
            ActionServer.register(this::doActionClient);
        } else {
            ActionServer.register(this::doActionServer);
        }
    }

	public void doActionClient(String actionName, Object data) {
		if (rootLayout == null || videoPlayer == null) return;

		switch (actionName) {
			default:
				Log.w("CarApp (Client)", "Unknown action: " + actionName);
		}
	}

	public void doActionServer(String actionName, Object data) {
		switch (actionName) {
			case "SETDARKMODE":
				// setDarkMode();
				Log.w("CarApp (Server)", "Received SETDARKMODE action");
				break;
			default:
				Log.w("CarApp (Server)", "Unknown action: " + actionName);
		}
	}

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        rootLayout = new FrameLayout(getContext());
        rootLayout.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        setContentView(rootLayout);

		
        filePicker = new CarAppFilePicker(getContext(), rootLayout, this::onFileSelected);		
		videoPlayer = new CarAppVideoPlayer(getContext(), rootLayout, (type == Type.SERVER), this::onVideoClosed);		
	
        mainScreen();
    }

    public void mainScreen() {
        if (rootLayout == null) return;

        rootLayout.removeAllViews();
        screen = inflater.inflate(R.layout.carapp_main_screen, rootLayout, false);

        Button goToScreenTwo = screen.findViewById(R.id.open_file_picker);
        if (goToScreenTwo != null) {
            goToScreenTwo.setOnClickListener(v -> {
                if (filePicker != null) {
                    filePicker.open();
                }
            });
        }

        rootLayout.addView(screen);
    }

	private void onVideoClosed() {
		mainScreen();		
	}

    private void onFileSelected(File file) {
		if (isVideoFile(file)) {
			filePicker.close();
			videoPlayer.open();	
			videoPlayer.playVideo(file);
		}
    }

	
	public static boolean isVideoFile(File file) {
		return file != null && file.isFile() && file.getName().toLowerCase(Locale.ROOT)
		        .matches(".*\\.(mp4|mkv|avi|mov|wmv|flv|webm|m4v|3gp|3g2|ts|m2ts|mts|vob|ogv|rm|rmvb|asf)$");
	}
}
