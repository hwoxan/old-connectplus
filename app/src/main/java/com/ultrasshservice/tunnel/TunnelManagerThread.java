package com.ultrasshservice.tunnel;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Handler;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.RequiresApi;
import androidx.core.content.ContextCompat;

import com.pudim.pnetplus.R;
import com.trilead.ssh2.Connection;
import com.trilead.ssh2.ConnectionMonitor;
import com.trilead.ssh2.DynamicPortForwarder;
import com.trilead.ssh2.InteractiveCallback;
import com.trilead.ssh2.KnownHosts;
import com.trilead.ssh2.ProxyData;
import com.trilead.ssh2.ServerHostKeyVerifier;
import com.trilead.ssh2.transport.TransportManager;
import com.ultrasshservice.config.PasswordCache;
import com.ultrasshservice.config.Settings;
import com.ultrasshservice.config.SettingsConstants;
import com.ultrasshservice.logger.SkStatus;
import com.ultrasshservice.tunnel.vpn.TunnelState;
import com.ultrasshservice.tunnel.vpn.TunnelVpnManager;
import com.ultrasshservice.tunnel.vpn.TunnelVpnService;
import com.ultrasshservice.tunnel.vpn.TunnelVpnSettings;
import com.ultrasshservice.tunnel.vpn.VpnUtils;
import com.ultrasshservice.util.securepreferences.SecurePreferences;

import java.io.File;
import java.io.IOException;
import java.net.UnknownHostException;
import java.util.List;
import java.util.concurrent.CountDownLatch;

@RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
public class TunnelManagerThread
        implements Runnable, InteractiveCallback,
        ServerHostKeyVerifier {
    private static final String TAG = TunnelManagerThread.class.getSimpleName();

    private OnStopCliente mListener;
    private final Context mContext;
    private final Handler mHandler;
    private final Settings mConfig;
    private boolean mStopping = false;
    private boolean mStarting = false;
    private CountDownLatch mTunnelThreadStopSignal;
    private String nextServerIP;
    private int currentServerIndex;
    private int currentDirectPayloadIndex;
    private int currentServerTlsIndex;
    private int currentTlsPayloadIndex;
    private int currentSNIIndex;
    private String nextProxyIP;
    private String nextTlsIP;
    private int currentProxyIndex;
    private int currentPayloadIndex;

    public interface OnStopCliente {
        void onStop();
    }

    public TunnelManagerThread(Handler handler, Context context) {
        mContext = context;
        mHandler = handler;
        mConfig = new Settings(context);
    }

    public void setOnStopClienteListener(OnStopCliente listener) {
        mListener = listener;
    }

    @Override
    public void run() {
        SkStatus.clearLogOculto();
        mStarting = true;
        mTunnelThreadStopSignal = new CountDownLatch(1);

        SkStatus.logInfo("<strong>" + mContext.getString(R.string.starting_service_ssh) + "</strong>");

        int tries = 0;
        while (!mStopping) {
            try {
                if (!TunnelUtils.isNetworkOnline(mContext)) {
                    if (tries > 0) {
                        SkStatus.logInfo("<strong>" + mContext.getString(R.string.state_reconnecting) + "</strong>");
                    }
                    Thread.sleep(500);
                    startClienteSSH();
                    break;
                } else {
                    SkStatus.updateStateString(SkStatus.SSH_AGUARDANDO_REDE, mContext.getString(R.string.state_nonetwork));
                    SkStatus.logInfo(mContext.getString(R.string.state_nonetwork));
                    Thread.sleep(5000);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                stopAll();
                break;
            } catch (Exception e) {
                SkStatus.logError("<strong>" + mContext.getString(R.string.state_disconnected) + "</strong> - " + e.getMessage());
                closeSSH();
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    stopAll();
                    break;
                }
            }
            tries++;
        }

        mStarting = false;

        if (!mStopping) {
            try {
                mTunnelThreadStopSignal.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        if (mListener != null) {
            mListener.onStop();
        }
    }

    public void stopAll() {
        if (mStopping) return;

        SkStatus.updateStateString(SkStatus.SSH_PARANDO, mContext.getString(R.string.stopping_service_ssh));
        SkStatus.logInfo("<strong>" + mContext.getString(R.string.stopping_service_ssh) + "</strong>");

        new Thread(() -> {
            mStopping = true;

            if (mTunnelThreadStopSignal != null)
                mTunnelThreadStopSignal.countDown();

            closeSSH();


            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }

            SkStatus.updateStateString(SkStatus.SSH_DESCONECTADO, mContext.getString(R.string.state_disconnected));

            mStarting = false;
            mReconnecting = false;
        }).start();
    }

    /**
     * Forwarder
     */

    protected void startForwarder(int portaLocal) throws Exception {
        if (!mConnected) {
            throw new Exception();
        }
        startForwarderSocks(portaLocal);
        startTunnelVpnService();
    }

    protected void stopForwarder() {
        stopTunnelVpnService();
        stopForwarderSocks();
    }

    /**
     * Cliente SSH
     */

    private static final int AUTH_TRIES = 1;
    private Connection mConnection;
    private boolean mConnected = false;

    protected void startClienteSSH() throws Exception {
        mStopping = false;

        String servidor = mConfig.getPrivString(Settings.SERVIDOR_KEY);
        int porta = Integer.parseInt(mConfig.getPrivString(Settings.SERVIDOR_PORTA_KEY));
        String usuario = mConfig.getPrivString(Settings.USUARIO_KEY);
        SkStatus.logInfo("SSH Username: <strong>" + usuario + "</strong>");

        String _senha = mConfig.getPrivString(Settings.SENHA_KEY);
        String senha = _senha.isEmpty() ? PasswordCache.getAuthPassword(null, false) : _senha;

        String keyPath = mConfig.getSSHKeypath();
        int portaLocal = Integer.parseInt(mConfig.getPrivString(Settings.PORTA_LOCAL_KEY));

        try {
            conectar(servidor, porta);

            for (int i = 0; i < AUTH_TRIES; i++) {
                if (mStopping) {
                    return;
                }

                try {
                    autenticar(usuario, senha, keyPath);
                    break;
                } catch (IOException e) {
                    if (i == AUTH_TRIES - 1) {
                        throw new IOException("Falha na autenticação", e);
                    }
                    try {
                        Thread.sleep(3000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }

            SkStatus.updateStateString(SkStatus.SSH_CONECTADO, "SSH connection established");
            SkStatus.logInfo("<strong>" + mContext.getString(R.string.state_connected) + "</strong>");

            startForwarder(portaLocal);

        } catch (Exception e) {
            mConnected = false;
            throw e;
        }
    }

    public synchronized void closeSSH() {
        stopForwarder();
        if (mConnection != null) {
            SkStatus.logDebug("Stopping SSH");
            mConnection.close();
        }
    }

    protected void conectar(String host, int port) throws Exception {
        if (!mStarting) {
            throw new IllegalStateException("Não é possível iniciar a conexão, mStarting está desabilitado.");
        }
        SecurePreferences prefs = mConfig.getPrefsPrivate();
        try {
            mConnection = new Connection(host, port);

            if (mConfig.getModoDebug() && !prefs.getBoolean(SettingsConstants.CONFIG_PROTEGER_KEY, false)) {
                mHandler.post(() ->
                        Toast.makeText(mContext, "Modo de depuração ativado", Toast.LENGTH_SHORT).show());
            }

            if (mConfig.getIsDisabledDelaySSH()) {
                mConnection.setTCPNoDelay(true);
            }

            addProxy(
                    prefs.getBoolean(Settings.CONFIG_PROTEGER_KEY, false),
                    prefs.getInt(Settings.TUNNELTYPE_KEY, Settings.bTUNNEL_TYPE_SSH_DIRECT),
                    (!prefs.getBoolean(Settings.PROXY_USAR_DEFAULT_PAYLOAD, true) ? mConfig.getPrivString(Settings.CUSTOM_PAYLOAD_KEY) : null),
                    mConfig.getPrivString(Settings.CUSTOM_SNI),
                    mConnection
            );

            mConnection.addConnectionMonitor(new Monitor());
            SkStatus.updateStateString(SkStatus.SSH_CONECTANDO, mContext.getString(R.string.state_connecting));
            SkStatus.logInfo(R.string.state_connecting);
            mConnection.connect(this, 10000, 20000);
            mConnected = true;
        } catch (Exception e) {
            Log.e("SSH", "Erro na conexão", e);

            String causeMessage = e.getCause() != null ? e.getCause().toString() : "";
            if (this.useProxy && causeMessage.contains("A troca de chaves não foi concluída")) {
                SkStatus.logError("Proxy: Connection Lost");
                SkStatus.logError("<strong><font color=\"red\">ERRO: NÃO FOI POSSÍVEL COMPLETAR A CONEXÃO</strong>");
                SkStatus.logInfo("<strong>-----------------</strong>");
                SkStatus.logError("<strong><font color=\"red\">Ative o modo avião, reinicie o telefone</strong>");
                SkStatus.logInfo("<strong>-----------------</strong>");
                SkStatus.logError("<strong><font color=\"red\">Contate o dono do servidor p/ mais informações</strong>");
                mHandler.post(() ->
                        Toast.makeText(mContext, "ERRO - NÃO FOI POSSÍVEL COMPLETAR A CONEXÃO", Toast.LENGTH_SHORT).show());
            } else {
                mHandler.post(() ->
                        Toast.makeText(mContext, "OCORREU UM ERRO (CONEXÃO PERDIDA)", Toast.LENGTH_SHORT).show());
            }
            throw new Exception(e);
        }
    }

    /**
     * Autenticação
     */

    private static final String AUTH_PUBLICKEY = "publickey";
    private static final String AUTH_PASSWORD = "password";

    protected void autenticar(String usuario, String senha, String keyPath) throws IOException {
        if (!mConnected) {
            throw new IOException();
        }

        SkStatus.updateStateString(SkStatus.SSH_AUTENTICANDO, mContext.getString(R.string.state_auth));

        try {
            if (mConnection.isAuthMethodAvailable(usuario,
                    AUTH_PASSWORD)) {

                //	SkStatus.logInfo("Authenticating with password");

                if (mConnection.authenticateWithPassword(usuario,
                        senha)) {
                    SkStatus.logInfo("<strong>" + mContext.getString(R.string.state_auth_success) + "</strong>");
                }
            }
        } catch (IllegalStateException e) {
            Log.e(TAG,
                    "Connection went away while we were trying to authenticate",
                    e);
        } catch (Exception e) {
            Log.e(TAG, "Problem during handleAuthentication()", e);
        }

        try {
            if (mConnection.isAuthMethodAvailable(usuario,
                    AUTH_PUBLICKEY) && keyPath != null && !keyPath.isEmpty()) {
                File f = new File(keyPath);
                if (f.exists()) {
                    if (senha.isEmpty()) senha = null;

                    SkStatus.logInfo("Authenticating with public key");

                    if (mConnection.authenticateWithPublicKey(usuario, f,
                            senha)) {
                        SkStatus.logInfo("<strong>" + mContext.getString(R.string.state_auth_success) + "</strong>");
                    }
                }
            }
        } catch (Exception e) {
            Log.d(TAG, "Host does not support 'Public key' authentication.");
        }

        if (!mConnection.isAuthenticationComplete()) {
            SkStatus.logInfo("Falha ao autenticar, nome de usuário ou senha expirados");
            stopAll();
            throw new IOException("Unable to authenticate with the data provided");
        }
    }

    @Override
    public String[] replyToChallenge(String name, String instruction,
                                     int numPrompts, String[] prompt, boolean[] echo) throws Exception {
        String[] responses = new String[numPrompts];
        for (int i = 0; i < numPrompts; i++) {
            // request response from user for each prompt
            if (prompt[i].toLowerCase().contains("password"))
                responses[i] = mConfig.getPrivString(Settings.SENHA_KEY);
        }
        return responses;
    }


    /**
     * ServerHostKeyVerifier
     * Fingerprint
     */

    @Override
    public boolean verifyServerHostKey(String hostname, int port,
                                       String serverHostKeyAlgorithm, byte[] serverHostKey) {

        String fingerPrint = KnownHosts.createHexFingerprint(
                serverHostKeyAlgorithm, serverHostKey);
        //int fingerPrintStatus = SSHConstants.FINGER_PRINT_CHANGED;

        SkStatus.logInfo("Finger Print:<br>" + fingerPrint);

        //Log.d(TAG, "Finger Print Type: " + "");

        return true;
    }

    /**
     * Proxy
     */

    private boolean useProxy = false;
    protected void addProxy(boolean isProteger, int mTunnelType, String mCustomPayload, String mCustomSNI, Connection conn) throws Exception {
        useProxy = false;

        if (mTunnelType != 0) {
            useProxy = true;

            switch (mTunnelType) {
                case Settings.bTUNNEL_TYPE_SSH_DIRECT:
                    String serverIPsString = this.mConfig.getPrivString(Settings.SERVIDOR_KEY);
                    String[] serverIPs = serverIPsString.split("#");

                    if (serverIPs.length == 0) {
                        SkStatus.logError(R.string.error_proxy_invalid);
                        throw new Exception(mContext.getString(R.string.error_proxy_invalid));
                    }

                    int serverPort;

                    try {
                        serverPort = Integer.parseInt(this.mConfig.getPrivString(Settings.SERVIDOR_PORTA_KEY));
                    } catch (NumberFormatException e) {
                        SkStatus.logError(R.string.error_proxy_invalid_port);
                        throw new Exception(mContext.getString(R.string.error_proxy_invalid_port));
                    }

                    int numberOfServers = serverIPs.length;
                    if (numberOfServers == 1) {
                        SkStatus.logInfo("<strong>SERVER: " + numberOfServers + "<strong>");
                    } else {
                        SkStatus.logInfo("<strong>SERVERS: " + numberOfServers + "<strong>");
                    }

                    if (this.currentServerIndex >= numberOfServers) {
                        this.currentServerIndex = 0;
                    }

                    String serverIP = serverIPs[this.currentServerIndex];
                    this.nextServerIP = serverIP;
                    this.currentServerIndex++;
                    if (numberOfServers > 1) {
                        SkStatus.logInfo("<strong>TESTANDO SERVER: " + currentServerIndex + "</strong>");
                    }

                    String directPayloadsString = this.mConfig.getPrivString(Settings.CUSTOM_PAYLOAD_KEY);
                    String[] directPayloads = directPayloadsString.split("#");
                    int numberOfDirectPayloads = directPayloads.length;
                    if (numberOfDirectPayloads == 1) {
                        SkStatus.logInfo("<strong>PAYLOAD: " + numberOfDirectPayloads + "<strong>");
                    } else {
                        SkStatus.logInfo("<strong>PAYLOADS: " + numberOfDirectPayloads + "<strong>");
                    }

                    if (this.currentDirectPayloadIndex >= numberOfDirectPayloads) {
                        this.currentDirectPayloadIndex = 0;
                    }

                    String directPayload = directPayloads[this.currentDirectPayloadIndex];
                    this.currentDirectPayloadIndex++;
                    if (numberOfDirectPayloads > 1) {
                        SkStatus.logInfo("<strong>TESTANDO PAYLOAD: " + currentDirectPayloadIndex + "</strong>");
                    }

                    ProxyData proxyData = new HttpProxyCustom(serverIP, serverPort, null, null, directPayload, false, this.mContext);

                    if (!isProteger) {
                        conn.setProxyData(proxyData);
                    }
                    break;

                case Settings.bTUNNEL_TYPE_SSH_PROXY:
                    // Tratamento de proxies
                    String proxyIPsString = this.mConfig.getPrivString(Settings.PROXY_IP_KEY);
                    String[] proxyIPs = proxyIPsString.split("#");

                    if (proxyIPs.length == 0) {
                        SkStatus.logError(R.string.error_proxy_invalid);
                        throw new Exception(mContext.getString(R.string.error_proxy_invalid));
                    }

                    int proxyPort;

                    try {
                        proxyPort = Integer.parseInt(this.mConfig.getPrivString(Settings.PROXY_PORTA_KEY));
                    } catch (NumberFormatException e) {
                        SkStatus.logError(R.string.error_proxy_invalid_port);
                        throw new Exception(mContext.getString(R.string.error_proxy_invalid_port));
                    }

                    int numberOfProxies = proxyIPs.length;
                    if (numberOfProxies == 1) {
                        SkStatus.logInfo("<strong>PROXY: " + numberOfProxies + "<strong>");
                    } else {
                        SkStatus.logInfo("<strong>PROXIES: " + numberOfProxies + "<strong>");
                    }

                    if (this.currentProxyIndex >= numberOfProxies) {
                        this.currentProxyIndex = 0;
                    }

                    String proxyServer = proxyIPs[this.currentProxyIndex];
                    this.nextProxyIP = proxyServer;
                    this.currentProxyIndex++;
                    if (numberOfProxies > 1) {
                        SkStatus.logInfo("<strong>TESTANDO PROXY: " + currentProxyIndex + "</strong>");
                    }

                    // Tratamento de payloads
                    String payloadsString = this.mConfig.getPrivString(Settings.CUSTOM_PAYLOAD_KEY);
                    String[] payloads = payloadsString.split("#");
                    int numberOfPayloads = payloads.length;
                    if (numberOfPayloads == 1) {
                        SkStatus.logInfo("<strong>PAYLOAD: " + numberOfPayloads + "<strong>");
                    } else {
                        SkStatus.logInfo("<strong>PAYLOADS: " + numberOfPayloads + "<strong>");
                    }

                    if (this.currentPayloadIndex >= numberOfPayloads) {
                        this.currentPayloadIndex = 0;
                    }

                    String customPayload = payloads[this.currentPayloadIndex];
                    this.currentPayloadIndex++;
                    if (numberOfPayloads > 1) {
                        SkStatus.logInfo("<strong>TESTANDO PAYLOAD: " + currentPayloadIndex + "</strong>");
                    }

                    HttpProxyCustom httpProxyCustom = new HttpProxyCustom(proxyServer, proxyPort, null, null, customPayload, false, this.mContext);

                    if (!isProteger) {
                        conn.setProxyData(httpProxyCustom);
                    }
                    break;

                case Settings.bTUNNEL_TYPE_SSH_SSLTUNNEL:
                    TLSSocketFactory.TLSv3 = mConfig.tls_version();

                    String sshServer = mConfig.getPrivString(Settings.SERVIDOR_KEY);
                    int sshPort = Integer.parseInt(mConfig.getPrivString(Settings.SERVIDOR_PORTA_KEY));

                    if (mCustomSNI != null && !mCustomSNI.isEmpty() && !isProteger) {
                        SkStatus.logInfo("PeerHost : ******");
                    }

                    ProxyData sslTypeData = new SSLTunnelProxy(sshServer, sshPort, mCustomSNI);
                    conn.setProxyData(sslTypeData);
                    break;

                case Settings.bTUNNEL_TYPE_PAY_SSL:
                    TLSSocketFactory.TLSv3 = this.mConfig.tls_version();

                    ///

                    String serverTlsIPsString = this.mConfig.getPrivString(Settings.SERVIDOR_KEY);
                    String[] serverTlsIPs = serverTlsIPsString.split("#");
                    if (serverTlsIPs.length == 0) {
                        SkStatus.logError(R.string.error_proxy_invalid);
                        throw new Exception(mContext.getString(R.string.error_proxy_invalid));
                    }

                    int numberOfServersTls = serverTlsIPs.length;
                    if (numberOfServersTls == 1) {
                        SkStatus.logInfo("<strong>SERVER: " + numberOfServersTls + "<strong>");
                    } else {
                        SkStatus.logInfo("<strong>SERVERS: " + numberOfServersTls + "<strong>");
                    }

                    if (this.currentServerTlsIndex >= numberOfServersTls) {
                        this.currentServerTlsIndex = 0;
                    }

                    String servidorKey = serverTlsIPs[this.currentServerTlsIndex];
                    this.currentServerTlsIndex++;
                    if (numberOfServersTls > 1) {
                        SkStatus.logInfo("<strong>TESTANDO SERVER: " + currentServerTlsIndex + "</strong>");
                    }

                    ///

                    int servidorPorta = Integer.parseInt(this.mConfig.getPrivString(SettingsConstants.SERVIDOR_PORTA_KEY));

                    ///

                    String snisString = this.mConfig.getPrivString(Settings.CUSTOM_SNI);
                    String[] snis = snisString.split("#");
                    int numberOfSNIS = snis.length;
                    if (numberOfSNIS == 1) {
                        SkStatus.logInfo("<strong>SNI: " + numberOfSNIS + "<strong>");
                    } else {
                        SkStatus.logInfo("<strong>SNIS: " + numberOfSNIS + "<strong>");
                    }

                    if (this.currentSNIIndex >= numberOfSNIS) {
                        this.currentSNIIndex = 0;
                    }

                    String customSNI = snis[this.currentSNIIndex];
                    this.nextTlsIP = customSNI;
                    this.currentSNIIndex++;
                    if (numberOfSNIS > 1) {
                        SkStatus.logInfo("<strong>TESTANDO SNI: " + currentSNIIndex + "</strong>");
                    }

                    ///

                    String PayloadsTlsString = this.mConfig.getPrivString(Settings.CUSTOM_PAYLOAD_KEY);
                    String[] PayloadsTls = PayloadsTlsString.split("#");
                    int numberOfPayloadsTls = PayloadsTls.length;
                    if (numberOfPayloadsTls == 1) {
                        SkStatus.logInfo("<strong>PAYLOAD: " + numberOfPayloadsTls + "<strong>");
                    } else {
                        SkStatus.logInfo("<strong>PAYLOADS: " + numberOfPayloadsTls + "<strong>");
                    }

                    if (this.currentTlsPayloadIndex >= numberOfPayloadsTls) {
                        this.currentTlsPayloadIndex = 0;
                    }

                    String customPayload2 = PayloadsTls[this.currentTlsPayloadIndex];
                    this.currentTlsPayloadIndex++;
                    if (numberOfPayloadsTls > 1) {
                        SkStatus.logInfo("<strong>TESTANDO PAYLOAD: " + currentTlsPayloadIndex + "</strong>");
                    }

                    ///

                    SSLProxy sslProxy = new SSLProxy(servidorKey, servidorPorta, customSNI, customPayload2, false, this.mContext);
                    conn.setProxyData(sslProxy);
                    break;

                default:
                    useProxy = false;
            }
        }
    }

    /**
     * Socks5 Forwarder
     */

    private DynamicPortForwarder dpf;

    private synchronized void startForwarderSocks(int localPort) throws IOException {
        if (!mConnected) {
            throw new IllegalStateException("SSH não está conectado.");
        }

        SkStatus.logInfo(String.format("SOCKS Forwarder na porta: %d", localPort));

        try {
            int nThreads = mConfig.getMaximoThreadsSocks();

            if (nThreads > 0) {
                dpf = mConnection.createDynamicPortForwarder(localPort, nThreads);
                SkStatus.logDebug("Forwarder SOCKS iniciado com " + nThreads + " threads.");
            } else {
                dpf = mConnection.createDynamicPortForwarder(localPort);
                SkStatus.logDebug("Forwarder SOCKS iniciado com configuração padrão de threads.");
            }
        } catch (Exception e) {
            String errorDetail = (e.getCause() != null) ? e.getCause().toString() : e.toString();
            SkStatus.logError("Erro ao iniciar SOCKS Forwarder: " + errorDetail);
            throw new IOException("Erro ao iniciar SOCKS Forwarder.", e);
        }
    }

    private synchronized void stopForwarderSocks() {
        if (dpf != null) {
            try {
                dpf.close();
                SkStatus.logDebug("Forwarder SOCKS encerrado com sucesso.");
            } catch (IOException e) {
                SkStatus.logError("Erro ao encerrar SOCKS Forwarder: " + e.getMessage());
            } finally {
                dpf = null;
            }
        }
    }

    /**
     * Connection Monitor
     */

    private static final int RECONNECT_MAX_ATTEMPTS = 5;
    private boolean mReconnecting = false;

    public class Monitor implements ConnectionMonitor {
        @Override
        public void connectionLost(Throwable reason) {
            if (mStarting || mStopping || mReconnecting) {
                return;
            }

            SkStatus.logError("<strong>" + mContext.getString(R.string.log_conection_lost) + "</strong>");

            if (reason != null) {
                String msg = reason.getMessage();
                if (msg.contains("There was a problem during connect") ||
                        msg.contains("Closed due to user request")) {
                    return;
                } else if (msg.contains("The connect timeout expired")) {
                    stopAll();
                    return;
                }
            } else {
                stopAll();
                return;
            }

            reconnectSSH();
        }

        @Override
        public void onReceiveInfo(int id, String msg) {
            if (id == SERVER_BANNER) {
                SkStatus.logInfo("<strong>" + mContext.getString(R.string.log_server_banner) + "</strong><br>" + msg);
            }
        }
    }

    public void reconnectSSH() {
        if (mStarting || mStopping || mReconnecting) {
            return;
        }

        mReconnecting = true;
        closeSSH();
        SkStatus.updateStateString(SkStatus.SSH_RECONECTANDO, "Reconnecting...");

        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            mReconnecting = false;
            Thread.currentThread().interrupt();
            return;
        }

        int attempts = 0;
        while (attempts < RECONNECT_MAX_ATTEMPTS && !mStopping) {
            if (TunnelUtils.isNetworkOnline(mContext)) {
                SkStatus.updateStateString(SkStatus.SSH_AGUARDANDO_REDE, "Waiting for network...");
                SkStatus.logInfo(R.string.state_nonetwork);
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            } else {
                mStarting = true;
                SkStatus.updateStateString(SkStatus.SSH_RECONECTANDO, "Reconnecting...");
                SkStatus.logInfo("<strong>" + mContext.getString(R.string.state_reconnecting) + "</strong>");

                try {
                    startClienteSSH();
                    mStarting = false;
                    mReconnecting = false;
                    return;
                } catch (Exception e) {
                    SkStatus.logInfo("<strong>" + mContext.getString(R.string.state_disconnected) + "</strong>");
                }
                mStarting = false;
                attempts++;

                try {
                    Thread.sleep(3000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        mReconnecting = false;
        stopAll();
    }

    /**
     * Debug Logger
     */

    private final BroadcastReceiver vpnTunnelBroadcastReceiver = new BroadcastReceiver() {
        @Override
        public synchronized void onReceive(Context context, Intent intent) {
            final String action = intent.getAction();
            if (TunnelVpnService.TUNNEL_VPN_START_BROADCAST.equals(action)) {
                boolean startSuccess = intent.getBooleanExtra(TunnelVpnService.TUNNEL_VPN_START_SUCCESS_EXTRA, true);
                if (!startSuccess) {
                    stopAll();
                }
            } else if (TunnelVpnService.TUNNEL_VPN_DISCONNECT_BROADCAST.equals(action)) {
                stopAll();
            }
        }
    };

    public void log(String className, String message) {
        SkStatus.logDebug(className + ": " + message);
    }

    protected void startTunnelVpnService() throws IOException {
        if (!this.mConnected) {
            throw new IOException("Não conectado.");
        }

        SkStatus.logInfo("Começando serviço de túnel");

        SecurePreferences prefsPrivate = this.mConfig.getPrefsPrivate();
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(TunnelVpnService.TUNNEL_VPN_DISCONNECT_BROADCAST);
        intentFilter.addAction(TunnelVpnService.TUNNEL_VPN_START_BROADCAST);

        // Registro do receiver de broadcast para VPN
        ContextCompat.registerReceiver(this.mContext, vpnTunnelBroadcastReceiver, intentFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED);

        String localPort = this.mConfig.getPrivString(SettingsConstants.PORTA_LOCAL_KEY);
        String localAddress = String.format("127.0.0.1:%s", localPort);
        boolean vpnDnsForward = this.mConfig.getVpnDnsForward();
        String vpnUdpResolver = this.mConfig.getVpnUdpForward() ? this.mConfig.getVpnUdpResolver() : null;
        String privString = this.mConfig.getPrivString(SettingsConstants.SERVIDOR_KEY);

        // Seleção dinâmica do IP de servidor ou proxy
        try {
            if (prefsPrivate.getInt(SettingsConstants.TUNNELTYPE_KEY, 1) == 2) {
                if (nextServerIP != null && !nextServerIP.isEmpty()) {
                    privString = nextServerIP;
                } else if (nextProxyIP != null && !nextProxyIP.isEmpty()) {
                    privString = nextProxyIP;
                } else if (nextTlsIP != null && !nextTlsIP.isEmpty()) {
                    privString = nextTlsIP;
                }
            }
        } catch (Exception e) {
            SkStatus.logError(R.string.error_proxy_invalid);
            throw new IOException(this.mContext.getString(R.string.error_proxy_invalid));
        }

        String hostAddress;
        try {
            // Tentando obter o endereço IP do servidor ou proxy
            hostAddress = TransportManager.createInetAddress(privString).getHostAddress();
        } catch (UnknownHostException e) {
            throw new IOException(this.mContext.getString(R.string.error_server_ip_invalid));
        }

        String[] serverAddresses = new String[] { hostAddress };

        // Configuração dos servidores DNS
        String[] dnsResolvers;
        if (vpnDnsForward) {
            String primaryDns = this.mConfig.getVpnDnsResolver();
            String secondaryDns = this.mConfig.getVpnDnsResolver2();
            dnsResolvers = secondaryDns.isEmpty()
                    ? new String[] { primaryDns }
                    : new String[] { primaryDns, secondaryDns };
        } else {
            List<String> networkDnsServers = VpnUtils.getNetworkDnsServer(this.mContext);
            dnsResolvers = new String[] { networkDnsServers.get(0) };
        }

        // Verifica se o serviço VPN já está rodando
        if (isServiceVpnRunning()) {
            Log.d(TAG, "Serviço já está em execução.");
            TunnelVpnManager tunnelManager = TunnelState.getTunnelState().getTunnelManager();
            if (tunnelManager != null) {
                tunnelManager.restartTunnel(localAddress);
            }
            return;
        }

        // Inicia o serviço VPN de túnel
        Intent intent = new Intent(this.mContext, TunnelVpnService.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        // Cálculo do parâmetro booleano extra para TunnelVpnSettings
        boolean extraFlag = (vpnDnsForward && vpnUdpResolver == null) || (!vpnDnsForward && vpnUdpResolver != null);

        // Configuração das preferências do serviço VPN
        TunnelVpnSettings settings = new TunnelVpnSettings(
                localAddress,
                vpnDnsForward,
                dnsResolvers,
                extraFlag,
                vpnUdpResolver,
                serverAddresses,
                this.mConfig.getIsFilterApps(),
                this.mConfig.getIsFilterBypassMode(),
                this.mConfig.getFilterApps(),
                this.mConfig.getIsTetheringSubnet()
        );
        intent.putExtra(TunnelVpnManager.VPN_SETTINGS, settings);

        // Verificação se o serviço foi iniciado corretamente
        if (this.mContext.startService(intent) == null) {
            SkStatus.logInfo("Falha ao iniciar serviço VPN de túnel");
            throw new IOException("Serviço VPN falhou ao iniciar");
        }

        // Atualiza o estado do gerenciador de túnel
        TunnelState.getTunnelState().setStartingTunnelManager();
    }

    public boolean isServiceVpnRunning() {
        TunnelState tunnelState = TunnelState.getTunnelState();
        return tunnelState.getStartingTunnelManager() || tunnelState.getTunnelManager() != null;
    }

    public synchronized void stopTunnelVpnService() {
        if (!isServiceVpnRunning()) {
            return;
        }
        TunnelVpnManager currentTunnelManager = TunnelState.getTunnelState().getTunnelManager();
        if (currentTunnelManager != null) {
            currentTunnelManager.signalStopService();
        }
        try {
            this.mContext.unregisterReceiver(vpnTunnelBroadcastReceiver);
        } catch (IllegalArgumentException e) {
            SkStatus.logDebug("Receiver não estava registrado: " + e.getMessage());
        }
    }
}