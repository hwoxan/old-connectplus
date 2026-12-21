package com.pudim.pnetplus.util;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;

public class Config {
    Context context;

    public Config(Context context2) {
        this.context = context2;
    }

    private JSONObject getJSONConfig() {
        try {
            File file = new File(this.context.getFilesDir(), "Config.json");
            return file.exists() ? new JSONObject(readStream(new FileInputStream(file))) : new JSONObject(readStream(this.context.getAssets().open("update/config")));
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
            return getJSONConfig().getString("Version");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getUpdateUrl() {
        try {
            return getJSONConfig().getString("Update");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getUrlSms() {
        try {
            return getJSONConfig().getString("Sms");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getUrlApk() {
        try {
            return getJSONConfig().getString("UpdateApk");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getUdpPort() {
        try {
            return getJSONConfig().getString("UdpPort");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getContato() {
        try {
            return getJSONConfig().getString("Contato");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public String getSiteUrl() {
        try {
            return getJSONConfig().getString("Site");
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public JSONArray getServersArray() {
        try {
            if (getJSONConfig() != null) {
                return getJSONConfig().getJSONArray("Servers");
            }
            return null;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public JSONArray getNetworksArray() {
        try {
            if (getJSONConfig() != null) {
                return getJSONConfig().getJSONArray("Networks");
            }
            return null;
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
