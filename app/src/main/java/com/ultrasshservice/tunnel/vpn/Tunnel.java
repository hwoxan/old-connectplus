package com.ultrasshservice.tunnel.vpn;

import android.content.Context;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import androidx.annotation.RequiresApi;

import com.ultrasshservice.MainService;
import com.ultrasshservice.logger.SkStatus;

import java.io.IOException;
import java.util.Collection;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@RequiresApi(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
public class Tunnel {
    private static Tunnel mTunnel;
    private final HostService mHostService;
    private Pdnsd mPdnsd;
    private VpnUtils.PrivateAddress mPrivateAddress;
    private Tun2Socks mTun2Socks;
    private final int mMtu = TunnelConstants.VPN_INTERFACE_MTU;
    private final AtomicReference<ParcelFileDescriptor> mTunFd = new AtomicReference<>();
    private final AtomicBoolean mRoutingThroughTunnel = new AtomicBoolean(false);
    private final NetworkSpace mRoutes = new NetworkSpace();

    public interface HostService {
        String getAppName();

        Context getContext();

        Object newVpnServiceBuilder();

        void onDiagnosticMessage(String str);

        void onTunnelConnected();

        void onVpnEstablished();
    }

    public static synchronized Tunnel newTunnel(HostService hostService) {
        Tunnel tunnel;
        synchronized (Tunnel.class) {
            Tunnel tunnel2 = mTunnel;
            if (tunnel2 != null) {
                tunnel2.stop();
            }
            tunnel = new Tunnel(hostService);
            mTunnel = tunnel;
        }
        return tunnel;
    }

    private Tunnel(HostService hostService) {
        this.mHostService = hostService;
    }

    public Object clone() throws CloneNotSupportedException {
        throw new CloneNotSupportedException();
    }

    public synchronized boolean startRouting(TunnelVpnSettings settings) throws java.lang.Exception {
        return startVpn(settings.mDnsForward, settings.mDnsResolver, settings.mExcludeIps,
                settings.mEnableFilterApps, settings.mFilterBypassMode, settings.mFilterApps, settings.mTetheringSubnet);
    }

    public synchronized boolean startTunneling(String str, String[] strArr, boolean z, String str2, boolean z2) throws Exception {
        return routeThroughTunnel(str, strArr, z, str2, z2);
    }

    public synchronized void stopTunneling() {
        stopRoutingThroughTunnel();
    }

    public synchronized void stop() {
        stopVpn();
    }

    private boolean startVpn(boolean forwardDns, String[] dnsResolver, String[] excludeIps,
                             boolean enabledFilter, boolean filterBypassMode, String[] filterApps, boolean enableTethering) throws java.lang.Exception {
        StringBuilder routeMessage = new StringBuilder("Routes: ");
        //StringBuilder routeExcludeMessage = new StringBuilder("Routes Excluded: ");

        mPrivateAddress = VpnUtils.selectPrivateAddress();

        // routes list
        for (String ip : excludeIps) {
            mRoutes.addIP(new CIDRIP(ip, 32), false);
        }

        Locale previousLocale = Locale.getDefault();

        final String errorMessage = "startVpn failed";
        try {
            // Workaround for https://code.google.com/p/android/issues/detail?id=61096
            Locale.setDefault(new Locale("en"));

            ParcelFileDescriptor tunFd = null;

            // inicia VpnBuilder
            VpnService.Builder builder =
                    ((VpnService.Builder) mHostService.newVpnServiceBuilder())
                            .addAddress(mPrivateAddress.mIpAddress, mPrivateAddress.mPrefixLength);

            mRoutes.addIP(new CIDRIP("0.0.0.0", 0), true);
            mRoutes.addIP(new CIDRIP("10.0.0.0", 8), false);
            mRoutes.addIP(new CIDRIP(mPrivateAddress.mSubnet, mPrivateAddress.mPrefixLength), false);

            // ainda pra testar, subnet routing pesquisar "allow lan"
            if (enableTethering) {
                // USB tethering 192.168.42.x
                // Wi-Fi tethering 192.168.43.x
                mRoutes.addIP(new CIDRIP("192.168.42.0", 23), false);
                // Bluetooth tethering 192.168.44.x
                mRoutes.addIP(new CIDRIP("192.168.44.0", 24), false);
                // Wi-Fi direct 192.168.49.x
                mRoutes.addIP(new CIDRIP("192.168.49.0", 24), false);
            }

            // Add Dns
            for (String dns : dnsResolver) {
                try {
                    builder.addDnsServer(dns);
                    mRoutes.addIP(new CIDRIP(dns, 32), forwardDns);
                } catch (IllegalArgumentException iae) {
                    mHostService.onDiagnosticMessage(String.format("Error adding dns %s, %s", dns, iae.getLocalizedMessage()));
                }
            }

            // set MTU
            builder.setMtu(mMtu);

            // add routes
            Collection<NetworkSpace.IpAddress> include_routes = mRoutes.getNetworks(true);
            for (NetworkSpace.IpAddress ip : include_routes) {
                routeMessage.append(String.format("%s/%d", ip.getIPv4Address(), ip.networkMask));
                routeMessage.append(", ");
            }
            routeMessage.deleteCharAt(routeMessage.lastIndexOf(", "));

            mHostService.onDiagnosticMessage(routeMessage.toString());

            // loop routes
            NetworkSpace.IpAddress multicastRange = new NetworkSpace.IpAddress(new CIDRIP("224.0.0.0", 3), true);

            for (NetworkSpace.IpAddress route : mRoutes.getPositiveIPList()) {
                try {
                    if (multicastRange.containsNet(route))
                        SkStatus.logDebug("VPN: Ignoring multicast route: " + route);
                    else
                        builder.addRoute(route.getIPv4Address(), route.networkMask);
                } catch (IllegalArgumentException ia) {
                    //mHostService.onDiagnosticMessage("Route rejeitada: " + route + " " + ia.getLocalizedMessage());
                }
            }

            if (enabledFilter) {
                for (String app_pacote : filterApps) {
                    try {
                        if (filterBypassMode) {
                            builder.addDisallowedApplication(app_pacote);
                            mHostService.onDiagnosticMessage(String.format("App Filter: VPN disabled for \"%s\"", app_pacote));
                        } else {
                            builder.addAllowedApplication(app_pacote);
                            mHostService.onDiagnosticMessage(String.format("App Filter: VPN enabled for \"%s\"", app_pacote));
                        }
                    } catch (PackageManager.NameNotFoundException e) {
                        mHostService.onDiagnosticMessage("Application \"" + app_pacote + "\" not found. App filter will not work, check settings.");
                    }
                }
            }

            // TunFd
            tunFd = builder
                    .setSession(mHostService.getAppName())
                    .setConfigureIntent(MainService.getGraphPendingIntent(mHostService.getContext()))
                    .establish();

            if (tunFd == null) {
                // As per http://developer.android.com/reference/android/net/VpnService.Builder.html#establish%28%29,
                // this application is no longer prepared or was revoked.
                return false;
            }

            mTunFd.set(tunFd);
            mRoutingThroughTunnel.set(false);
            mHostService.onVpnEstablished();

            mRoutes.clear();

        } catch (IllegalArgumentException | SecurityException | IllegalStateException e) {
            throw new Exception(errorMessage, e);
        } finally {
            // Restore the original locale.
            Locale.setDefault(previousLocale);
        }

        return true;
    }

    private boolean routeThroughTunnel(String str, String[] strArr, boolean z, String str2, boolean z2) {
        ParcelFileDescriptor parcelFileDescriptor;
        if (this.mRoutingThroughTunnel.compareAndSet(false, true) && (parcelFileDescriptor = this.mTunFd.get()) != null) {
            String str3 = null;
            if (z) {
                int findAvailablePort = VpnUtils.findAvailablePort(8091, 10);
                str3 = String.format("%s:%d", this.mPrivateAddress.mIpAddress, Integer.valueOf(findAvailablePort));
                Pdnsd pdnsd = new Pdnsd(this.mHostService.getContext(), strArr, 53, this.mPrivateAddress.mIpAddress, findAvailablePort);
                this.mPdnsd = pdnsd;
                pdnsd.setOnPdnsdListener(new Pdnsd.OnPdnsdListener() {
                    @Override
                    public void onStart() {
                        Tunnel.this.mHostService.onDiagnosticMessage("pdnsd started");
                    }

                    @Override
                    public void onStop() {
                        Tunnel.this.mHostService.onDiagnosticMessage("pdnsd stopped");
                        Tunnel.this.stop();
                    }
                });
                this.mPdnsd.start();
            }
            Tun2Socks tun2Socks = new Tun2Socks(this.mHostService.getContext(), parcelFileDescriptor, this.mMtu, this.mPrivateAddress.mRouter, "255.255.255.0", str, str2, str3, z2);
            this.mTun2Socks = tun2Socks;
            tun2Socks.setOnTun2SocksListener(new Tun2Socks.OnTun2SocksListener() {
                @Override
                public void onStart() {
                    Tunnel.this.mHostService.onDiagnosticMessage("tunnel core started");
                }

                @Override
                public void onStop() {
                    Tunnel.this.mHostService.onDiagnosticMessage("tunnel core stopped");
                    Tunnel.this.stop();
                }
            });
            this.mTun2Socks.start();
            this.mHostService.onTunnelConnected();
            this.mHostService.onDiagnosticMessage("routing through tunnel");
            return true;
        }
        return false;
    }

    private void stopRoutingThroughTunnel() {
        Tun2Socks tun2Socks = this.mTun2Socks;
        if (tun2Socks != null && tun2Socks.isAlive()) {
            this.mTun2Socks.interrupt();
        }
        this.mTun2Socks = null;
        Pdnsd pdnsd = this.mPdnsd;
        if (pdnsd != null && pdnsd.isAlive()) {
            this.mPdnsd.interrupt();
        }
        this.mPdnsd = null;
    }

    private void stopVpn() {
        stopRoutingThroughTunnel();
        ParcelFileDescriptor andSet = this.mTunFd.getAndSet(null);
        if (andSet != null) {
            try {
                this.mHostService.onDiagnosticMessage("VPN service stopped");
                andSet.close();
            } catch (IOException unused) {
                throw new RuntimeException(unused);
            }
        }
    }
}