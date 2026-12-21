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

public class UpdateConfig extends AsyncTask<Void, Void, String> {

    @SuppressLint("StaticFieldLeak")
    private final Context context;
    private final OnUpdateListener listener;

    public UpdateConfig(Context context, OnUpdateListener listener) {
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
            Config config = new Config(context);
            String urlUpdate = config.getUpdateUrl();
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

    /*@RequiresApi(api = Build.VERSION_CODES.O)
    @Override
    protected String doInBackground(Void... voids) {
        try {
            Config config = new Config(context);

            byte[] ddBsLuna = Base64.getDecoder().decode(MainActivity.luna);
            String ddLuna = new String(ddBsLuna);

            byte[] ddBsNoah = Base64.getDecoder().decode(MainActivity.noah);
            String ddNoah = new String(ddBsNoah);

            byte[] ddBsCarol = Base64.getDecoder().decode(Config.carol);
            String ddCarol = new String(ddBsCarol);

            String urlUpdate = "https://" + ddLuna + ddNoah +  config.getUpdateUrl() + ddCarol;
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
    }*/

    @Override
    protected void onPostExecute(String s) {
        super.onPostExecute(s);
        if (listener != null) {
            listener.onUpdateListener(s);
        }
    }
}
