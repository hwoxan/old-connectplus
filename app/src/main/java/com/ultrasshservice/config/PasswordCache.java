package com.ultrasshservice.config;

import java.util.UUID;

/**
 * Created by arne on 15.12.16.
 */

public class PasswordCache {
    private static PasswordCache mInstance;
    private static final UUID mDefaultUuid = UUID.randomUUID();
    final private UUID mUuid;
    private String mAuthPassword;
    private PasswordCache(UUID uuid) {
        mUuid = uuid;
    }

    public static PasswordCache getInstance(UUID uuid) {
        if (mInstance == null || !mInstance.mUuid.equals(uuid)) {
            mInstance = new PasswordCache(uuid);
        }
        return mInstance;
    }

    public static String getAuthPassword(UUID uuid, boolean resetPW) {
        if (uuid == null) uuid = mDefaultUuid;

        String pwcopy = getInstance(uuid).mAuthPassword;
        if (resetPW)
            getInstance(uuid).mAuthPassword = null;
        return pwcopy;
    }

}
