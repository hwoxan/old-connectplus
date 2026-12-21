package com.ultrasshservice.config;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;

import com.ultrasshservice.util.securepreferences.SecurePreferences;
import com.ultrasshservice.util.securepreferences.model.SecurityConfig;

/**
 * Configurações
 */

public class Settings implements SettingsConstants {
    private final SharedPreferences mPrefs;
    private final SecurePreferences mPrefsPrivate;
    private static final SecurityConfig minimumConfig = new SecurityConfig.Builder("fubgf777gf6")
            .build();

    public Settings(Context context) {

        mPrefs = PreferenceManager.getDefaultSharedPreferences(context);
        mPrefsPrivate = SecurePreferences.getInstance(context, "SecureData", minimumConfig);
    }

    public String getPrivString(String key) {
        String defaultStr = "";

        if (key.equals(PORTA_LOCAL_KEY)) {
            defaultStr = "1080";
        }

        return mPrefsPrivate.getString(key, defaultStr);
    }

    public SecurePreferences getPrefsPrivate() {
        return mPrefsPrivate;
    }

    /**
     * Geral
     */

    public String getVpnDnsResolver() {
        return this.mPrefs.getString(SettingsConstants.DNSRESOLVER_KEY, "8.8.8.8");
    }

    public boolean getWakelock() {
        return mPrefs.getBoolean(SettingsConstants.WAKELOCK_KEY, true);
    }

    public boolean tls_version() {
        return mPrefs.getBoolean(SettingsConstants.TLS_VERSION, true);
    }

    public String getIdioma() {
        return mPrefs.getString(IDIOMA_KEY, "default");
    }

    public boolean getModoDebug() {
        return mPrefs.getBoolean(MODO_DEBUG_KEY, false);
    }

    public boolean getIsDisabledDelaySSH() {
        return this.mPrefs.getBoolean(SettingsConstants.DISABLE_DELAY_KEY, true);
    }

    public int getMaximoThreadsSocks() {
        String n = mPrefs.getString(MAXIMO_THREADS_KEY, "8th");
        if (n.isEmpty()) {
            n = "8th";
        }
        return Integer.parseInt(n.replace("th", ""));
    }

    public boolean getAutoClearLog() {
        return mPrefs.getBoolean(AUTO_CLEAR_LOGS_KEY, false);
    }

    public boolean getIsFilterApps() {
        return mPrefs.getBoolean(FILTER_APPS, false);
    }

    public boolean getIsFilterBypassMode() {
        return mPrefs.getBoolean(FILTER_BYPASS_MODE, false);
    }

    public String[] getFilterApps() {
        String txt = mPrefs.getString(FILTER_APPS_LIST, "");
        if (txt.isEmpty()) {
            return new String[]{};
        } else {
            return txt.split("\n");
        }
    }

    public boolean getIsTetheringSubnet() {
        return mPrefs.getBoolean(TETHERING_SUBNET, false);
    }

    public boolean getBypass() {
        return mPrefs.getBoolean(BYPASS_KEY, false);
    }

    /**
     * Vpn Settings
     */

    public boolean getVpnDnsForward() {
        return mPrefs.getBoolean(DNSFORWARD_KEY, true);
    }

    public String getVpnDnsResolver2() {
        return mPrefs.getString(DNSRESOLVER_KEY2, "8.8.4.4");
    }

    public String getVpnDnsResolver1() {
        return mPrefs.getString(DNSRESOLVER_KEY1, "8.8.8.8");
    }

    public static void setUdpRandom(Context context, String str) {
        SharedPreferences.Editor edit = PreferenceManager.getDefaultSharedPreferences(context).edit();
        edit.putString(SettingsConstants.UDPRESOLVER_KEY, "127.0.0.1:" + str);
        edit.apply();
    }

    public boolean getVpnUdpForward() {
        return mPrefs.getBoolean(UDPFORWARD_KEY, false);
    }

    public String getVpnUdpResolver() {
        return mPrefs.getString(UDPRESOLVER_KEY, "127.0.0.1:7300");
    }

    /**
     * SSH Settings
     */

    public String getSSHKeypath() {
        return mPrefs.getString(KEYPATH_KEY, "");
    }

    /**
     * Utils
     */

    public static void setDefaultConfig(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean(USER_HWID, false);
        editor.putBoolean(DNSFORWARD_KEY, true);
        editor.putString(DNSRESOLVER_KEY1, "8.8.8.8");
        editor.putString(DNSRESOLVER_KEY2, "8.8.4.4");
        editor.putBoolean(UDPFORWARD_KEY, true);
        editor.putBoolean(SettingsConstants.TLS_VERSION, true);
        editor.putString(UDPRESOLVER_KEY, "127.0.0.1:7300");
        editor.putString(MODO_NOTURNO_KEY, "on");
        editor.putBoolean(SettingsConstants.WAKELOCK_KEY, true);
        editor.putString(MAXIMO_THREADS_KEY, "8th");
        editor.remove(MODO_DEBUG_KEY);
        editor.remove(AUTO_CLEAR_LOGS_KEY);
        editor.remove(FILTER_APPS);
        editor.remove(FILTER_BYPASS_MODE);
        editor.remove(FILTER_APPS_LIST);
        editor.remove(TETHERING_SUBNET);
        editor.remove(DISABLE_DELAY_KEY);

        editor.apply();
    }

}
