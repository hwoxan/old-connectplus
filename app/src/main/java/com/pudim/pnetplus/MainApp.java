package com.pudim.pnetplus;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;

import com.ultrasshservice.MainCore;

public class MainApp extends Application {
    private static final String TAG = MainApp.class.getSimpleName();
    public static final String PREFS_GERAL = "GERAL";
    private static MainApp mApp;

    @Override
    public void onCreate() {
        super.onCreate();
        mApp = this;
        MainCore.init(this);
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
    }

    public static MainApp getApp() {
        return mApp;
    }
}
