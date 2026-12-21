-optimizationpasses 25
-allowaccessmodification

# Glide (removido GlideModule, pois foi descontinuado desde a v4)
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}
-keep class com.bumptech.glide.load.data.ParcelFileDescriptorRewinder$InternalRewinder {
    *** rewind();
}

# I2P EdDSA
-keep class net.i2p.crypto.eddsa.EdDSAEngine {
    *;
}

# Trilead SSH (reduzindo duplicação de regras)
-keep class com.trilead.ssh2.** { *; }
-keepclassmembers class com.trilead.ssh2.** {
    public static <fields>;
    public *;
}

# Ultrassh VPN
-keep class com.ultrasshservice.tunnel.vpn.** { *; }
-keepclassmembers class com.ultrasshservice.tunnel.vpn.** {
    public static <fields>;
    public *;
}

-keep,allowobfuscation class com.ultrasshservice.tunnel.TunnelManagerThread

# Suppress warnings (mantidos, pois podem ainda ser úteis)
-dontwarn com.android.org.conscrypt.SSLParametersImpl
-dontwarn org.apache.harmony.xnet.provider.jsse.SSLParametersImpl
-dontwarn sun.security.x509.X509Key