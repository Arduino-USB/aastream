package com.aastream;

import android.content.Context;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import android.os.Handler;
import android.os.Looper;

public abstract class CarAppModule {

    private final Context context;
    private final ViewGroup containerRoot;
    private final LayoutInflater inflater;
    private View screen;
	
	private final Handler mainThreadHandler = new Handler(Looper.getMainLooper());

    protected CarAppModule(Context context, ViewGroup containerRoot) {
        this.context = context;
        this.containerRoot = containerRoot;
        this.inflater = context != null ? LayoutInflater.from(context) : null;
    }

    protected Context getContext() {
        return context;
    }

    protected ViewGroup getContainerRoot() {
        return containerRoot;
    }

    protected LayoutInflater getInflater() {
        return inflater;
    }

    protected View getScreen() {
        return screen;
    }


    protected Handler getMainThreadHandler() {
        return mainThreadHandler;
    }

    protected View inflateScreen(int layoutResId) {
        if (containerRoot == null || inflater == null) {
            Log.e(getClass().getSimpleName(), "Cannot inflate screen: containerRoot or inflater is null");
            return null;
        }

        containerRoot.removeAllViews();
        screen = inflater.inflate(layoutResId, containerRoot, false);
        screen.setVisibility(View.VISIBLE);
        containerRoot.addView(screen);
        return screen;
    }

    public abstract void open();
	public abstract void close();
}
