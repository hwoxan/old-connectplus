package com.ultrasshservice;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.pudim.pnetplus.R;
import com.ultrasshservice.config.Settings;
import com.ultrasshservice.logger.ConnectionStatus;
import com.ultrasshservice.logger.SkStatus;
import com.ultrasshservice.tunnel.TunnelManagerHelper;

public class LaunchVpn extends AppCompatActivity
        implements DialogInterface.OnCancelListener {
    public static final String EXTRA_HIDELOG = "com.ace.injector.showNoLogWindow";

    private static final int START_VPN_PROFILE = 70;

    private Settings mConfig;
    private boolean mhideLog = false;

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        setContentView(R.layout.launchvpn);

        mConfig = new Settings(this);

        startVpnFromIntent();
        //throw new RuntimeException();
    }

    protected void startVpnFromIntent() {
        // Resolve the intent
        final Intent intent = getIntent();
        final String action = intent.getAction();
        if (Intent.ACTION_MAIN.equals(action)) {
            // Check if we need to clear the log
            if (mConfig.getAutoClearLog())
                SkStatus.clearLog();

            mhideLog = intent.getBooleanExtra(EXTRA_HIDELOG, false);

            launchVPN();
        }
    }


    @Override
    public void onCancel(DialogInterface p1) {
        SkStatus.updateStateString("USER_VPN_PASSWORD_CANCELLED", "", R.string.state_user_vpn_password_cancelled,
                ConnectionStatus.LEVEL_NOTCONNECTED);
        finish();
    }

    private void showLogWindow() {
        Intent updateView = new Intent("com.pudim.pnetplus:openLogs");
        updateView.setPackage(getPackageName()); // restringe ao próprio app
        sendBroadcast(updateView);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == START_VPN_PROFILE) {
            if (resultCode == Activity.RESULT_OK) {
                SharedPreferences prefs = mConfig.getPrefsPrivate();
                if (prefs.getInt(Settings.TUNNELTYPE_KEY, Settings.bTUNNEL_TYPE_SSH_DIRECT) == Settings.bTUNNEL_TYPE_SSH_PROXY &&
                        (mConfig.getPrivString(Settings.PROXY_IP_KEY).isEmpty() || mConfig.getPrivString(Settings.PROXY_PORTA_KEY).isEmpty())) {
                    SkStatus.updateStateString("USER_VPN_PASSWORD_CANCELLED", "", R.string.state_user_vpn_password_cancelled,
                            ConnectionStatus.LEVEL_NOTCONNECTED);
                    Toast.makeText(this, R.string.error_proxy_invalid,
                            Toast.LENGTH_SHORT).show();
                    finish();
                } else if (!prefs.getBoolean(Settings.PROXY_USAR_DEFAULT_PAYLOAD, true) && mConfig.getPrivString(Settings.CUSTOM_PAYLOAD_KEY).isEmpty()) {
                    SkStatus.updateStateString("USER_VPN_PASSWORD_CANCELLED", "", R.string.state_user_vpn_password_cancelled,
                            ConnectionStatus.LEVEL_NOTCONNECTED);
                    Toast.makeText(this, R.string.error_empty_payload,
                            Toast.LENGTH_SHORT).show();

                    finish();
                } else if (mConfig.getPrivString(Settings.SERVIDOR_KEY).isEmpty() || mConfig.getPrivString(Settings.SERVIDOR_PORTA_KEY).isEmpty()) {
                    SkStatus.updateStateString("USER_VPN_PASSWORD_CANCELLED", "", R.string.state_user_vpn_password_cancelled,
                            ConnectionStatus.LEVEL_NOTCONNECTED);
                    Toast.makeText(this, R.string.error_empty_settings,
                            Toast.LENGTH_SHORT).show();
                } else {
                    if (!mhideLog) {
                        showLogWindow();
                    }

                    TunnelManagerHelper.startSocksHttp(this);
                    finish();
                }

            } else if (resultCode == Activity.RESULT_CANCELED) {
                // User does not want us to start, so we just vanish
                SkStatus.updateStateString("USER_VPN_PERMISSION_CANCELLED", "", R.string.state_user_vpn_permission_cancelled,
                        ConnectionStatus.LEVEL_NOTCONNECTED);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
                    SkStatus.logError(R.string.nought_alwayson_warning);

                finish();
            }
        }
    }

    private void launchVPN() {
        Intent intent = VpnService.prepare(this);

        if (intent != null) {
            SkStatus.updateStateString("USER_VPN_PERMISSION", "", R.string.state_user_vpn_permission,
                    ConnectionStatus.LEVEL_WAITING_FOR_USER_INPUT);
            // Start the query
            try {
                startActivityForResult(intent, START_VPN_PROFILE);
            } catch (ActivityNotFoundException ane) {
                // Shame on you Sony! At least one user reported that
                // an official Sony Xperia Arc S image triggers this exception
                SkStatus.logError(R.string.no_vpn_support_image);
                showLogWindow();
            }
        } else {
            onActivityResult(START_VPN_PROFILE, AppCompatActivity.RESULT_OK, null);
        }
    }

}