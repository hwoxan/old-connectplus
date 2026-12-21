package com.ultrasshservice.tunnel;

import android.content.Context;

import com.pudim.pnetplus.R;
import com.ultrasshservice.config.Settings;
import com.ultrasshservice.config.SettingsConstants;
import com.ultrasshservice.logger.SkStatus;
import com.trilead.ssh2.ProxyData;
import com.trilead.ssh2.crypto.Base64;
import com.trilead.ssh2.transport.ClientServerHello;
import com.trilead.ssh2.transport.TransportManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class HttpProxyCustom implements ProxyData {
    private final Settings mConfig;
    private final Context mContext;
    private boolean modoDropbear;
    private final String proxyHost;
    private final String proxyPass;
    private final int proxyPort;
    private final String proxyUser;
    private final String requestPayload;
    private Socket sock;

    public HttpProxyCustom(String proxyHost, int proxyPort, String proxyUser, String proxyPass, String requestPayload, boolean modoDropbear, Context context) {
        this.modoDropbear = false;
        if (proxyHost == null) {
            throw new IllegalArgumentException("proxyHost must be non-null");
        }
        if (proxyPort < 0) {
            throw new IllegalArgumentException("proxyPort must be non-negative");
        }
        this.proxyHost = proxyHost;
        this.proxyPort = proxyPort;
        this.proxyUser = proxyUser;
        this.proxyPass = proxyPass;
        this.requestPayload = requestPayload;
        this.modoDropbear = modoDropbear;
        this.mContext = context;
        this.mConfig = new Settings(context);
    }

    @Override
    public Socket openConnection(String hostname, int port, int connectTimeout, int readTimeout) throws IOException {
        String httpReponseFirstLine;
        this.sock = new Socket();
        InetAddress addr = TransportManager.createInetAddress(this.proxyHost);
        this.sock.connect(new InetSocketAddress(addr, this.proxyPort), connectTimeout);
        this.sock.setSoTimeout(readTimeout);
        //SkStatus.logInfo(R.string.state_proxy_running);
        String requestPayload = getRequestPayload(hostname, port);
        if (TunnelUtils.isActiveVpn(this.mContext)) {
            SkStatus.logInfo("<strong>" + this.mContext.getString(R.string.error_vpn_sniffer_detected) + "</strong>");
            throw new IOException("error detected");
        }
        //SkStatus.logInfo(R.string.state_proxy_inject);
        OutputStream out = this.sock.getOutputStream();
        if (!TunnelUtils.injectSplitPayload(requestPayload, out)) {
            try {
                out.write(requestPayload.getBytes(StandardCharsets.ISO_8859_1));
            } catch (UnsupportedEncodingException e) {
                out.write(requestPayload.getBytes());
            }
            out.flush();
        }
        if (this.modoDropbear) {
            return this.sock;
        }
        byte[] buffer = new byte[1024];
        InputStream in = this.sock.getInputStream();
        int len = ClientServerHello.readLineRN(in, buffer);
        httpReponseFirstLine = new String(buffer, 0, len, StandardCharsets.ISO_8859_1);
        int status = Integer.parseInt(httpReponseFirstLine.substring(9, 12));
        if (status == 200) {
            SkStatus.logInfo("<strong>" + httpReponseFirstLine + "</strong>");
        } else {
            SkStatus.logInfo("<strong>" + httpReponseFirstLine + "</strong>");
        }
        String httpReponseAll = httpReponseFirstLine;
        while (true) {
            int len2 = ClientServerHello.readLineRN(in, buffer);
            if (len2 == 0) {
                break;
            }
            String httpReponseAll2 = httpReponseAll + "\n";
            httpReponseAll = httpReponseAll2 + new String(buffer, 0, len2, StandardCharsets.ISO_8859_1);
        }
        if (!httpReponseAll.isEmpty()) {
            SkStatus.logDebug(httpReponseAll);
        }
        if (!httpReponseFirstLine.startsWith("HTTP/")) {
            throw new IOException("The proxy did not send back a valid HTTP response.");
        }
        if (httpReponseFirstLine.length() >= 14 && httpReponseFirstLine.charAt(8) == ' ' && httpReponseFirstLine.charAt(12) == ' ') {
            try {
                int errorCode = Integer.parseInt(httpReponseFirstLine.substring(9, 12));
                if (errorCode < 0 || errorCode > 999) {
                    throw new IOException("The proxy did not send back a valid HTTP response.");
                }
                if (errorCode != 200) {
                    //SkStatus.logInfo("<strong>Proxy: Auto Replace Header</strong>");
                    SkStatus.logInfo("<b>HTTP/1.1 200 Connection established</b>");
                    return this.sock;
                }
                return this.sock;
            } catch (NumberFormatException e4) {
                throw new IOException("The proxy did not send back a valid HTTP response.");
            }
        }
        throw new IOException("The proxy did not send back a valid HTTP response.");
    }

    private String getRequestPayload(String hostname, int port) {
        char[] encoded;
        String payload = this.requestPayload;
        String app_host = this.mConfig.getPrivString(SettingsConstants.APP_HOST);
        String app_host_proxy = this.mConfig.getPrivString(SettingsConstants.APP_HOST_PROXY);
        if (payload != null) {
            return TunnelUtils.formatCustomPayload(hostname, app_host, app_host_proxy, port, payload);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("CONNECT ");
        sb.append(hostname);
        sb.append(':');
        sb.append(port);
        sb.append(" HTTP/1.0\r\n");
        if (this.proxyUser != null && this.proxyPass != null) {
            String credentials = this.proxyUser + ":" + this.proxyPass;
            encoded = Base64.encode(credentials.getBytes(StandardCharsets.ISO_8859_1));
            sb.append("Proxy-Authorization: Basic ");
            sb.append(encoded);
            sb.append("\r\n");
        }
        sb.append("\r\n");
        return sb.toString();
    }

    @Override
    public void close() {
        Socket socket = this.sock;
        if (socket == null) {
            return;
        }
        try {
            socket.close();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}