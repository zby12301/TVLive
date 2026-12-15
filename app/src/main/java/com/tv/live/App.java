package com.tv.live;

import android.app.Application;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Compat.applyIfEnabled(this);
    }
}
