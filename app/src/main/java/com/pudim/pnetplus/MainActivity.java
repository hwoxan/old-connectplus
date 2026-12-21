package com.pudim.pnetplus;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.TrafficStats;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.telephony.TelephonyManager;
import android.text.Html;
import android.text.method.PasswordTransformationMethod;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.textfield.TextInputEditText;
import com.me.dawson.proxyserver.ui.ProxySettings;
import com.pudim.pnetplus.activities.BaseActivity;
import com.pudim.pnetplus.adapter.LogsAdapter;
import com.pudim.pnetplus.adapter.SpinnerAdapter;
import com.pudim.pnetplus.util.Config;
import com.pudim.pnetplus.util.Sms;
import com.pudim.pnetplus.util.Theme;
import com.pudim.pnetplus.util.UpdateConfig;
import com.pudim.pnetplus.util.UpdateTheme;
import com.ultrasshservice.LaunchVpn;
import com.ultrasshservice.MainService;
import com.ultrasshservice.config.Settings;
import com.ultrasshservice.config.SettingsConstants;
import com.ultrasshservice.logger.ConnectionStatus;
import com.ultrasshservice.logger.SkStatus;
import com.ultrasshservice.tunnel.TunnelManagerHelper;
import com.ultrasshservice.tunnel.TunnelUtils;
import com.ultrasshservice.util.securepreferences.SecurePreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@RequiresApi(api = Build.VERSION_CODES.O)
public class MainActivity extends BaseActivity
        implements View.OnClickListener, SkStatus.StateListener {

    private static final String UPDATE_VIEWS = "MainUpdate";
    private Settings mConfig;
    private Handler mHandler;
    private TextInputEditText username;
    private TextInputEditText password;
    private Spinner serverSpinner;
    private Spinner payloadSpinner;
    private SpinnerAdapter serverAdapter;
    private SpinnerAdapter payloadAdapter;
    private Config config;
    private Theme theme;
    private ImageView mostrarsenha;
    private TextView connectionStatus;
    private ArrayList<JSONObject> serverList;
    private ArrayList<JSONObject> payloadList;
    Boolean spinnerTouched = false;
    private Button starterButton;
    private ConnectivityManager connMgr;
    private TextView vencimento;
    private TextView user_limite;
    private TextView dias_check;
    private int PICK_FILE;
    private TextView txtIpLocal;
    private static final String NOTIFICATION_PERMISSION = "android.permission.POST_NOTIFICATIONS";
    private static final int PERMISSION_REQUEST_CODE = 1;
    public static final String luna = "Y29ubmVjdC5nZXJhbG5ldC5jb20uYnI=";
    public static final String noah = "L3VwZGF0ZS8=";
    private long lastTotalRxBytes = 0;
    private long lastTotalTxBytes = 0;
    private TextView downloadTextView;
    private TextView uploadTextView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updateRunnable = new Runnable() {
        @Override
        public void run() {
            MainActivity.this.updateNetworkStats();
            MainActivity.this.handler.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mHandler = new Handler();
        mConfig = new Settings(this);
        config = new Config(this);
        theme = new Theme(this);

        updateConfig();

        SharedPreferences prefs = getSharedPreferences(MainApp.PREFS_GERAL, Context.MODE_PRIVATE);
        boolean showFirstTime = prefs.getBoolean("connect_first_time", true);

        // Verificar se é a primeira vez
        if (showFirstTime) {
            SharedPreferences.Editor editor = prefs.edit();
            editor.putBoolean("connect_first_time", false);
            editor.apply();

            Settings.setDefaultConfig(this);
        }

        // Configurar o uncaught exception handler
        Thread.setDefaultUncaughtExceptionHandler(new ExceptionHandler(this));

        doLayout();
        doUpdateLayout();
        doToolbarColor();
        doPainelPColor();
        doBStatusColor();
        carregarImagens();
        doUserColor();
        doPassColor();
        doStartColor();

        // Registrar o receptor de broadcast local (LocalBroadcastManager está descontinuado)
        IntentFilter filter = new IntentFilter(UPDATE_VIEWS);
        ContextCompat.registerReceiver(this, mActivityReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);

        // Solicitar permissão de notificação, se necessário
        if (ContextCompat.checkSelfPermission(this, NOTIFICATION_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{NOTIFICATION_PERMISSION}, PERMISSION_REQUEST_CODE);
        }

        TextView versionTextView = findViewById(R.id.versionTextView);
        String currentVersion = config.getVersion();
        versionTextView.setText(currentVersion);

        Runnable runnable = new Runnable() {
            @Override
            public void run() {
                MainActivity.this.mHandler.postDelayed(this, 5000L);
            }
        };

        this.mHandler.postDelayed(runnable, 5000L);
        this.uploadTextView = findViewById(R.id.uploadTextView);
        this.downloadTextView = findViewById(R.id.downloadTextView);
        this.handler.post(this.updateRunnable);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm == null || !pm.isIgnoringBatteryOptimizations(getPackageName())) {
            requestIgnoreBatteryOptimizations();
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                showExitDialog();
            }
        });
    }

    private void requestIgnoreBatteryOptimizations() {
        Intent intent = new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS");
        intent.setData(Uri.parse("package:" + getPackageName()));
        startActivity(intent);
    }

    public void checkNetwork() {
        ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        Network activeNetwork = connectivityManager.getActiveNetwork();

        if (activeNetwork == null) {
            setSubtitle(getString(R.string.indisponivel));
            return;
        }

        NetworkCapabilities networkCapabilities = connectivityManager.getNetworkCapabilities(activeNetwork);
        if (networkCapabilities != null) {
            if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                setSubtitle("NO WIFI");
            } else if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                String subtitle = getSubtitle();
                setSubtitle(subtitle);
            } else {
                setSubtitle(getString(R.string.indisponivel));
            }
        } else {
            setSubtitle(getString(R.string.indisponivel));
        }
    }

    private String getSubtitle() {
        TelephonyManager telephonyManager = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
        String operatorName = telephonyManager.getNetworkOperatorName().toLowerCase();

        if (operatorName.contains("vivo")) {
            return "CHIP VIVO";
        } else if (operatorName.contains("claro")) {
            return "CHIP CLARO";
        } else if (operatorName.contains("tim")) {
            return "CHIP TIM";
        } else if (operatorName.contains("oi")) {
            return "CHIP OI";
        } else {
            return "CHIP MOBILE";
        }
    }

    private void setSubtitle(String subtitle) {
        TextView subtitleTextView = findViewById(R.id.tutextview);
        subtitleTextView.setText(subtitle);
        subtitleTextView.setVisibility(View.VISIBLE);
    }

    public void updateNetworkStats() {
        long totalRxBytes = TrafficStats.getTotalRxBytes();
        long totalTxBytes = TrafficStats.getTotalTxBytes();
        long j = this.lastTotalRxBytes;
        if (j > 0) {
            long j2 = this.lastTotalTxBytes;
            if (j2 > 0) {
                String formatBytes = formatBytes(totalRxBytes - j);
                String formatBytes2 = formatBytes(totalTxBytes - j2);
                TextView textView = this.downloadTextView;
                textView.setText(formatBytes + "/s");
                TextView textView2 = this.uploadTextView;
                textView2.setText(formatBytes2 + "/s");
            }
        }
        this.lastTotalRxBytes = totalRxBytes;
        this.lastTotalTxBytes = totalTxBytes;
    }

    private String formatBytes(long j) {
        if (j >= 1024) {
            return j < 1048576 ? String.format("%.2f KB", Double.valueOf(j / 1024.0d)) : j < 1073741824 ? String.format("%.2f MB", Double.valueOf(j / 1048576.0d)) : String.format("%.2f GB", Double.valueOf(j / 1.073741824E9d));
        }
        return j + " B";
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Permissão concedida!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Permissão negada! Seu aplicativo não mostrará notificações.", Toast.LENGTH_SHORT).show();
            }
        }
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

    private void doToolbarColor() {
        LinearLayout fundoPainelUm = findViewById(R.id.PainelToolbar);
        setPColor(fundoPainelUm);
    }

    private void doPainelPColor() {
        LinearLayout fundoPainelUm = findViewById(R.id.PainelPrincipal);
        setPColor(fundoPainelUm);
    }

    private void doBStatusColor() {
        LinearLayout fundoPainel = findViewById(R.id.PainelStatus);
        setPColor(fundoPainel);
    }

    private int convertDpToPx() {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(25 * density);
    }

    //segunda cor online
    private void setSColor(RelativeLayout fundoPainel) {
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

    private void doUserColor() {
        RelativeLayout fundoPainel = findViewById(R.id.userColor);
        setSColor(fundoPainel);
    }

    private void doPassColor() {
        RelativeLayout fundoPainel = findViewById(R.id.passColor);
        setSColor(fundoPainel);
    }

    private void doStartColor() {
        LinearLayout fundoPainel = findViewById(R.id.startColor);
        setS2Color(fundoPainel);
    }

    private void setS2Color(LinearLayout fundoPainel) {
        String corHex = theme.getStartColor();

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

    private int convertDpToPx3() {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(30 * density);
    }

    private void showLogsDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_logs);

        String corHex = theme.getDialogColor();
        String corHex2 = theme.getColorTwo();

        if (corHex != null) {
            int cor = Color.TRANSPARENT;
            try {
                cor = Color.parseColor(corHex);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }

            View fundoPainel = dialog.findViewById(R.id.fundoLogs);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setShape(GradientDrawable.RECTANGLE);
            gradientDrawable.setColor(cor);
            gradientDrawable.setCornerRadius(convertDpToPx3());

            fundoPainel.setBackground(gradientDrawable);
        }
        if (corHex2 != null) {
            int cor = Color.TRANSPARENT;
            try {
                cor = Color.parseColor(corHex2);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }

            View fundoPainel = dialog.findViewById(R.id.fundoLimpar);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setShape(GradientDrawable.RECTANGLE);
            gradientDrawable.setColor(cor);
            gradientDrawable.setCornerRadius(convertDpToPx3());

            fundoPainel.setBackground(gradientDrawable);
        }

        LinearLayoutManager linearLayoutManager = new LinearLayoutManager(this);
        LogsAdapter mLogAdapter = new LogsAdapter(linearLayoutManager, this);

        RecyclerView logList = dialog.findViewById(R.id.recyclerLog);
        logList.setAdapter(mLogAdapter);
        logList.setLayoutManager(linearLayoutManager);
        mLogAdapter.scrollToLastPosition();

        ImageView closeButton = dialog.findViewById(R.id.btnClose);
        closeButton.setOnClickListener(v -> dialog.dismiss());

        LinearLayout deleteLogs = dialog.findViewById(R.id.delete_log);
        deleteLogs.setOnClickListener(v -> mLogAdapter.clearLog());

        dialog.getWindow().setBackgroundDrawableResource(R.drawable.transparent);
        dialog.show();
    }

    public void alertDiasExpirado() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(getString(R.string.attention));
        builder.setMessage("SUA INTERNET ESTA VENCIDA!\n\nPOR FAVOR, CONTATE SEU \nVENDEDOR PARA RENOVAR SEU ACESSO.");
        builder.setPositiveButton("Certo", (dialog, which) -> dialog.dismiss());
        AlertDialog dialog = builder.create();
        dialog.show();
    }

    public void alertDias(int i, String str) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(getString(R.string.attention));
        builder.setMessage("RESTAM " + i + str + " PARA O \nTERMINO DA SUA INTERNET\n\nEVITE FICAR SEM INTERNET \nE RENOVE SEU ACESSO");
        builder.setPositiveButton("Certo", (dialog, which) -> dialog.dismiss());
        AlertDialog dialog = builder.create();
        dialog.show();
    }

    public void alertLimiter(int i, int i2) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(getString(R.string.attention));
        builder.setMessage("ESSE USUARIO JÁ ESTA\n EM USO NO MOMENTO.\n\nNUNCA COMPARTILHE SEUS\nDADOS DE LOGIN.\n\n CASO ESSE PROBLEMA\nPERSISTA ENTRE EM CONTATO\nCOM SEU VENDEDOR.\n\nLIMITE: " + i + " | " + i2);
        builder.setPositiveButton("Certo", (dialog, which) -> dialog.dismiss());
        AlertDialog dialog = builder.create();
        dialog.show();
    }

    public void CheckUser() {
        SharedPreferences prefsPrivate = this.mConfig.getPrefsPrivate();
        final String username = prefsPrivate.getString(Settings.USUARIO_KEY, "");
        final String urlCheckUser = prefsPrivate.getString(Settings.urlcheckuser, "");

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Handler mainHandler = new Handler(Looper.getMainLooper());

        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(urlCheckUser);
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json;charset=UTF-8");
                connection.setRequestProperty("Accept", "application/json");
                connection.setDoOutput(true);
                connection.setDoInput(true);

                JSONObject jsonRequest = new JSONObject();
                jsonRequest.put("user", username);
                Log.i("JSON", jsonRequest.toString());

                // Envio do JSON usando try-with-resources
                try (OutputStream os = connection.getOutputStream()) {
                    byte[] input = jsonRequest.toString().getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }

                int responseCode = connection.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    StringBuilder response = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(
                            new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            response.append(line.trim());
                        }
                    }
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    String userResponse = jsonResponse.getString("username");
                    int countConnection = jsonResponse.getInt("count_connection");
                    String expirationDate = jsonResponse.getString("expiration_date");
                    int expirationDays = jsonResponse.getInt("expiration_days");
                    int limiterUser = jsonResponse.getInt("limiter_user");

                    mainHandler.post(() -> {
                        if ("not exist".equals(userResponse)) {
                            vencimento.setText(Html.fromHtml(
                                    "<strong><font color=\"red\">Usuário não encontrado no banco de dados!</strong>",
                                    Html.FROM_HTML_MODE_LEGACY));
                            user_limite.setText("");
                            dias_check.setText("");
                            return;
                        }
                        if (countConnection > limiterUser) {
                            alertLimiter(countConnection, limiterUser);
                            startOrStopTunnel(this);
                            user_limite.setText(Html.fromHtml(
                                    "<strong><font color=\"#0062AF\">Limite: </strong><strong><font color=\"red\">"
                                            + countConnection + " | " + limiterUser + "</strong>",
                                    Html.FROM_HTML_MODE_LEGACY));
                        } else {
                            user_limite.setText(Html.fromHtml(
                                    "<strong><font color=\"#0062AF\">Limite: </strong><strong><font color=\"green\">"
                                            + countConnection + " | " + limiterUser + "</strong>",
                                    Html.FROM_HTML_MODE_LEGACY));
                        }

                        vencimento.setText(Html.fromHtml(
                                "<strong><font color=\"#0062AF\">Vencimento: </strong><strong><font color=\"green\">"
                                        + expirationDate + "</strong>",
                                Html.FROM_HTML_MODE_LEGACY));

                        if (expirationDays > 7) {
                            dias_check.setText(Html.fromHtml(
                                    "<strong><font color=\"#0062AF\">Dias restantes: </strong><strong><font color=\"green\">"
                                            + expirationDays + "</strong>",
                                    Html.FROM_HTML_MODE_LEGACY));
                        } else if (expirationDays == 0) {
                            dias_check.setText(Html.fromHtml(
                                    "<strong><font color=\"#0062AF\">Dias restantes: </strong><strong><font color=\"red\">"
                                            + expirationDays + "</strong>",
                                    Html.FROM_HTML_MODE_LEGACY));
                            alertDiasExpirado();
                        } else {
                            dias_check.setText(Html.fromHtml(
                                    "<strong><font color=\"#0062AF\">Dias restantes: </strong><strong><font color=\"red\">"
                                            + expirationDays + "</strong>",
                                    Html.FROM_HTML_MODE_LEGACY));
                            alertDias(expirationDays, expirationDays == 1 ? " DIA" : " DIAS");
                        }
                    });
                } else {
                    mainHandler.post(() -> {
                        vencimento.setText(Html.fromHtml(
                                "<strong><font color=\"red\">Ocorreu um erro ao obter as informações do login!</strong>",
                                Html.FROM_HTML_MODE_LEGACY));
                        user_limite.setText("");
                        dias_check.setText("");
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
                executor.shutdown();
            }
        });
    }

    /**
     * Layout
     */

    private void carregarImagens() {
        ImageView fundoApp = findViewById(R.id.fundoApp);
        ImageView logoApp = findViewById(R.id.logoApp);
        ImageView bannerApp = findViewById(R.id.bannerApp);
        ImageView menuHome = findViewById(R.id.MenuHome);
        ImageView logsHome = findViewById(R.id.LogsHome);
        ImageView checkHome = findViewById(R.id.CheckHome);
        ImageView imgUser = findViewById(R.id.ImgUser);
        ImageView imgPass = findViewById(R.id.ImgPass);

        Theme theme = new Theme(getApplicationContext());
        this.theme = theme;

        carregarImagem(theme.getFundoUrl(), fundoApp);
        carregarImagem(theme.getLogoUrl(), logoApp);
        carregarImagem(theme.getBannerUrl(), bannerApp);
        carregarImagem(theme.getMenuUrl(), menuHome);
        carregarImagem(theme.getLogsUrl(), logsHome);
        carregarImagem(theme.getCheckUrl(), checkHome);
        carregarImagem(theme.getImgUser(), imgUser);
        carregarImagem(theme.getImgPass(), imgPass);
    }

    private void carregarImagem(String imageUrl, ImageView imageView) {
        Glide.with(this)
                .load(imageUrl)
                .into(imageView);
    }

    private void showCheckUserDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_checkuser);

        String corHex = theme.getDialogColor();

        if (corHex != null) {
            int cor = Color.TRANSPARENT;
            try {
                cor = Color.parseColor(corHex);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }

            View fundoPainel = dialog.findViewById(R.id.fundoCheckUser);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setShape(GradientDrawable.RECTANGLE);
            gradientDrawable.setColor(cor);
            gradientDrawable.setCornerRadius(convertDpToPx3());

            fundoPainel.setBackground(gradientDrawable);
        }

        TextView appVencimentoTextView = findViewById(R.id.venci);
        TextView appDiasCheckTextView = findViewById(R.id.dias);
        TextView appUserLimiteTextView = findViewById(R.id.limite);

        String appVencimentoText = appVencimentoTextView.getText().toString();
        String appDiasCheckText = appDiasCheckTextView.getText().toString();
        String appUserLimiteText = appUserLimiteTextView.getText().toString();

        ImageView closeButton = dialog.findViewById(R.id.btnClose);
        closeButton.setOnClickListener(v -> dialog.dismiss());

        TextView dialogAppVencimentoTextView = dialog.findViewById(R.id.dialogAppVencimento);
        dialogAppVencimentoTextView.setText(appVencimentoText);

        TextView dialogAppDiasCheckTextView = dialog.findViewById(R.id.dialogAppDiasCheck);
        dialogAppDiasCheckTextView.setText(appDiasCheckText);

        TextView dialogAppUserLimiteTextView = dialog.findViewById(R.id.dialogAppUserLimite);
        dialogAppUserLimiteTextView.setText(appUserLimiteText);

        dialog.getWindow().setBackgroundDrawableResource(R.drawable.transparent);
        dialog.show();
    }

    private void showMenuDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_menu);

        String corHex = theme.getDialogColor();

        if (corHex != null) {
            int cor = Color.TRANSPARENT;
            try {
                cor = Color.parseColor(corHex);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }

            View fundoPainel = dialog.findViewById(R.id.fundoMenu);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setShape(GradientDrawable.RECTANGLE);
            gradientDrawable.setColor(cor);
            gradientDrawable.setCornerRadius(convertDpToPx3());

            fundoPainel.setBackground(gradientDrawable);
        }

        Button roti = dialog.findViewById(R.id.btnRoteador);
        Button apn = dialog.findViewById(R.id.btnOpenApnSettings);
        Button web = dialog.findViewById(R.id.btnAbrirWebView);
        Button contato = dialog.findViewById(R.id.activity_mainAutorText);
        Button offline = dialog.findViewById(R.id.btnOffline);
        Button update = dialog.findViewById(R.id.btnUpdate);
        Button restart = dialog.findViewById(R.id.btnRestart);
        Button bateria = dialog.findViewById(R.id.btnBateria);

        roti.setOnClickListener(this::abrirRoteador);

        bateria.setOnClickListener(v -> openBateryOptimization());

        apn.setOnClickListener(v -> openApnSettings());

        web.setOnClickListener(v -> abrirWebView());

        contato.setOnClickListener(v -> abrirContato());

        offline.setOnClickListener(v -> openOffline());

        update.setOnClickListener(v -> updateConfig());

        restart.setOnClickListener(v -> restartApp());

        ImageView closeButton = dialog.findViewById(R.id.btnClose);
        closeButton.setOnClickListener(v -> dialog.dismiss());

        dialog.getWindow().setBackgroundDrawableResource(R.drawable.transparent);
        dialog.show();
    }

    public void abrirRoteador(View view) {
        Intent hostshare2 = new Intent(MainActivity.this, ProxySettings.class);
        startActivity(hostshare2);
    }

    private void abrirWebView() {
        Intent intent = new Intent(MainActivity.this, WebViewActivity.class);
        startActivity(intent);
    }

    private void abrirContato() {
        Intent intent = new Intent("android.intent.action.VIEW", Uri.parse(MainActivity.this.config.getContato()));
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        MainActivity.this.startActivity(Intent.createChooser(intent, MainActivity.this.getText(R.string.open_with)));
    }

    private void openApnSettings() {
        Intent intent = new Intent();
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        intent.setAction("android.settings.APN_SETTINGS");
        startActivity(intent);
    }

    private void openBateryOptimization() {
        try {
            Intent intent2 = new Intent();
            intent2.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent2.setAction("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS");
            startActivity(intent2);
            Toast.makeText(this, "Battery optimization > All apps > App > Dont't optimize", Toast.LENGTH_LONG).show();
        } catch (ActivityNotFoundException unused) {
            Toast.makeText(this, "Não disponivel para o seu aparelho", Toast.LENGTH_LONG).show();
        }
    }

    private void updateIpPublic(TextView textView) {
        String ipPublic = getIpPublic();
        textView.setText(ipPublic);
    }

    protected String getIpPublic() {
        final NetworkInfo network = connMgr.getActiveNetworkInfo();

        if (network != null && network.isConnectedOrConnecting()) {
            return TunnelUtils.getLocalIpAddress();
        } else {
            return getString(R.string.indisponivel);
        }
    }

    private void doLayout() {
        setContentView(R.layout.activity_main);

        ((TextView) findViewById(R.id.appNameOn)).setText(theme.getAppNameOn());

        findViewById(R.id.button_open_dialog).setOnClickListener(v -> showMenuDialog());
        findViewById(R.id.btnCheck).setOnClickListener(v -> showCheckUserDialog());
        findViewById(R.id.btnatt).setOnClickListener(v -> updateConfig());
        findViewById(R.id.btnPopup).setOnClickListener(v -> showLogsDialog());

        carregarImagens();

        serverSpinner      = findViewById(R.id.serverSpinner);
        payloadSpinner     = findViewById(R.id.payloadSpinner);
        vencimento         = findViewById(R.id.venci);
        dias_check         = findViewById(R.id.dias);
        user_limite        = findViewById(R.id.limite);
        mostrarsenha       = findViewById(R.id.mostrarsenha);
        connectionStatus   = findViewById(R.id.status);
        username           = findViewById(R.id.username);
        password           = findViewById(R.id.password);
        starterButton      = findViewById(R.id.activity_starterButtonMain);

        mostrarsenha.setOnClickListener(this);
        starterButton.setOnClickListener(this);

        serverList  = new ArrayList<>();
        payloadList = new ArrayList<>();

        serverAdapter  = new SpinnerAdapter(this, R.id.serverSpinner, serverList);
        payloadAdapter = new SpinnerAdapter(this, R.id.payloadSpinner, payloadList);

        serverSpinner.setAdapter(serverAdapter);
        payloadSpinner.setAdapter(payloadAdapter);

        loadServer();
        loadNetworks();

        serverSpinner.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                spinnerTouched = true;
            }
            return false;
        });

        final SharedPreferences prefs = mConfig.getPrefsPrivate();
        serverSpinner.setSelection(prefs.getInt("LastSelectedServer", 0));
        payloadSpinner.setSelection(prefs.getInt("LastSelectedPayload", 0));

        serverSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                prefs.edit().putInt("LastSelectedServer", position).apply();
                if (spinnerTouched) {
                    new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    }, 20);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        payloadSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                prefs.edit().putInt("LastSelectedPayload", position).apply();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        setuserpass();
    }

    public void doUpdateLayout() {
        doSaveData();
        setStarterButton(this.starterButton, this);
    }

    public void setuserpass() {
        SecurePreferences prefsPrivate = this.mConfig.getPrefsPrivate();
        this.username.setText(prefsPrivate.getString(SettingsConstants.USUARIO_KEY, ""));
        this.password.setText(prefsPrivate.getString(SettingsConstants.SENHA_KEY, ""));
    }

    private synchronized void doSaveData() {
        try {
            int selectedItemPosition = serverSpinner.getSelectedItemPosition();
            String user = config.getServersArray().getJSONObject(selectedItemPosition).optString("USER", "");
            String pass = config.getServersArray().getJSONObject(selectedItemPosition).optString("PASS", "");

            SharedPreferences.Editor editor = mConfig.getPrefsPrivate().edit();
            editor.putString(SettingsConstants.USUARIO_KEY, user.isEmpty() ? username.getText().toString() : user);
            editor.putString(SettingsConstants.SENHA_KEY, pass.isEmpty() ? password.getText().toString() : pass);
            editor.apply();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadServerData() {
        try {
            SecurePreferences prefsPrivate = mConfig.getPrefsPrivate();
            SharedPreferences.Editor editor = prefsPrivate.edit();

            // Listener para salvar a última seleção do servidor
            serverSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    mConfig.getPrefsPrivate().edit().putInt("LastSelectedServer", position).apply();
                }
                @Override
                public void onNothingSelected(AdapterView<?> parent) { }
            });

            // Listener para salvar a última seleção do payload
            payloadSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    mConfig.getPrefsPrivate().edit().putInt("LastSelectedPayload", position).apply();
                }
                @Override
                public void onNothingSelected(AdapterView<?> parent) { }
            });

            int selectedServerIndex = serverSpinner.getSelectedItemPosition();
            int selectedPayloadIndex = payloadSpinner.getSelectedItemPosition();

            // Recupera os dados da rede e do servidor com base nos índices selecionados
            JSONObject networkData = config.getNetworksArray().getJSONObject(selectedPayloadIndex);
            JSONObject serverData = config.getServersArray().getJSONObject(selectedServerIndex);

            // Armazena o nome da rede selecionada
            editor.putString("selected_network_name", networkData.getString("Name"));

            // Dados do servidor
            String serverIP = serverData.getString("ServerIP");
            String serverPort = serverData.getString("ServerPort");
            String sslPort = serverData.getString("SSLPort");
            String checkUser = serverData.getString("CheckUser");

            // Dados da rede
            String payload = networkData.getString("Payload");
            String sni = networkData.getString("SNI");
            String tlsIP = networkData.getString("TlsIP");
            String proxyIP = networkData.getString("ProxyIP");
            String proxyPort = networkData.getString("ProxyPort");
            String connectionType = networkData.getString("Info");

            // Substitui "[app_host]" pelo IP do servidor
            if ("[app_host]".equals(tlsIP)) {
                tlsIP = serverIP;
            }
            if ("[app_host]".equals(sni)) {
                sni = serverIP;
            }
            if ("[app_host]".equals(proxyIP)) {
                proxyIP = serverIP;
            }

            // Configura as preferências de acordo com o tipo de conexão
            switch (connectionType) {
                case "Ssl":
                    editor.putBoolean(SettingsConstants.PROXY_USAR_DEFAULT_PAYLOAD, true);
                    editor.putInt(SettingsConstants.TUNNELTYPE_KEY, 3);
                    editor.putString(SettingsConstants.SERVIDOR_KEY, serverIP);
                    editor.putString(SettingsConstants.SERVIDOR_PORTA_KEY, parseRandom(sslPort));
                    editor.putString(SettingsConstants.CUSTOM_SNI, sni);
                    break;
                case "Direct":
                    editor.putString(SettingsConstants.SERVIDOR_KEY, serverIP);
                    editor.putString(SettingsConstants.SERVIDOR_PORTA_KEY, parseRandom(serverPort));
                    editor.putString(SettingsConstants.CUSTOM_PAYLOAD_KEY, payload);
                    editor.putInt(SettingsConstants.TUNNELTYPE_KEY, 1);
                    break;
                case "Proxy":
                    editor.putBoolean(SettingsConstants.PROXY_USAR_DEFAULT_PAYLOAD, false);
                    editor.putInt(SettingsConstants.TUNNELTYPE_KEY, 2);
                    editor.putString(SettingsConstants.SERVIDOR_KEY, serverIP);
                    editor.putString(SettingsConstants.SERVIDOR_PORTA_KEY, parseRandom(serverPort));
                    editor.putString(SettingsConstants.PROXY_IP_KEY, proxyIP);
                    editor.putString(SettingsConstants.PROXY_PORTA_KEY, parseRandom(proxyPort));
                    editor.putString(SettingsConstants.CUSTOM_PAYLOAD_KEY, payload);
                    break;
                case "Tlsws":
                    editor.putString(SettingsConstants.SERVIDOR_KEY, tlsIP);
                    editor.putString(SettingsConstants.SERVIDOR_PORTA_KEY, parseRandom(sslPort));
                    editor.putString(SettingsConstants.CUSTOM_PAYLOAD_KEY, payload);
                    editor.putInt(SettingsConstants.TUNNELTYPE_KEY, 4);
                    editor.putString(SettingsConstants.CUSTOM_SNI, sni);
                    editor.putBoolean(SettingsConstants.PROXY_USAR_DEFAULT_PAYLOAD, false);
                    break;
                default:
                    // Opcional: tratar casos de conexão desconhecida
                    break;
            }

            editor.putString(SettingsConstants.APP_HOST, serverIP);
            editor.putString(SettingsConstants.urlcheckuser, checkUser);
            editor.apply();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadServer() {
        try {
            if (!serverList.isEmpty()) {
                serverList.clear();
                serverAdapter.notifyDataSetChanged();
            }
            for (int i = 0; i < config.getServersArray().length(); i++) {
                JSONObject obj = config.getServersArray().getJSONObject(i);
                serverList.add(obj);
                serverAdapter.notifyDataSetChanged();

            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadNetworks() {
        try {
            if (!payloadList.isEmpty()) {
                payloadList.clear();
                payloadAdapter.notifyDataSetChanged();
            }
            for (int i = 0; i < config.getNetworksArray().length(); i++) {
                JSONObject obj = config.getNetworksArray().getJSONObject(i);
                payloadList.add(obj);
                payloadAdapter.notifyDataSetChanged();

            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Tunnel SSH
     */

    public String parseRandom(String str) {
        try {
            if (!str.contains(";")) {
                return str;
            }
            String[] split = str.split(";");
            int nextInt = new Random().nextInt(split.length);
            if (nextInt >= split.length) {
                nextInt = 0;
            }
            return split[nextInt];
        } catch (Exception unused) {
            return str;
        }
    }

    public void startOrStopTunnel(AppCompatActivity activity) {
        Settings mConfig = new Settings(this);
        if (SkStatus.isTunnelActive()) {
            TunnelManagerHelper.stopSocksHttp(this);
        } else {
            if (TunnelUtils.isNetworkOnline(this)) {
                Toast.makeText(this, "Verifique sua conexão de rede!", Toast.LENGTH_SHORT).show();
            } else if (mConfig.getPrivString(Settings.USUARIO_KEY).isEmpty() ||
                    mConfig.getPrivString(Settings.SENHA_KEY).isEmpty()) {
                Toast.makeText(this, "Insira usuário e senha primeiro!", Toast.LENGTH_SHORT).show();
            } else {
                new Settings(activity);
                Intent intent = new Intent(activity, LaunchVpn.class);
                intent.setAction(Intent.ACTION_MAIN);
                activity.startActivity(intent);
            }
        }
        Settings.setUdpRandom(this, parseRandom(this.config.getUdpPort()));
    }

    public void setStarterButton(Button starterButton, AppCompatActivity activity) {
        String state = SkStatus.getLastState();
        boolean isRunning = SkStatus.isTunnelActive();

        if (starterButton != null) {
            int resId;

            new Settings(activity).getPrefsPrivate();

            if (SkStatus.SSH_INICIANDO.equals(state)) {
                resId = R.string.stop;
                starterButton.setEnabled(false);
            } else if (SkStatus.SSH_PARANDO.equals(state)) {
                resId = R.string.state_stopping;
                starterButton.setEnabled(false);
            } else {
                resId = isRunning ? R.string.stop : R.string.start;
                starterButton.setEnabled(true);
            }

            starterButton.setText(resId);
        }
    }

    private boolean isMostrarSenha = false;

    @Override
    public void onClick(View view) {
        int id = view.getId();
        if (id == R.id.activity_starterButtonMain) {
            handleMainButtonClick();
        } else if (id == R.id.mostrarsenha) {
            togglePasswordVisibility();
        }
    }

    private void handleMainButtonClick() {
        doSaveData();
        loadServerData();
        startOrStopTunnel(this);
    }

    private void togglePasswordVisibility() {
        isMostrarSenha = !isMostrarSenha;
        if (isMostrarSenha) {
            password.setTransformationMethod(null);
            mostrarsenha.setImageDrawable(AppCompatResources.getDrawable(this, R.drawable.ic_visibility_black_24dp));
        } else {
            password.setTransformationMethod(PasswordTransformationMethod.getInstance());
            mostrarsenha.setImageDrawable(AppCompatResources.getDrawable(this, R.drawable.ic_visibility_off_black_24dp));
        }
        password.setSelection(password.getText().length());
    }

    @Override
    public void updateState(final String state, String msg, int localizedResId, final ConnectionStatus level, Intent intent) {
        mHandler.post(() -> {
            doUpdateLayout();
            if (SkStatus.isTunnelActive()) {
                switch (level) {
                    case LEVEL_CONNECTED:
                        connectionStatus.setText(R.string.state_connected);
                        connectionStatus.setTextColor(Color.parseColor("#FF5EFF00"));
                        doSaveData();
                        setInputsEnabled(false);
                        scheduleTasks();
                        break;

                    case LEVEL_NOTCONNECTED:
                        connectionStatus.setText(R.string.state_disconnected);
                        setInputsEnabled(true);
                        break;

                    case LEVEL_CONNECTING_SERVER_REPLIED:
                        connectionStatus.setText(R.string.autenticando);
                        setInputsEnabled(false);
                        break;

                    case LEVEL_CONNECTING_NO_SERVER_REPLY_YET:
                        connectionStatus.setText(R.string.conectando);
                        connectionStatus.setTextColor(Color.parseColor("#FFFFFA00"));
                        setInputsEnabled(false);
                        break;

                    case LEVEL_AUTH_FAILED:
                        connectionStatus.setText(R.string.falha_na_autenticacao);
                        setInputsEnabled(true);
                        break;

                    case UNKNOWN_LEVEL:
                        connectionStatus.setText(R.string.state_disconnected);
                        connectionStatus.setTextColor(Color.parseColor("#FFFF0000"));
                        setInputsEnabled(true);
                        break;

                    case LEVEL_NONETWORK:
                        connectionStatus.setText(R.string.sem_internet);
                        break;
                    default:
                        throw new IllegalStateException("Unexpected value: " + level);
                }
            }
        });
    }

    private void setInputsEnabled(boolean enabled) {
        username.setEnabled(enabled);
        password.setEnabled(enabled);
        serverSpinner.setEnabled(enabled);
        payloadSpinner.setEnabled(enabled);
    }

    private void scheduleTasks() {
        Handler handler = new Handler(Looper.getMainLooper());
        handler.postDelayed(this::CheckUser, 1000);
        handler.postDelayed(this::carregarImagens, 1000);
        handler.postDelayed(this::updateConfig, 1000);
    }

    /**
     * Recebe locais Broadcast
     */

    private final BroadcastReceiver mActivityReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action == null)
                return;

            if (action.equals(UPDATE_VIEWS) && !isFinishing()) {
                doUpdateLayout();
            }
        }
    };

    private void showExitDialog() {
        Dialog dialog = new Dialog(this);
        dialog.setContentView(R.layout.dialog_exit);

        String corHex = theme.getDialogColor();
        if (corHex != null) {
            try {
                int cor = Color.parseColor(corHex);
                View fundoPainel = dialog.findViewById(R.id.fundoExit);
                GradientDrawable gradientDrawable = new GradientDrawable();
                gradientDrawable.setShape(GradientDrawable.RECTANGLE);
                gradientDrawable.setColor(cor);
                gradientDrawable.setCornerRadius(convertDpToPx3());
                fundoPainel.setBackground(gradientDrawable);
            } catch (IllegalArgumentException e) {
                e.printStackTrace();
            }
        }

        ImageView closeButton = dialog.findViewById(R.id.btnClose);
        closeButton.setOnClickListener(v -> dialog.dismiss());

        Button exitButton = dialog.findViewById(R.id.exitButton);
        exitButton.setText(getString(R.string.sair));
        exitButton.setOnClickListener(view -> {
            exitAll();
            dialog.dismiss();
        });

        Button minimizeButton = dialog.findViewById(R.id.minimizeButton);
        minimizeButton.setText(getString(R.string.minimize));
        minimizeButton.setOnClickListener(view -> {
            Intent startMain;
            startMain = new Intent(Intent.ACTION_MAIN).setPackage(getPackageName());
            startMain.addCategory(Intent.CATEGORY_HOME);
            startMain.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(startMain);
            dialog.dismiss();
        });

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(R.drawable.transparent);
        }
        dialog.show();
    }

    private void exitAll() {
        Intent stopTunnel = new Intent(MainService.TUNNEL_SSH_STOP_SERVICE);
        stopTunnel.setPackage(getPackageName()); // restringe o broadcast ao próprio app
        sendBroadcast(stopTunnel);
        finishAffinity();
        new Handler(Looper.getMainLooper()).postDelayed(() -> System.exit(0), 200);
    }

    private final Runnable mRunnable = new Runnable() {
        @Override
        public void run() {
            updateIpPublic(txtIpLocal);
            checkNetwork();
            mHandler.postDelayed(this, 5000);
        }
    };

    @Override
    public void onResume() {
        super.onResume();
        SkStatus.addStateListener(this);
        connMgr = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        txtIpLocal = findViewById(R.id.txtIpLocal);
        mHandler = new Handler();
        mHandler.postDelayed(mRunnable, 5000);
        setuserpass();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mHandler.removeCallbacks(mRunnable);
        doSaveData();
        SkStatus.removeStateListener(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(mActivityReceiver);
    }

    private void updateConfig() {
        showSearchUpdateToast();
        new Sms(MainActivity.this, theme);
        updateTheme();
        new UpdateConfig(this, result -> {
            try {
                if (!result.contains("Erro ao obter dados")) {
                    boolean newVersion = isNewVersion(result);
                    if (newVersion) {
                        try {
                            File file = new File(getFilesDir(), "Config.json");
                            FileOutputStream fos = new FileOutputStream(file);
                            OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
                            osw.write(result);
                            osw.close();
                            fos.close();
                            restartApp();
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    } else {
                        showUpdateToast();
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void updateTheme() {
        new UpdateTheme(this, result -> {
            try {
                if (!result.contains("Erro ao obter dados")) {
                    boolean newVersion = isNewVersionTheme(result);
                    if (newVersion) {
                        try {
                            File file = new File(getFilesDir(), "Theme.json");
                            FileOutputStream fos = new FileOutputStream(file);
                            OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
                            osw.write(result);
                            osw.close();
                            fos.close();
                            carregarImagens();
                            restartApp();
                        } catch (IOException e) {
                            e.printStackTrace();
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    public boolean isNewVersion(String str) {
        try {
            String version = config.getVersion();
            String versionNew = new JSONObject(str).getString("Version");
            return config.versionCompare(versionNew, version);
        } catch (JSONException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean isNewVersionTheme(String str) {
        try {
            String version = theme.getVersion();
            String versionNew = new JSONObject(str).getString("Version");
            return theme.versionCompare(versionNew, version);
        } catch (JSONException e) {
            e.printStackTrace();
            return false;
        }
    }

    private void showUpdateToast() {
        ViewGroup view = findViewById(R.id.container_atualizado_toast);
        View v = getLayoutInflater().inflate(R.layout.toast_atualizado, view);

        v.setBackground(ContextCompat.getDrawable(this, R.drawable.toast_sucess));

        TextView txtMessage = v.findViewById(R.id.atualizado_message);
        txtMessage.setText(R.string.atualizado);

        Toast toast = new Toast(this);
        toast.setView(v);
        toast.setDuration(Toast.LENGTH_SHORT);
        toast.show();
    }

    private void showSearchUpdateToast() {
        ViewGroup view = findViewById(R.id.container_procurando_toast);
        View v = getLayoutInflater().inflate(R.layout.toast_procurando, view);

        v.setBackground(ContextCompat.getDrawable(this, R.drawable.toast_search));

        TextView txtMessage = v.findViewById(R.id.procurando_message);
        txtMessage.setText(R.string.procurando);

        Toast toast = new Toast(this);
        toast.setView(v);
        toast.setDuration(Toast.LENGTH_SHORT);
        toast.show();
    }

    private void restartApp() {
        Intent intent = new Intent(getApplicationContext(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }

    public void openOffline() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_FILE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_FILE && resultCode == RESULT_OK) {
            Uri uri = data.getData();
            String intentData = importer(uri);

            try {
                File file = new File(getFilesDir(), "Config.json");
                OutputStream out = new FileOutputStream(file);
                out.write(intentData.getBytes());
                out.flush();
                out.close();
                restartApp();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private String importer(Uri uri) {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(getContentResolver().openInputStream(uri)))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return builder.toString();
    }
}