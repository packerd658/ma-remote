package com.mason.maremote;

import androidx.annotation.NonNull;
import androidx.car.app.CarAppService;
import androidx.car.app.Session;
import androidx.car.app.validation.HostValidator;

/** Entry point Android Auto binds to. */
public final class MaCarAppService extends CarAppService {
    @NonNull
    @Override
    public HostValidator createHostValidator() {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR;   // sideloaded personal app
    }

    @NonNull
    @Override
    public Session onCreateSession() {
        return new MaSession();
    }
}
