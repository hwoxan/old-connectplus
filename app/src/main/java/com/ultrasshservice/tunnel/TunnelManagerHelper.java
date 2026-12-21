package com.ultrasshservice.tunnel;

import static android.os.Build.VERSION_CODES.O;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.RequiresApi;

import com.ultrasshservice.MainService;

@RequiresApi(api = O)
public class TunnelManagerHelper {

    public static void startSocksHttp(Context context) {
        Intent startVPN = new Intent(context, MainService.class);
        TunnelUtils.restartRotateAndRandom();
        context.startForegroundService(startVPN);
    }

    public static void stopSocksHttp(Context context) {
        Intent stopTunnel = new Intent(MainService.TUNNEL_SSH_STOP_SERVICE);
        stopTunnel.setPackage(context.getPackageName()); // restringe ao próprio app
        context.sendBroadcast(stopTunnel);
    }
}