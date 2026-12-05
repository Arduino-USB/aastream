package com.aastream;

import androidx.car.app.CarAppService;
import androidx.car.app.Session;
import androidx.car.app.validation.HostValidator;
import org.jetbrains.annotations.NotNull;

public class CarAppHook extends CarAppService{
    @NotNull
    @Override
    public HostValidator createHostValidator() {
        // Use ALLOW_ALL_HOSTS_VALIDATOR for development.
        // Use ALLOWED_HOSTS_CHOOSER_DEFAULT for Google Play production builds.
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR;
    }

    @NotNull
    @Override
    public Session onCreateSession() {
        return new CarAppSession();
    }
}
