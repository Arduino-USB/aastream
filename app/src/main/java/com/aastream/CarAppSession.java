package com.aastream;

import android.content.Intent;
import androidx.car.app.Screen;
import androidx.car.app.Session;
import org.jetbrains.annotations.NotNull;

public class CarAppSession extends Session {
    @NotNull
    @Override
    public Screen onCreateScreen(@NotNull Intent intent) {
        // Return your initial screen when the session starts
        return new CarAppScreen(getCarContext());
    }
}
