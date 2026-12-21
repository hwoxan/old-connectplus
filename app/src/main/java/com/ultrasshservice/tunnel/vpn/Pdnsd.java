package com.ultrasshservice.tunnel.vpn;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import androidx.annotation.RequiresApi;

import com.pudim.pnetplus.R;
import com.ultrasshservice.logger.SkStatus;
import com.ultrasshservice.util.CustomNativeLoader;
import com.ultrasshservice.util.FileUtils;
import com.ultrasshservice.util.StreamGobbler;

import java.io.File;
import java.io.IOException;

@RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
public class Pdnsd extends Thread {
    private final static String TAG = "PdnsdThread";
    private final static String PDNSD_SERVER = "server {\n label= \"%1$s\";\n ip = %2$s;\n port = %3$d;\n uptest = none;\n }\n";
    private final static String PDNSD_BIN = "libpdnsd";

    private OnPdnsdListener mListener;

    public interface OnPdnsdListener {
        void onStart();

        void onStop();
    }

    private Process mProcess;
    private File filePdnsd;

    private final Context mContext;
    private final String[] mDnsHosts;
    private final int mDnsPort;
    private final String mPdnsdHost;
    private final int mPdnsdPort;

    public Pdnsd(Context context, String[] dnsHosts, int dnsPort, String pdnsdHost, int pdnsdPort) {
        mContext = context;

        mDnsHosts = dnsHosts;
        mDnsPort = dnsPort;
        mPdnsdHost = pdnsdHost;
        mPdnsdPort = pdnsdPort;
    }

    @Override
    public void run() {

        if (mListener != null) {
            mListener.onStart();
        }

        try {

            //File filePdnsd = CustomNativeLoader.loadExecutableBinary(mContext, "libpdnsd.so");
            filePdnsd = CustomNativeLoader.loadNativeBinary(mContext, PDNSD_BIN, new File(mContext.getFilesDir(), PDNSD_BIN));

            if (filePdnsd == null) {
                throw new IOException("Bin Pdnsd não encontrada");
            }

            File fileConf = makePdnsdConf(mContext.getFilesDir(), mDnsHosts, mDnsPort, mPdnsdHost, mPdnsdPort);

            String cmdString = filePdnsd.getCanonicalPath() + " -v9 -c " + fileConf;

            mProcess = Runtime.getRuntime().exec(cmdString);

            StreamGobbler.OnLineListener onLineListener = log -> SkStatus.logDebug("Pdnsd: " + log);

            StreamGobbler stdoutGobbler = new StreamGobbler(mProcess.getInputStream(), onLineListener);
            StreamGobbler stderrGobbler = new StreamGobbler(mProcess.getErrorStream(), onLineListener);

            stdoutGobbler.start();
            stderrGobbler.start();

            mProcess.waitFor();

        } catch (IOException e) {
            SkStatus.logException("Pdnsd Error", e);
        } catch (Exception e) {
            SkStatus.logDebug("Pdnsd Error: " + e);
        }

        mProcess = null;
        if (mListener != null) {
            mListener.onStop();
        }

    }

    @Override
    public synchronized void interrupt() {
        super.interrupt();

        if (mProcess != null)
            mProcess.destroy();

        try {
            if (filePdnsd != null)
                VpnUtils.killProcess(filePdnsd);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        mProcess = null;
        filePdnsd = null;
    }

    private File makePdnsdConf(File fileDir, String[] dnsHosts, int dnsPort, String pdnsdHost, int pdnsdPort) throws IOException {
        String content = FileUtils.readFromRaw(mContext, R.raw.pdnsd_local);

        // dns servers
        StringBuilder server_dns = new StringBuilder();
        for (int i = 0; i < dnsHosts.length; i++) {
            String dnsHost = dnsHosts[i];
            server_dns.append(String.format(PDNSD_SERVER, "server" + (i + 1), dnsHost, dnsPort));
            //server_dns.append(String.format(PDNSD_SERVER_TEST, "server" + Integer.toString(i+1), "127.0.0.1", 8865));
        }

        String conf = String.format(content, server_dns, fileDir.getCanonicalPath(), pdnsdHost, pdnsdPort);

        Log.d(TAG, "pdnsd conf:" + conf);

        File f = new File(fileDir, "pdnsd.conf");
        if (f.exists()) {
            f.delete();
        }
        FileUtils.saveTextFile(f, conf);

        File cache = new File(fileDir, "pdnsd.cache");
        if (!cache.exists()) {
            try {
                cache.createNewFile();
            } catch (Exception e) {
            }
        }

        return f;
    }

    public void setOnPdnsdListener(OnPdnsdListener listener) {
        this.mListener = listener;
    }
}
