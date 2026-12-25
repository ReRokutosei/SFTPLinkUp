package linkup.tiny.dancer

import android.app.Application

class SftpLinkUpApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Apache MINA SSHD checks user.home in several defaults; point it to a writable app dir.
        System.setProperty("user.home", filesDir.absolutePath)
    }
}
