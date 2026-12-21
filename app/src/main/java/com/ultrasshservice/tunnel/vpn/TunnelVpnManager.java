package com.ultrasshservice.tunnel.vpn;

import static android.app.Service.START_NOT_STICKY;
import static android.app.Service.START_STICKY;

import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import com.pudim.pnetplus.R;
import com.ultrasshservice.config.Settings;
import com.ultrasshservice.config.SettingsConstants;
import com.ultrasshservice.logger.SkStatus;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

@RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
public class TunnelVpnManager implements Tunnel.HostService {
    private static final String TAG = "TunnelManager";
    public static final String VPN_SETTINGS = "vpnSettings";

    private TunnelVpnSettings mSettings;
    private final TunnelVpnService mParentService;
    private final Tunnel mTunnel;
    private Thread mTunnelThread;
    private CountDownLatch mTunnelThreadStopSignal;
    private final AtomicBoolean mIsStopping = new AtomicBoolean(false);
    private final AtomicBoolean mIsReconnecting = new AtomicBoolean(false);

    public TunnelVpnManager(TunnelVpnService tunnelVpnService) {
        this.mParentService = tunnelVpnService;
        this.mTunnel = Tunnel.newTunnel(this);
    }

    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.i(TAG, "onStartCommand");

        if (intent == null || (mSettings = intent.getParcelableExtra(VPN_SETTINGS)) == null) {
            Log.e(TAG, "Failed to receive VPN settings.");
            mParentService.broadcastVpnStart(false);
            return START_NOT_STICKY;
        }

        if (mSettings.mSocksServer == null || mSettings.mDnsResolver == null) {
            Log.e(TAG, "Missing VPN configuration.");
            mParentService.broadcastVpnStart(false);
            return START_NOT_STICKY;
        }

        try {
            if (mTunnel.startRouting(mSettings)) {
                return START_STICKY;
            }
            Log.e(TAG, "Failed to establish VPN");
        } catch (Exception e) {
            Log.e(TAG, "Failed to establish VPN: " + e.getMessage(), e);
            SkStatus.logError("<strong><font color='red'>ERRO - ALTERE O PROTOCO DE APN(IPV4)</strong>");
            Toast.makeText(mParentService, "ERRO - ALTERE O PROTOCO DE APN(IPV4)", Toast.LENGTH_SHORT).show();
        }

        mParentService.broadcastVpnStart(false);
        return START_NOT_STICKY;
    }

    public void onDestroy() {
        if (mTunnelThread != null) {
            signalStopService();
            try {
                mTunnelThread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            mTunnelThread = null;
            mTunnelThreadStopSignal = null;
        }
    }

    public void signalStopService() {
        if (mTunnelThreadStopSignal != null) {
            mTunnelThreadStopSignal.countDown();
        }
    }

    public void restartTunnel(String newServer) {
        Log.i(TAG, "Restarting tunnel.");
        if (newServer != null && !newServer.equals(mSettings.mSocksServer)) {
            mSettings.mSocksServer = newServer;
            mIsReconnecting.set(true);
            signalStopService();
        } else {
            mParentService.broadcastVpnStart(true);
        }
    }

    private void startTunnel() {
        mTunnelThreadStopSignal = new CountDownLatch(1);
        mTunnelThread = new Thread(() -> runTunnel(mSettings.mSocksServer, mSettings.mDnsResolver, mSettings.mDnsForward, mSettings.mUdpResolver, mSettings.mUdpDnsRelay));
        mTunnelThread.start();
    }

    private void runTunnel(String socksServer, String[] dnsResolvers, boolean dnsForward, String udpResolver, boolean udpDnsRelay) {
        mIsStopping.set(false);
        try {
            if (!mTunnel.startTunneling(socksServer, dnsResolvers, dnsForward, udpResolver, udpDnsRelay)) {
                throw new Exception("Application is not prepared or revoked");
            }
            Log.i(TAG, "VPN service running");
            mParentService.broadcastVpnStart(true);
            mTunnelThreadStopSignal.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Log.e(TAG, "Start tunnel failed: " + e.getMessage(), e);
            mParentService.broadcastVpnStart(false);
        } finally {
            stopTunnel();
        }
    }

    private void stopTunnel() {
        if (mIsReconnecting.get()) {
            Log.i(TAG, "Stopping tunnel.");
            mTunnel.stopTunneling();
        } else {
            Log.i(TAG, "Stopping VPN and tunnel.");
            mTunnel.stop();
            mParentService.stopForeground(true);
            mParentService.stopSelf();
        }
        mIsReconnecting.set(false);
    }

    @Override
    public String getAppName() {
        return getContext().getString(R.string.app_name);
    }

    @Override
    public Context getContext() {
        return mParentService;
    }

    @Override
    public VpnService.Builder newVpnServiceBuilder() {
        return mParentService.newBuilder();
    }

    @Override
    public void onDiagnosticMessage(String message) {
        if (new Settings(getContext()).getPrefsPrivate().getBoolean(SettingsConstants.CONFIG_PROTEGER_KEY, false)) {
            for (String ip : mSettings.mExcludeIps) {
                message = message.replace(ip, "********");
            }
        }
        SkStatus.logInfo(message);
    }

    @Override
    public void onTunnelConnected() {
        SkStatus.logInfo("<strong><font color='green'>Tunnel Conectado</font></strong>");
    }

    @Override
    public void onVpnEstablished() {
        SkStatus.logInfo("<strong>VPN Established</strong>");
        startTunnel();
    }
}
