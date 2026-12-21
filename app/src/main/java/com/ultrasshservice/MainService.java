package com.ultrasshservice;

import static android.app.PendingIntent.FLAG_CANCEL_CURRENT;
import static android.app.PendingIntent.FLAG_IMMUTABLE;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.PowerManager;
import android.telephony.TelephonyManager;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.pudim.pnetplus.MainActivity;
import com.pudim.pnetplus.R;
import com.ultrasshservice.aidl.IUltraSSHServiceInternal;
import com.ultrasshservice.config.Settings;
import com.ultrasshservice.logger.ConnectionStatus;
import com.ultrasshservice.logger.SkStatus;
import com.ultrasshservice.tunnel.TunnelManagerThread;
import com.ultrasshservice.tunnel.TunnelUtils;
import com.ultrasshservice.util.DummyActivity;

@RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
public class MainService extends Service
        implements SkStatus.StateListener {
    private static final String TAG = MainService.class.getSimpleName();
    public static final String START_SERVICE = "com.pudim.pnetplus:startTunnel";
    private static final int PRIORITY_MIN = -2;
    private static final int PRIORITY_DEFAULT = 0;
    private static final int PRIORITY_MAX = 2;
    private NotificationManager mNotificationManager;
    private Handler mHandler;
    private Settings mPrefs;
    private Thread mTunnelThread;
    private PowerManager.WakeLock wakeLock;
    private TunnelManagerThread mTunnelManager;
    private ConnectivityManager connMgr;
    private final IBinder mBinder = new IUltraSSHServiceInternal.Stub() {

        @Override
        public void stopVPN() {
            MainService.this.stopTunnel();
        }

    };

    @Override
    public void onCreate() {
        Log.i(TAG, "onCreate");

        super.onCreate();
        mPrefs = new Settings(this);
        mHandler = new Handler();
        connMgr = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        mNotificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
    }


    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.i(TAG, "onStartCommand");

        startTunnelBroadcast();

        SkStatus.addStateListener(this);

        if (intent != null && START_SERVICE.equals(intent.getAction()))
            return START_NOT_STICKY;

        String stateMsg = getString(SkStatus.getLocalizedState(SkStatus.getLastState()));
        showNotification(stateMsg, NOTIFICATION_CHANNEL_NEWSTATUS_ID, ConnectionStatus.LEVEL_START);

        new Thread(this::startTunnel).start();

        return Service.START_NOT_STICKY;
    }

    /**
     * Tunnel
     */

    private void setWakelock() {
        try {
            PowerManager.WakeLock newWakeLock = ((PowerManager) getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MainService::WakelockService");
            this.wakeLock = newWakeLock;
            newWakeLock.acquire(10 * 60 * 1000L);
            SkStatus.logInfo("CPU Wakelock Ativo");
        } catch (Exception e) {
            Log.d("WAKELOCK: ", e.getMessage());
        }
    }

    private void unsetWakelock() {
        PowerManager.WakeLock wakeLock2 = wakeLock;
        if (wakeLock2 != null && wakeLock2.isHeld()) {
            Log.e("WAKELOCK", "is disabled");
            wakeLock.release();
            SkStatus.logInfo("CPU Wakelock Parado");
        }
    }

    public synchronized void startTunnel() {

        SkStatus.updateStateString(SkStatus.SSH_INICIANDO, getString(R.string.starting_service_ssh));

        networkStateChange();

        TelephonyManager telephonyManager =
                ((TelephonyManager) getApplicationContext().getSystemService(Context.TELEPHONY_SERVICE));
        String simOperatorName = telephonyManager.getSimOperatorName();
        String RegionSim = telephonyManager.getSimCountryIso();

        if (mPrefs.getWakelock()) {
            setWakelock();
        }

        SkStatus.logInfo(
                "Operator : "
                        + "<strong>"
                        + simOperatorName
                        + " ( "
                        + RegionSim.toUpperCase()
                        + " ) "
                        + "</strong>");
        SkStatus.logInfo(String.format("Ip Local: %s", getIpPublic()));

        try {
            SharedPreferences prefs = mPrefs.getPrefsPrivate();
            prefs.getInt(Settings.TUNNELTYPE_KEY, Settings.bTUNNEL_TYPE_SSH_DIRECT);

            mTunnelManager = new TunnelManagerThread(mHandler, this);
            mTunnelManager.setOnStopClienteListener(this::endTunnelService);
            mTunnelThread = new Thread(mTunnelManager);
            mTunnelThread.start();

        } catch (Exception e) {
            SkStatus.logException(e);
            endTunnelService();
        }
    }

    public synchronized void stopTunnel() {
        SharedPreferences prefs = mPrefs.getPrefsPrivate();
        prefs.getInt(Settings.TUNNELTYPE_KEY, Settings.bTUNNEL_TYPE_SSH_DIRECT);

        if (mTunnelManager != null) {
            mTunnelManager.stopAll();

            networkStateChange();

            if (mTunnelThread != null) {

                mTunnelThread.interrupt();

            }

            mTunnelManager = null;
            if (wakeLock != null) {
                unsetWakelock();
            }

        }
    }

    protected String getIpPublic() {

        final android.net.NetworkInfo network = connMgr
                .getActiveNetworkInfo();

        if (network != null && network.isConnectedOrConnecting()) {
            return TunnelUtils.getLocalIpAddress();
        } else {
            return "Indisponivel";
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    @Override
    public void onDestroy() {
        Log.i(TAG, "onDestroy");

        super.onDestroy();

        stopTunnel();

        stopTunnelBroadcast();

        SkStatus.removeStateListener(this);
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        Log.d(TAG, "task removed");
        Intent intent = new Intent(this, DummyActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        SkStatus.logWarning("<font color='#C33E3D'>Low Connection !</font>");
    }

    public void endTunnelService() {
        mHandler.post(() -> {
            stopForeground(true);
            stopSelf();
            SkStatus.removeStateListener(MainService.this);
        });
    }

    public static final String NOTIFICATION_CHANNEL_BG_ID = "openvpn_bg";
    public static final String NOTIFICATION_CHANNEL_NEWSTATUS_ID = "openvpn_newstat";
    public static final String NOTIFICATION_CHANNEL_USERREQ_ID = "openvpn_userreq";
    private NotificationCompat.Builder mNotifyBuilder = null;
    private String lastChannel;

    private void showNotification(final String msg, final String channel, final ConnectionStatus status) {
        // Obtém as preferências e outros parâmetros
        SharedPreferences prefs = mPrefs.getPrefsPrivate();
        int icon = getIconByConnectionStatus(status);
        String networkName = prefs.getString("selected_network_name", getString(R.string.app_name));

        int tunnelType = prefs.getInt(Settings.TUNNELTYPE_KEY, Settings.bTUNNEL_TYPE_SSH_DIRECT);
        String type;
        switch (tunnelType) {
            case Settings.bTUNNEL_TYPE_SSH_PROXY:
                type = "PROXY | " + networkName;
                break;
            case Settings.bTUNNEL_TYPE_SSH_SSLTUNNEL:
                type = "SSL | " + networkName;
                break;
            case Settings.bTUNNEL_TYPE_PAY_SSL:
                type = "SSL + PAY | " + networkName;
                break;
            default:
                type = "DIRECT | " + networkName;
                break;
        }

        if (mNotifyBuilder == null) {
            mNotifyBuilder = new NotificationCompat.Builder(this, channel)
                    .setContentTitle(type)
                    .setOnlyAlertOnce(true)
                    .setOngoing(true)
                    .setWhen(System.currentTimeMillis());
            addVpnActionsToNotification(mNotifyBuilder);
            lpNotificationExtras(mNotifyBuilder);
        } else {
            mNotifyBuilder.setChannelId(channel)
                    .setContentTitle(type)
                    .setWhen(System.currentTimeMillis());
        }

        int priority = PRIORITY_DEFAULT;
        if (NOTIFICATION_CHANNEL_BG_ID.equals(channel)) {
            priority = PRIORITY_MIN;
        } else if (NOTIFICATION_CHANNEL_USERREQ_ID.equals(channel)) {
            priority = PRIORITY_MAX;
        }

        mNotifyBuilder.setSmallIcon(icon)
                .setContentText(msg);

        PendingIntent pendingIntent;
        if (status == ConnectionStatus.LEVEL_WAITING_FOR_USER_INPUT) {
            Intent intent = new Intent(this, MainActivity.class);
            pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE);
        } else {
            pendingIntent = getGraphPendingIntent(this);
        }
        mNotifyBuilder.setContentIntent(pendingIntent);

        jbNotificationExtras(priority, mNotifyBuilder);

        if (msg != null && !msg.isEmpty()) {
            mNotifyBuilder.setTicker(msg);
        }

        Notification notification = mNotifyBuilder.build();
        int notificationId = channel.hashCode();

        startForeground(notificationId, notification);
        mNotificationManager.notify(notificationId, notification);

        if (lastChannel != null && !channel.equals(lastChannel)) {
            mNotificationManager.cancel(lastChannel.hashCode());
        }
        lastChannel = channel;
    }

    private void lpNotificationExtras(NotificationCompat.Builder nbuilder) {
        nbuilder.setCategory(NotificationCompat.CATEGORY_SERVICE);
        nbuilder.setLocalOnly(true);
    }

    private void jbNotificationExtras(int priority,
                                      NotificationCompat.Builder nbuilder) {
        try {
            if (priority != 0) {
                nbuilder.setPriority(priority);
                nbuilder.setUsesChronometer(true);
            }

        } catch (Exception e) {
            SkStatus.logException(e);
        }
    }

    private void addVpnActionsToNotification(NotificationCompat.Builder nbuilder) {

        Intent reconnectVPN = new Intent(this, MainReceiver.class);
        reconnectVPN.setAction(MainReceiver.ACTION_SERVICE_RESTART);
        PendingIntent reconnectPendingIntent = PendingIntent.getBroadcast(this, 0, reconnectVPN, FLAG_CANCEL_CURRENT | FLAG_IMMUTABLE);

        nbuilder.addAction(R.drawable.round_clear_24,
                getString(R.string.reconnect), reconnectPendingIntent);

        Intent disconnectVPN = new Intent(this, MainReceiver.class);
        disconnectVPN.setAction(MainReceiver.ACTION_SERVICE_STOP);
        PendingIntent disconnectPendingIntent = PendingIntent.getBroadcast(this, 0, disconnectVPN, FLAG_CANCEL_CURRENT | FLAG_IMMUTABLE);
        nbuilder.addAction(R.drawable.outline_info_24,
                getString(R.string.stop), disconnectPendingIntent);
    }

    private int getIconByConnectionStatus(ConnectionStatus level) {
        switch (level) {
            case LEVEL_CONNECTED:
                return R.drawable.ic_cloud_black_24dp;
            case LEVEL_AUTH_FAILED:
            case LEVEL_NONETWORK:
            case LEVEL_NOTCONNECTED:
                return R.drawable.ic_cloud_off_black_24dp;
            case LEVEL_CONNECTING_NO_SERVER_REPLY_YET:
            case LEVEL_CONNECTING_SERVER_REPLIED:
            case UNKNOWN_LEVEL:
            default:
                return R.drawable.ic_connecting;
        }
    }

    public static PendingIntent getGraphPendingIntent(Context context) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * SkStatus.StateListener
     */

    @Override
    public void updateState(String state, String msg, int resid, ConnectionStatus level, Intent intent) {

        if (mTunnelThread == null)
            return;

        String channel = NOTIFICATION_CHANNEL_BG_ID;
        if (level.equals(ConnectionStatus.LEVEL_CONNECTED)) {
            channel = NOTIFICATION_CHANNEL_USERREQ_ID;
        }

        String stateMsg = getString(SkStatus.getLocalizedState(SkStatus.getLastState()));
        showNotification(stateMsg, channel, level);
    }

    /**
     * Tunnel Broadcast
     */

    private final ConnectivityManager.NetworkCallback networkCallback =
            new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network network) {
                    super.onAvailable(network);
                    SkStatus.logDebug("Rede disponível");
                }

                @Override
                public void onLost(@NonNull Network network) {
                    super.onLost(network);
                    SkStatus.logDebug("Rede perdida");
                }

                @Override
                public void onUnavailable() {
                    super.onUnavailable();
                    SkStatus.logDebug("Rede indisponível");
                }
            };

    public static final String TUNNEL_SSH_RESTART_SERVICE = MainService.class.getName() + "::restartservicebroadcast",
            TUNNEL_SSH_STOP_SERVICE = MainService.class.getName() + "::stopservicebroadcast";

    private void startTunnelBroadcast() {
        connMgr.registerDefaultNetworkCallback(networkCallback);

        IntentFilter broadcastFilter = new IntentFilter();
        broadcastFilter.addAction(TUNNEL_SSH_STOP_SERVICE);
        broadcastFilter.addAction(TUNNEL_SSH_RESTART_SERVICE);

        ContextCompat.registerReceiver(this, mTunnelSSHBroadcastReceiver, broadcastFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    private void stopTunnelBroadcast() {
        unregisterReceiver(mTunnelSSHBroadcastReceiver);

        connMgr.unregisterNetworkCallback(networkCallback);
    }

    private final BroadcastReceiver mTunnelSSHBroadcastReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            final String action = intent.getAction();

            if (action == null) {
                return;
            }

            if (action.equals(TUNNEL_SSH_RESTART_SERVICE)) {
                new Thread(() -> {
                    if (mTunnelManager != null) {
                        mTunnelManager.reconnectSSH();
                    }
                }).start();
            } else if (action.equals(TUNNEL_SSH_STOP_SERVICE)) {
                endTunnelService();
            }
        }
    };

    protected void networkStateChange() {
        String netStateString = "not connected";
        try {
            ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (connectivityManager != null) {
                Network activeNetwork = connectivityManager.getActiveNetwork();
                if (activeNetwork != null) {
                    NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(activeNetwork);
                    if (capabilities != null) {
                        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                            netStateString = "Connected via WIFI";
                        } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                            netStateString = "Connected via Cellular";
                        } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                            netStateString = "Connected via Ethernet";
                        } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) {
                            netStateString = "Connected via Bluetooth";
                        } else {
                            netStateString = "Connected via unknown transport";
                        }
                    }
                }
            }
        } catch (Exception e) {
            netStateString = e.getMessage();
        }
        SkStatus.logInfo(netStateString);
    }
}