package com.pudim.pnetplus.util;

import android.annotation.SuppressLint;
import android.app.Dialog;
import android.app.DownloadManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;

import com.pudim.pnetplus.R;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Objects;

@SuppressLint("NewApi")
public class Sms {
    private final SharedPreferences preferences;
    private final Theme theme;
    private final Context context;

    public Sms(Context context, Theme theme) {
        this.context = context;
        this.preferences = PreferenceManager.getDefaultSharedPreferences(context);
        this.theme = theme;

        new UpdateSms(context, str -> {
            try {
                JSONObject jsonObject = new JSONObject(str);
                int version = jsonObject.getInt("Version");
                if (version == preferences.getInt(Utils.CurrentSMSVersion, 0)) {
                    return;
                }
                preferences.edit().putBoolean("firstStartSMS", true).apply();
                if (preferences.getBoolean("firstStartSMS", true)) {
                    String notes = jsonObject.getString("Notes");
                    showNotification(context, notes);
                    showDialog(context, notes, str);
                }
            } catch (JSONException e) {
                e.printStackTrace();
            }
        }).execute();
    }

    private void showNotification(Context context, String notes) {
        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, context.getPackageName() + ".smsupdater");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            createNotificationChannel(notificationManager);
            builder.setChannelId(context.getPackageName() + ".smsupdater");
        }

        builder.setStyle(new NotificationCompat.BigTextStyle().bigText(notes).setBigContentTitle("NOVA MENSAGEM DO ADMINISTRADOR").setSummaryText("SMS"))
                .setContentTitle("NOVA MENSAGEM DO ADMINISTRADOR")
                .setContentText(notes)
                .setDefaults(Notification.DEFAULT_ALL)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSmallIcon(R.mipmap.ic_launcher);

        notificationManager.notify(4129, builder.build());
    }

    private void createNotificationChannel(NotificationManager notificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel notificationChannel = new NotificationChannel(context.getPackageName() + ".smsupdater", "SMSuUpdater Notification", NotificationManager.IMPORTANCE_HIGH);
            notificationChannel.setShowBadge(true);
            notificationManager.createNotificationChannel(notificationChannel);
        }
    }

    private void showDialog(Context context, String message, final String str) throws JSONException {
        Dialog dialog = new Dialog(context);
        dialog.setContentView(R.layout.dialog_update);

        String hexColor = theme.getDialogColor();

        if (hexColor != null) {
            int color = Color.TRANSPARENT;
            try {
                color = Color.parseColor(hexColor);
            } catch (IllegalArgumentException ignored) {
                ignored.printStackTrace();
            }

            View backgroundView = dialog.findViewById(R.id.fundoMenu);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setShape(GradientDrawable.RECTANGLE);
            gradientDrawable.setColor(color);
            gradientDrawable.setCornerRadius(convertDpToPx());

            backgroundView.setBackground(gradientDrawable);
        }

        TextView messageTextView = dialog.findViewById(R.id.dialog_message);
        messageTextView.setText(message);

        // Ajusta a cor do texto com base na cor de fundo definida no tema.
        if (hexColor != null) {
            try {
                int bgColor = Color.parseColor(hexColor);
                // Se o fundo for branco, define o texto como preto.
                if (bgColor == Color.WHITE) {
                    messageTextView.setTextColor(Color.BLACK);
                }
                // Se o fundo for preto, define o texto como branco.
                else if (bgColor == Color.BLACK) {
                    messageTextView.setTextColor(Color.WHITE);
                }
                // Para outras cores, calcula a luminosidade e escolhe a cor do texto.
                else {
                    int red = Color.red(bgColor);
                    int green = Color.green(bgColor);
                    int blue = Color.blue(bgColor);
                    double brightness = (red * 0.299 + green * 0.587 + blue * 0.114);
                    if (brightness < 128) {
                        messageTextView.setTextColor(Color.WHITE);
                    } else {
                        messageTextView.setTextColor(Color.BLACK);
                    }
                }
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }
        }

        ImageView closeButton = dialog.findViewById(R.id.btnClose);
        closeButton.setOnClickListener(view -> {
            try {
                preferences.edit().putInt(Utils.CurrentSMSVersion, new JSONObject(str).getInt("Version")).apply();
                preferences.edit().putBoolean("firstStartSMS", false).apply();
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
            dialog.dismiss();
        });

        Button updateButton = dialog.findViewById(R.id.btnUpdate);
        JSONObject jsonObject = new JSONObject(str);
        if (jsonObject.optBoolean("Atualization", false)) {
            updateButton.setVisibility(View.VISIBLE);
            updateButton.setOnClickListener(v -> {

                Config config = new Config(context);
                String url = config.getUrlApk();

                DownloadManager downloadManager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
                request.setTitle("App Update");
                request.setDescription("Downloading App update");
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, context.getString(R.string.updateapk));
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                long downloadId = downloadManager.enqueue(request);

                BroadcastReceiver onComplete = new BroadcastReceiver() {
                    public void onReceive(Context ctxt, Intent intent) {
                        long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                        if (downloadId == id) {
                            Uri apkUri = downloadManager.getUriForDownloadedFile(downloadId);
                            Intent installIntent = new Intent(Intent.ACTION_VIEW);
                            installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
                            installIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            try {
                                context.startActivity(installIntent);
                            } catch (Exception e) {
                                Toast.makeText(context, "Error while opening the file", Toast.LENGTH_SHORT).show();
                            }
                        }
                    }
                };

                context.registerReceiver(onComplete, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_NOT_EXPORTED);
                dialog.dismiss();
            });
        } else {
            updateButton.setVisibility(View.GONE);
        }

        Objects.requireNonNull(dialog.getWindow()).setBackgroundDrawableResource(R.drawable.transparent);
        dialog.show();
    }

    private int convertDpToPx() {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(25 * density);
    }
}
