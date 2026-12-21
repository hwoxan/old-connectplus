package com.pudim.pnetplus.util;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.AsyncTask;
import android.os.Build;

import androidx.annotation.RequiresApi;

import com.pudim.pnetplus.MainActivity;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Base64;

public class UpdateTheme extends AsyncTask<Void, Void, String> {

    @SuppressLint("StaticFieldLeak")
    private final Context context;
    private final OnUpdateListener listener;

    public UpdateTheme(Context context, OnUpdateListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void start() {
        execute();
    }

    public interface OnUpdateListener {
        void onUpdateListener(String result);
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    @Override
    protected String doInBackground(Void... voids) {
        try {
            Theme theme = new Theme(context);
            String urlUpdate = theme.getUpdateUrl();
            StringBuilder sb = new StringBuilder();
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL(urlUpdate).openConnection();
            httpURLConnection.setRequestMethod("GET");
            httpURLConnection.connect();
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
            String readLine;
            while ((readLine = bufferedReader.readLine()) != null) {
                sb.append(readLine);
            }
            bufferedReader.close();
            return sb.toString();
        } catch (Exception e) {
            e.printStackTrace();
            return "Erro ao obter dados: " + e.getMessage();
        }
    }

    @Override
    protected void onPostExecute(String s) {
        super.onPostExecute(s);
        if (listener != null) {
            listener.onUpdateListener(s);
        }
    }
}
