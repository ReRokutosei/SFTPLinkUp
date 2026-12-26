# Enable R8 shrinking without obfuscating symbol names
-dontobfuscate

# Keep Apache MINA SSHD service/factory classes and EdDSA provider
-keep class org.apache.sshd.** { *; }
-keep class net.i2p.crypto.eddsa.** { *; }
-dontwarn org.apache.sshd.**
-dontwarn org.slf4j.**
# Optional JDK class referenced only as a fallback instanceof check inside eddsa
-dontwarn sun.security.x509.X509Key
