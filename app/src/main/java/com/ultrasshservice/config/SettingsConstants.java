package com.ultrasshservice.config;

public interface SettingsConstants {

    // Geral
    String USER_HWID = "userorhwid";
    String APP_HOST = "app_host";
    String APP_HOST_PROXY = "app_host_proxy";
    String AUTO_CLEAR_LOGS_KEY = "autoClearLogs";
    String MODO_DEBUG_KEY = "modeDebug";
    String MODO_NOTURNO_KEY = "modeNight";
    String IDIOMA_KEY = "idioma";
    String TETHERING_SUBNET = "tetherSubnet";
    String WAKELOCK_KEY = "wakelock";
    String DISABLE_DELAY_KEY = "disableDelaySSH";
    String MAXIMO_THREADS_KEY = "numberMaxThreadSocks";

    String TLS_VERSION = "tls_version";

    String FILTER_APPS = "filterApps";
    String FILTER_BYPASS_MODE = "filterBypassMode";
    String FILTER_APPS_LIST = "filterAppsList";

    String PROXY_IP_KEY = "proxyRemoto";
    String PROXY_PORTA_KEY = "proxyRemotoPorta";
    String CUSTOM_PAYLOAD_KEY = "proxyPayload";
    String PROXY_USAR_DEFAULT_PAYLOAD = "usarDefaultPayload";

    String CONFIG_PROTEGER_KEY = "protegerConfig";

    // Vpn
    String
            urlcheckuser = "urlcheckuser",
            DNSFORWARD_KEY = "dnsForward",
            DNSRESOLVER_KEY1 = "dnsResolver1",
            DNSRESOLVER_KEY2 = "dnsResolver2",
            UDPFORWARD_KEY = "udpForward",
            BYPASS_KEY = "bypassKey",
            UDPRESOLVER_KEY = "udpResolver";

    // SSH
    String
            SERVIDOR_KEY = "sshServer";
    String SERVIDOR_PORTA_KEY = "sshPort";
    String USUARIO_KEY = "sshUser";
    String SENHA_KEY = "sshPass";
    String KEYPATH_KEY = "keyPath";
    String PORTA_LOCAL_KEY = "sshPortaLocal";
    String CUSTOM_SNI = "customSNI";
    // Tunnel Type
    String TUNNELTYPE_KEY = "tunnelType";
    String DNSRESOLVER_KEY = "dnsResolver";


    int
            bTUNNEL_TYPE_SSH_DIRECT = 1,
            bTUNNEL_TYPE_SSH_PROXY = 2,
            bTUNNEL_TYPE_SSH_SSLTUNNEL = 3,
            bTUNNEL_TYPE_PAY_SSL = 4;
}
