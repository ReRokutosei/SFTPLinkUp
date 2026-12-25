# Keep Apache MINA SSHD service/factory classes if minification is enabled later
-keep class org.apache.sshd.** { *; }
-keep class net.i2p.crypto.eddsa.** { *; }
-dontwarn org.apache.sshd.**
-dontwarn org.slf4j.**
