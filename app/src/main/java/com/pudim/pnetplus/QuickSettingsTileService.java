package com.pudim.pnetplus;

import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

import androidx.annotation.RequiresApi;

import com.ultrasshservice.logger.SkStatus;
import com.ultrasshservice.tunnel.TunnelManagerHelper;

@RequiresApi(api = Build.VERSION_CODES.O)
public class QuickSettingsTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        toggleTunnel();
    }

    private void toggleTunnel() {
        try {
            if (SkStatus.isTunnelActive()) {
                TunnelManagerHelper.stopSocksHttp(this);
                showToast("APP PARADO");
            } else {
                TunnelManagerHelper.startSocksHttp(this);
                showToast("APP INICIADO");
            }
            updateTileState();
        } catch (Exception e) {
            showToast("Erro ao alterar estado do túnel");
        }
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile != null) {
            if (SkStatus.isTunnelActive()) {
                tile.setState(Tile.STATE_ACTIVE);
                tile.setLabel("PARAR");
                tile.setIcon(Icon.createWithResource(this, R.drawable.ic_cloud_black_24dp));
            } else {
                tile.setState(Tile.STATE_INACTIVE);
                tile.setLabel("INICIAR");
                tile.setIcon(Icon.createWithResource(this, R.drawable.ic_cloud_off_black_24dp));
            }
            tile.updateTile();
        }
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onTileRemoved() {
        super.onTileRemoved();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        updateTileState();
    }
}
