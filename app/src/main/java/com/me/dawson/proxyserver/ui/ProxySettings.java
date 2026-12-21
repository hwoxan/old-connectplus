package com.me.dawson.proxyserver.ui;

import android.app.Dialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.view.View;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.pudim.pnetplus.R;
import com.pudim.pnetplus.util.Theme;
import com.ultrasshservice.tunnel.TunnelUtils;

public class ProxySettings extends AppCompatActivity implements ServiceConnection, CompoundButton.OnCheckedChangeListener {
    private static final int NOTIFICATION_ID = 20140701;
    private CheckBox cbEnable;
    private TextView tvInfo;
    private IProxyControl proxyControl = null;
    private Theme theme;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        theme = new Theme(this);
        setContentView(R.layout.activity_wifishare);
        tvInfo = findViewById(R.id.tv_info);
        CheckBox checkBox = findViewById(R.id.cb_enable);
        cbEnable = checkBox;
        checkBox.setOnCheckedChangeListener(this);
        Intent intent = new Intent(this, ProxyService.class);
        bindService(intent, this, Context.BIND_AUTO_CREATE);
        loadImages();

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel("001",
                    "Canal01",
                    NotificationManager.IMPORTANCE_DEFAULT);
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            notificationManager.createNotificationChannel(channel);
        }

        doFundoPainelUm();
        doFundoPainelU();
        setPainelDois();
        setPainelDo();
    }

    private int convertDpToPx3() {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(30 * density);
    }

    private void doFundoPainelUm() {
        LinearLayout fundoPainelUm = findViewById(R.id.fundoPainelUm);
        setPColor(fundoPainelUm);
    }

    private void doFundoPainelU() {
        LinearLayout fundoPainelUm = findViewById(R.id.fundoPainelU);
        setPColor(fundoPainelUm);
    }

    private void setPColor(LinearLayout fundoPainel) {
        String corHex = theme.getColorOne();

        if (corHex != null) {
            int cor = Color.TRANSPARENT;
            try {
                cor = Color.parseColor(corHex);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }

            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setShape(GradientDrawable.RECTANGLE);
            gradientDrawable.setColor(cor);
            gradientDrawable.setCornerRadius(convertDpToPx());

            fundoPainel.setBackground(gradientDrawable);
        }
    }

    private int convertDpToPx() {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(25 * density);
    }

    /////

    private void setSColor(LinearLayout fundoPainel) {
        String corHex = theme.getColorTwo();

        if (corHex != null) {
            int cor = Color.TRANSPARENT;
            try {
                cor = Color.parseColor(corHex);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }

            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setShape(GradientDrawable.RECTANGLE);
            gradientDrawable.setColor(cor);
            gradientDrawable.setCornerRadius(convertDpToPx2());

            fundoPainel.setBackground(gradientDrawable);
        }
    }

    private int convertDpToPx2() {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(500 * density);
    }

    private void setPainelDois() {
        LinearLayout fundoPainel = findViewById(R.id.fundoPainelDois);
        setSColor(fundoPainel);
    }

    private void setPainelDo() {
        LinearLayout fundoPainel = findViewById(R.id.fundoPainelDo);
        setSColor(fundoPainel);
    }

    private void loadImages() {
        ImageView fundoPnet = findViewById(R.id.fundoApp);
        ImageView logoPnet = findViewById(R.id.logoApp);
        Theme tema = new Theme(getApplicationContext());
        loadImage(tema.getLogoUrl(), logoPnet);
        loadImage(tema.getFundoUrl(), fundoPnet);
    }

    private void loadImage(String imageUrl, ImageView imageView) {
        Glide.with(this)
                .load(imageUrl)
                .into(imageView);
    }

    @Override
    public void onServiceConnected(ComponentName cn2, IBinder binder) {
        IProxyControl iProxyControl = (IProxyControl) binder;
        proxyControl = iProxyControl;
        if (iProxyControl != null) {
            updateProxy();
        }
    }

    @Override
    public void onServiceDisconnected(ComponentName cn2) {
        proxyControl = null;
    }

    @Override
    public void onDestroy() {
        unbindService(this);
        super.onDestroy();
    }

    @Override
    public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
        SharedPreferences sp = getSharedPreferences("proxy_pref", 0);
        sp.edit().putBoolean("proxy_enable", isChecked).apply();
        updateProxy();
    }

    public final void updateProxy() {
        if (proxyControl == null) {
            return;
        }
        boolean isRunning = false;
        try {
            isRunning = proxyControl.isRunning();
        } catch (RemoteException e) {
            e.printStackTrace();
        }
        boolean shouldRun = getSharedPreferences("proxy_pref", 0).getBoolean("proxy_enable", false);
        if (shouldRun && !isRunning) {
            startProxy();
        } else if (!shouldRun && isRunning) {
            stopProxy();
        }
        try {
            isRunning = proxyControl.isRunning();
        } catch (RemoteException e2) {
            e2.printStackTrace();
        }
        int infoText = isRunning ? R.string.proxy_on : R.string.proxy_off;
        tvInfo.setText(infoText);
        cbEnable.setChecked(isRunning);
    }

    public final void startProxy() {
        boolean started = false;
        try {
            started = proxyControl.start();
        } catch (RemoteException e) {
            e.printStackTrace();
        }
        if (!started) {
            return;
        }
        showNotification();
        showSuccessDialog();

    }

    private void showNotification() {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        Notification notification = null;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            notification = new Notification.Builder(this, "001")
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setTicker(getResources().getString(R.string.proxy_on))
                    .setContentTitle(getResources().getString(R.string.app_name))
                    .setContentText(getResources().getString(R.string.service_text))
                    .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, ProxySettings.class), PendingIntent.FLAG_IMMUTABLE))
                    .setAutoCancel(true)
                    .build();
        }

        manager.notify(NOTIFICATION_ID, notification);
    }

    private void showSuccessDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_wifishare);

        String corHex = theme.getDialogColor();

        if (corHex != null) {
            int cor = Color.TRANSPARENT;
            try {
                cor = Color.parseColor(corHex);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }

            View fundoPainel = dialog.findViewById(R.id.fundoWifiShare);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setShape(GradientDrawable.RECTANGLE);
            gradientDrawable.setColor(cor);
            gradientDrawable.setCornerRadius(convertDpToPx3());

            fundoPainel.setBackground(gradientDrawable);
        }

        dialog.findViewById(R.id.titleText);

        dialog.findViewById(R.id.importantNote);

        TextView ipProxyText = dialog.findViewById(R.id.ipProxyText);
        String ipProxy = TunnelUtils.getLocalIpAddress();
        ipProxyText.setText(ipProxy);

        dialog.findViewById(R.id.separador);

        TextView portText = dialog.findViewById(R.id.portText);
        String port = "8080";
        portText.setText(port);

        ImageView closeButton = dialog.findViewById(R.id.btnClose);
        closeButton.setOnClickListener(v -> dialog.dismiss());

        dialog.getWindow().setBackgroundDrawableResource(R.drawable.transparent);

        dialog.show();
    }

    public final void stopProxy() {
        boolean stopped = false;
        try {
            stopped = proxyControl.stop();
        } catch (RemoteException e) {
            e.printStackTrace();
        }
        if (!stopped) {
            return;
        }
        tvInfo.setText(R.string.proxy_off);
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        manager.cancel(NOTIFICATION_ID);
        Toast.makeText(this, "COMPARTILHAMENTO DESATIVADO", Toast.LENGTH_LONG).show();
    }
}
