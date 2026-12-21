package com.pudim.pnetplus.util;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;

public class Theme {
    Context context;
    public static final String erick = "L3RoZW1lLmpzb24=";

    public Theme(Context context2) {
        this.context = context2;
    }

    private JSONObject getJSONTheme() {
        try {
            File file = new File(this.context.getFilesDir(), "Theme.json");
            return file.exists() ? new JSONObject(readStream(new FileInputStream(file))) : new JSONObject(readStream(this.context.getAssets().open("update/theme")));
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private String readStream(InputStream inputStream) {
        StringBuilder sb = new StringBuilder();
        try {
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(inputStream));
            char[] cArr = new char[1024];
            while (true) {
                int read = bufferedReader.read(cArr, 0, 1024);
                if (read <= 0) {
                    break;
                }
                sb.append(cArr, 0, read);
            }
        } catch (Exception unused) {
            throw new RuntimeException(unused);
        }
        return sb.toString();
    }

    public String getVersion() {
        try {
            return getJSONTheme().getString("Version");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getUpdateUrl() {
        try {
            return getJSONTheme().getString("Update");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getFundoUrl() {
        try {
            return getJSONTheme().getString("ImgFundo");
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    public String getLogoUrl() {
        try {
            return getJSONTheme().getString("ImgLogo");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getBannerUrl() {
        try {
            return getJSONTheme().getString("ImgBanner");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getAppNameOn() {
        try {
            return getJSONTheme().getString("AppName");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getMenuUrl() {
        try {
            return getJSONTheme().getString("ImgMenu");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getCheckUrl() {
        try {
            return getJSONTheme().getString("ImgCheck");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getLogsUrl() {
        try {
            return getJSONTheme().getString("ImgLogs");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getImgUser() {
        try {
            return getJSONTheme().getString("ImgUser");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getImgPass() {
        try {
            return getJSONTheme().getString("ImgPass");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getColorOne() {
        try {
            return getJSONTheme().getString("ColorOne");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getColorTwo() {
        try {
            return getJSONTheme().getString("ColorTwo");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getStartColor() {
        try {
            return getJSONTheme().getString("ColorStarter");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getDialogColor() {
        try {
            return getJSONTheme().getString("ColorDialogs");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public boolean versionCompare(String str, String str2) {
        String[] split = str.split("\\.");
        String[] split2 = str2.split("\\.");
        int i = 0;
        while (i < split.length && i < split2.length && split[i].equals(split2[i])) {
            i++;
        }
        return (i >= split.length || i >= split2.length) ? Integer.signum(split.length - split2.length) > 0 : Integer.signum(Integer.valueOf(split[i]).compareTo(Integer.valueOf(split2[i]))) > 0;
    }
}
