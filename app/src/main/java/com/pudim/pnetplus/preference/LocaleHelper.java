package com.pudim.pnetplus.preference;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import com.ultrasshservice.config.Settings;

import java.util.Locale;

public class LocaleHelper {

    static final String DEFAULT = "default";

    /**
     * set current pref locale
     */
    public static Context setLocale(Context mContext) {
        return updateResources(mContext, getLanguagePref(mContext));
    }

    /**
     * Get saved Locale from SharedPreferences
     *
     * @param mContext current context
     * @return current locale key by default return english locale
     */
    public static String getLanguagePref(Context mContext) {
        return new Settings(mContext).getIdioma();
    }

    /**
     * update resource
     */
    private static Context updateResources(Context context, String language) {
        Locale locale = Locale.getDefault();

        if (!language.equals(DEFAULT)) {
            /* handle locales with the country in it, i.e. zh_CN, zh_TW, etc */
            String[] localeSplit = language.split("_");
            if (localeSplit.length > 1) {
                locale = new Locale(localeSplit[0], localeSplit[1]);
            } else {
                locale = new Locale(language);
            }
        }

        Locale.setDefault(locale);
        Resources res = context.getResources();
        Configuration config = new Configuration(res.getConfiguration());
        config.setLocale(locale);
        context = context.createConfigurationContext(config);
        return context;
    }

}

