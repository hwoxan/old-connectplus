package com.ultrasshservice.tunnel;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;

import androidx.collection.ArrayMap;

import com.ultrasshservice.logger.SkStatus;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TunnelUtils {
    public static Map<String, CharSequence> BBCODES_LIST;

    public static String formatCustomPayload(String hostname, String app_host, String app_host_proxy, int port, String payload) {
        BBCODES_LIST = new ArrayMap<>();

        BBCODES_LIST.put("[method]", "CONNECT");
        BBCODES_LIST.put("[app_host]", app_host);
        BBCODES_LIST.put("[app_host_proxy]", app_host_proxy);
        BBCODES_LIST.put("[host]", hostname);
        BBCODES_LIST.put("[port]", Integer.toString(port));
        BBCODES_LIST.put("[host_port]", String.format("%s:%d", hostname, port));
        BBCODES_LIST.put("[protocol]", "HTTP/1.0");
        BBCODES_LIST.put("[ssh]", String.format("%s:%d", hostname, port));

        BBCODES_LIST.put("[crlf]", "\r\n");
        BBCODES_LIST.put("[cr]", "\r");
        BBCODES_LIST.put("[lf]", "\n");
        BBCODES_LIST.put("[lfcr]", "\n\r");

        // para corrigir bugs
        BBCODES_LIST.put("\\n", "\n");
        BBCODES_LIST.put("\\r", "\r");

        String ua = System.getProperty("http.agent");
        BBCODES_LIST.put("[ua]", ua == null ? "Mozilla/5.0 (Windows NT 6.3; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/44.0.2403.130 Safari/537.36" : ua);

        if (!payload.isEmpty()) {
            for (String key : BBCODES_LIST.keySet()) {
                key = key.toLowerCase();
                payload = payload.replace(key, BBCODES_LIST.get(key));
            }

            payload = parseRandom(parseRotate(payload));

            SkStatus.logDebug("Payload: " + payload.replace("\n", "\\n").replace("\r", "\\r"));
        }

        return payload;
    }

    public static boolean injectSplitPayload(String requestPayload, OutputStream out) throws IOException {
        if (!requestPayload.contains("[delay_split]")) {
            return injectSimpleSplit(requestPayload, out);
        }
        String[] split = requestPayload.split(Pattern.quote("[delay_split]"));
        for (int n = 0; n < split.length; n++) {
            String str = split[n];
            if (!injectSimpleSplit(str, out)) {
                try {
                    out.write(str.getBytes(StandardCharsets.ISO_8859_1));
                } catch (UnsupportedEncodingException e) {
                    out.write(str.getBytes());
                }
                out.flush();
            }
            try {
                if (n != split.length - 1) {
                    Thread.sleep(1000L);
                }
            } catch (InterruptedException e2) {
                throw new RuntimeException(e2);
            }
        }
        return true;
    }

    private static boolean injectSimpleSplit(String requestPayload, OutputStream out) throws IOException {
        if (requestPayload.contains("[split]")) {
            String[] split2 = requestPayload.split(Pattern.quote("[split]"));
            for (String s : split2) {
                try {
                    out.write(s.getBytes(StandardCharsets.ISO_8859_1));
                } catch (UnsupportedEncodingException e) {
                    out.write(s.getBytes());
                }
                out.flush();
            }
            return true;
        }
        return false;
    }

    /**
     * Rotate
     */

    private static final Map<Integer, Integer> lastRotateList = new ArrayMap<>();
    private static String lastPayload = "";

    public static String parseRotate(String payload) {
        Matcher match = Pattern.compile("\\[rotate=(.*?)\\]")
                .matcher(payload);

        if (!lastPayload.equals(payload)) {
            restartRotateAndRandom();
            lastPayload = payload;
        }

        int i = 0;
        while (match.find()) {
            String group = match.group(1);

            String[] split = group.split(";");
            if (split.length == 0) continue;

            int split_key;
            if (lastRotateList.containsKey(i)) {
                split_key = lastRotateList.get(i) + 1;
                if (split_key >= split.length) {
                    split_key = 0;
                }
            } else {
                split_key = 0;
            }

            String host = split[split_key];

            payload = payload.replace(match.group(0), host);

            lastRotateList.put(i, split_key);

            i++;
        }

        return payload;
    }

    /**
     * Random
     */

    public static String parseRandom(String payload) {
        Matcher match = Pattern.compile("\\[random=(.*?)\\]")
                .matcher(payload);

        while (match.find()) {
            String group = match.group(1);

            String[] split = group.split(";");
            if (split.length == 0) continue;

            Random r = new Random();
            int split_key = r.nextInt(split.length);

            if (split_key >= split.length || split_key < 0) {
                split_key = 0;
            }

            String host = split[split_key];

            payload = payload.replace(match.group(0), host);

        }

        return payload;
    }

    public static void restartRotateAndRandom() {
        lastRotateList.clear();
        //lastRandomHostsList.clear();
    }


    public static boolean isNetworkOnline(Context context) {
        ConnectivityManager manager = (ConnectivityManager) context
                .getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo networkInfo = manager.getActiveNetworkInfo();

        return (networkInfo == null || !networkInfo.isConnectedOrConnecting());
    }

    public static String getLocalIpAddress() {
        try {
            for (Enumeration<NetworkInterface> en = NetworkInterface
                    .getNetworkInterfaces(); en.hasMoreElements(); ) {
                NetworkInterface intf = en.nextElement();
                for (Enumeration<InetAddress> enumIpAddr = intf
                        .getInetAddresses(); enumIpAddr.hasMoreElements(); ) {
                    InetAddress inetAddress = enumIpAddr.nextElement();
                    if (!inetAddress.isLoopbackAddress() && inetAddress instanceof Inet4Address) {

                        return inetAddress.getHostAddress();
                    }
                }
            }
        } catch (SocketException ex) {
            return "ERROR Obtaining IP";
        }
        return "No IP Available";
    }

    public static boolean isActiveVpn(Context mContext) {
        ConnectivityManager cm = (ConnectivityManager) mContext.getSystemService(Context.CONNECTIVITY_SERVICE);

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            Network network = cm.getActiveNetwork();
            NetworkCapabilities capabilities = cm.getNetworkCapabilities(network);

            return (capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN));
        } else {
            NetworkInfo info = cm.getNetworkInfo(ConnectivityManager.TYPE_VPN);

            return (info != null && info.isConnectedOrConnecting());
        }
    }
}
