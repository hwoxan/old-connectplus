package com.pudim.pnetplus.util;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.AsyncTask;

import javax.net.ssl.HttpsURLConnection;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class UpdateSms extends AsyncTask<Void, Void, String> {

    @SuppressLint("StaticFieldLeak")
    private final Context context;
    private final Listener listener;

    public UpdateSms(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    public interface Listener {
        void onCompleted(String result);
    }

    @Override
    protected String doInBackground(Void... voids) {
        try {
            Config config = new Config(context);
            String urlUpdate = config.getUrlSms();
            HttpURLConnection connection = (HttpURLConnection) new URL(urlUpdate).openConnection();
            connection.setRequestMethod("GET");

            try (InputStream is = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {

                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
                return sb.toString();
            }
        } catch (IOException e) {
            e.printStackTrace();
            return "error: " + e.getMessage();
        }
    }

    @Override
    protected void onPostExecute(String result) {
        listener.onCompleted(result);
    }
}
