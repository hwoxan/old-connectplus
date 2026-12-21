package net.sourceforge.jsocks;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.UnknownHostException;

/**
 * Abstract class Proxy, base for classes Socks4Proxy and Socks5Proxy. Defines
 * methods for specifying default proxy, to be used by all classes of this
 * package.
 */

public abstract class Proxy {

    // Data members
    // protected InetRange directHosts = new InetRange();

    public static final int SOCKS_SUCCESS = 0;
    public static final int SOCKS_FAILURE = 1;

    public static final int SOCKS_HOST_UNREACHABLE = 4;
    public static final int SOCKS_CONNECTION_REFUSED = 5;

    public static final int SOCKS_TTL_EXPIRE = 6;

    public static final int SOCKS_CMD_NOT_SUPPORTED = 7;

    public static final int SOCKS_ADDR_NOT_SUPPORTED = 8;

    public static final int SOCKS_NO_PROXY = 1 << 16;

    public static final int SOCKS_PROXY_NO_CONNECT = 2 << 16;

    public static final int SOCKS_PROXY_IO_ERROR = 3 << 16;

    public static final int SOCKS_AUTH_NOT_SUPPORTED = 4 << 16;

    // Public instance methods
    // ========================

    public static final int SOCKS_AUTH_FAILURE = 5 << 16;

    public static final int SOCKS_JUST_ERROR = 6 << 16;

    public static final int SOCKS_DIRECT_FAILED = 7 << 16;

    // Public Static(Class) Methods
    // ==============================

    public static final int SOCKS_METHOD_NOTSUPPORTED = 8 << 16;

    public static final int SOCKS_CMD_CONNECT = 0x1;

    static final int SOCKS_CMD_BIND = 0x2;

    static final int SOCKS_CMD_UDP_ASSOCIATE = 0x3;

    // Protected Methods
    // =================

    protected InetAddress proxyIP;

    protected String proxyHost = null;

    protected int proxyPort;

    protected Socket proxySocket = null;

    protected InputStream in;

    protected OutputStream out;

    protected int version;

    protected Proxy chainProxy = null;

    // Protected static/class variables
    protected static Proxy defaultProxy = null;

    Proxy(InetAddress proxyIP, int proxyPort) {
        this.proxyIP = proxyIP;
        this.proxyPort = proxyPort;
    }

    Proxy(Proxy chainProxy, InetAddress proxyIP, int proxyPort) {
        this.chainProxy = chainProxy;
        this.proxyIP = proxyIP;
        this.proxyPort = proxyPort;
    }

    // Private methods
    // ===============

    // Constants

    // Constructors
    // ====================
    Proxy(String proxyHost, int proxyPort) throws UnknownHostException {
        this.proxyHost = proxyHost;
        this.proxyIP = InetAddress.getByName(proxyHost);
        this.proxyPort = proxyPort;
    }

    protected ProxyMessage accept() throws IOException {
        ProxyMessage msg;
        try {
            msg = formMessage(in);
        } catch (InterruptedIOException iioe) {
            throw iioe;
        } catch (IOException io_ex) {
            endSession();
            throw new SocksException(SOCKS_PROXY_IO_ERROR,
                    "While Trying accept:" + io_ex);
        }
        return msg;
    }

    protected ProxyMessage connect(InetAddress ip, int port)
            throws SocksException {
        try {
            startSession();
            ProxyMessage request = formMessage(SOCKS_CMD_CONNECT, ip, port);
            return exchange(request);
        } catch (SocksException se) {
            endSession();
            throw se;
        }
    }

    protected ProxyMessage connect(String host, int port)
            throws UnknownHostException, SocksException {
        try {
            startSession();
            ProxyMessage request = formMessage(host, port);
            return exchange(request);
        } catch (SocksException se) {
            endSession();
            throw se;
        }
    }

    protected abstract Proxy copy();

    protected void endSession() {
        try {
            if (proxySocket != null)
                proxySocket.close();
            proxySocket = null;
        } catch (IOException io_ex) {
            throw new RuntimeException(io_ex);
        }
    }

    /**
     * Sends the request reads reply and returns it throws exception if
     * something wrong with IO or the reply code is not zero
     */
    protected ProxyMessage exchange(ProxyMessage request) throws SocksException {
        ProxyMessage reply;
        try {
            request.write(out);
            reply = formMessage(in);
        } catch (SocksException s_ex) {
            throw s_ex;
        } catch (IOException ioe) {
            throw (new SocksException(SOCKS_PROXY_IO_ERROR, "" + ioe));
        }
        return reply;
    }

    protected abstract ProxyMessage formMessage(InputStream in)
            throws IOException;

    protected abstract ProxyMessage formMessage(int cmd, InetAddress ip,
                                                int port);

    protected abstract ProxyMessage formMessage(String host, int port)
            throws UnknownHostException;

    /**
     * Get the port on which proxy server is running.
     *
     * @return Proxy port.
     */
    public int getPort() {
        return proxyPort;
    }

    protected void startSession() throws SocksException {
        try {
            proxySocket = new Socket(proxyIP, proxyPort);
            in = proxySocket.getInputStream();
            out = proxySocket.getOutputStream();
        } catch (SocksException se) {
            throw se;
        } catch (IOException io_ex) {
            throw new SocksException(SOCKS_PROXY_IO_ERROR, "" + io_ex);
        }
    }

    /**
     * Get string representation of this proxy.
     *
     * @returns string in the form:proxyHost:proxyPort \t Version versionNumber
     */
    @Override
    public String toString() {
        return (proxyIP.getHostName() + ":" + proxyPort + "\tVersion " + version);
    }

    protected ProxyMessage udpAssociate(InetAddress ip, int port)
            throws SocksException {
        try {
            startSession();
            ProxyMessage request = formMessage(SOCKS_CMD_UDP_ASSOCIATE, ip,
                    port);
            if (request != null)
                return exchange(request);
        } catch (SocksException se) {
            endSession();
            throw se;
        }
        // Only get here if request was null
        endSession();
        throw new SocksException(SOCKS_METHOD_NOTSUPPORTED,
                "This version of proxy does not support UDP associate, use version 5");
    }

}
