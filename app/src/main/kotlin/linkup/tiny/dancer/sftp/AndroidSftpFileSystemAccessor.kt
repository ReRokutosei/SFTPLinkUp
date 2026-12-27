package linkup.tiny.dancer.sftp

import org.apache.sshd.sftp.server.FileHandle
import org.apache.sshd.sftp.server.SftpFileSystemAccessor
import org.apache.sshd.sftp.server.SftpSubsystemProxy
import java.nio.channels.SeekableByteChannel
import java.nio.file.AccessDeniedException
import java.nio.file.CopyOption
import java.nio.file.LinkOption
import java.nio.file.OpenOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.AclEntry
import java.nio.file.attribute.FileAttribute
import java.nio.file.attribute.PosixFilePermission
import java.security.Principal

/**
 * SFTP filesystem accessor tailored for Android shared storage (/storage/emulated/0):
 * - Enforces read-only mode when enabled.
 * - Preserves modification/access times (utimes / mtime) with second precision.
 * - Ignores POSIX-only metadata updates (chmod, chown, acl) that fail on FUSE/sdcardfs.
 */
class AndroidSftpFileSystemAccessor(
    private val readOnly: Boolean,
) : SftpFileSystemAccessor {

    override fun openFile(
        subsystem: SftpSubsystemProxy,
        fileHandle: FileHandle,
        file: Path,
        handle: String,
        options: Set<OpenOption>,
        vararg attrs: FileAttribute<*>,
    ): SeekableByteChannel {
        if (options.any { it in WRITE_OPEN_OPTIONS }) {
            checkWritable(file)
        }
        val filteredAttrs = attrs.filterNot { it.name() in IGNORED_ATTRS }.toTypedArray()
        return super.openFile(subsystem, fileHandle, file, handle, options, *filteredAttrs)
    }

    override fun createDirectory(subsystem: SftpSubsystemProxy, path: Path) {
        checkWritable(path)
        super.createDirectory(subsystem, path)
    }

    override fun removeFile(subsystem: SftpSubsystemProxy, path: Path, isDirectory: Boolean) {
        checkWritable(path)
        super.removeFile(subsystem, path, isDirectory)
    }

    override fun renameFile(
        subsystem: SftpSubsystemProxy,
        oldPath: Path,
        newPath: Path,
        opts: Collection<CopyOption>,
    ) {
        checkWritable(newPath)
        super.renameFile(subsystem, oldPath, newPath, opts)
    }

    override fun copyFile(
        subsystem: SftpSubsystemProxy,
        src: Path,
        dst: Path,
        opts: Collection<CopyOption>,
    ) {
        checkWritable(dst)
        super.copyFile(subsystem, src, dst, opts)
    }

    override fun createLink(
        subsystem: SftpSubsystemProxy,
        link: Path,
        existing: Path,
        symLink: Boolean,
    ) {
        checkWritable(link)
        try {
            super.createLink(subsystem, link, existing, symLink)
        } catch (_: UnsupportedOperationException) {
            throw AccessDeniedException(link.toString(), null, "Links are not supported on shared storage")
        }
    }

    override fun setFileAttribute(
        subsystem: SftpSubsystemProxy,
        file: Path,
        view: String,
        attribute: String,
        value: Any?,
        vararg options: LinkOption,
    ) {
        checkWritable(file)
        if ("$view:$attribute" in IGNORED_ATTRS || attribute in IGNORED_ATTRS) {
            return
        }
        super.setFileAttribute(subsystem, file, view, attribute, value, *options)
    }

    override fun setFilePermissions(
        subsystem: SftpSubsystemProxy,
        file: Path,
        perms: Set<PosixFilePermission>?,
        vararg options: LinkOption,
    ) {
        checkWritable(file)
        // POSIX permission updates are ignored on Android shared storage (FUSE/sdcardfs).
    }

    override fun setFileOwner(
        subsystem: SftpSubsystemProxy,
        file: Path,
        owner: Principal?,
        vararg options: LinkOption,
    ) {
        checkWritable(file)
        // Owner updates are ignored on Android shared storage (FUSE/sdcardfs).
    }

    override fun setGroupOwner(
        subsystem: SftpSubsystemProxy,
        file: Path,
        group: Principal?,
        vararg options: LinkOption,
    ) {
        checkWritable(file)
        // Group updates are ignored on Android shared storage (FUSE/sdcardfs).
    }

    override fun setFileAccessControl(
        subsystem: SftpSubsystemProxy,
        file: Path,
        acl: List<AclEntry>?,
        vararg options: LinkOption,
    ) {
        checkWritable(file)
        // ACL updates are ignored on Android shared storage (FUSE/sdcardfs).
    }

    override fun applyExtensionFileAttributes(
        subsystem: SftpSubsystemProxy,
        file: Path,
        extensions: Map<String, ByteArray>?,
        vararg options: LinkOption,
    ) {
        checkWritable(file)
        // Extension attribute updates are ignored on Android shared storage (FUSE/sdcardfs).
    }

    private fun checkWritable(path: Path) {
        if (readOnly) {
            throw AccessDeniedException(path.toString(), null, "Server is in read-only mode")
        }
    }

    companion object {
        private val WRITE_OPEN_OPTIONS = setOf(
            StandardOpenOption.WRITE,
            StandardOpenOption.CREATE,
            StandardOpenOption.CREATE_NEW,
            StandardOpenOption.TRUNCATE_EXISTING,
            StandardOpenOption.APPEND,
            StandardOpenOption.DELETE_ON_CLOSE,
        )

        private val IGNORED_ATTRS = setOf(
            "posix:permissions",
            "permissions",
            "posix:owner",
            "owner",
            "posix:group",
            "group",
            "unix:permissions",
            "unix:owner",
            "unix:group",
            "unix:uid",
            "unix:gid",
            "unix:mode",
            "acl",
            "acl:acl",
        )
    }
}
