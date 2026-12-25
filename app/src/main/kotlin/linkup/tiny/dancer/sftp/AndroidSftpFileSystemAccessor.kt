package linkup.tiny.dancer.sftp

import org.apache.sshd.sftp.server.SftpFileSystemAccessor
import org.apache.sshd.sftp.server.SftpSubsystemProxy
import java.io.IOException
import java.nio.channels.SeekableByteChannel
import java.nio.file.AccessDeniedException
import java.nio.file.CopyOption
import java.nio.file.LinkOption
import java.nio.file.OpenOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.FileAttribute
import java.nio.file.attribute.FileTime

/**
 * SFTP filesystem accessor tailored for Android shared storage (/storage/emulated/0):
 * - Enforces read-only mode when enabled.
 * - Preserves modification/access times (utimes / mtime) with second precision.
 * - Gracefully ignores POSIX-only metadata updates (chmod, chown, acl) that fail
 *   on Android FUSE/sdcardfs mounts.
 */
class AndroidSftpFileSystemAccessor(
    private val readOnly: Boolean,
) : SftpFileSystemAccessor {

    override fun openFile(
        subsystem: SftpSubsystemProxy,
        fileHandle: org.apache.sshd.sftp.server.FileHandle,
        file: Path,
        handle: String,
        options: Set<OpenOption>,
        vararg attrs: FileAttribute<*>,
    ): SeekableByteChannel {
        if (readOnly && options.any { it in WRITE_OPEN_OPTIONS }) {
            throw AccessDeniedException(file.toString(), null, "Server is in read-only mode")
        }
        // Strip POSIX file-permission attributes before opening on Android shared storage.
        val filteredAttrs = attrs.filterNot { it.name() in IGNORED_ATTRS }.toTypedArray()
        return try {
            super.openFile(subsystem, fileHandle, file, handle, options, *filteredAttrs)
        } catch (_: UnsupportedOperationException) {
            super.openFile(subsystem, fileHandle, file, handle, options)
        }
    }

    override fun createDirectory(
        subsystem: SftpSubsystemProxy,
        path: Path,
    ) {
        if (readOnly) {
            throw AccessDeniedException(path.toString(), null, "Server is in read-only mode")
        }
        super.createDirectory(subsystem, path)
    }

    override fun removeFile(
        subsystem: SftpSubsystemProxy,
        path: Path,
        isDirectory: Boolean,
    ) {
        if (readOnly) {
            throw AccessDeniedException(path.toString(), null, "Server is in read-only mode")
        }
        super.removeFile(subsystem, path, isDirectory)
    }

    override fun renameFile(
        subsystem: SftpSubsystemProxy,
        oldPath: Path,
        newPath: Path,
        opts: Collection<CopyOption>,
    ) {
        if (readOnly) {
            throw AccessDeniedException(newPath.toString(), null, "Server is in read-only mode")
        }
        super.renameFile(subsystem, oldPath, newPath, opts)
    }

    override fun createLink(
        subsystem: SftpSubsystemProxy,
        link: Path,
        existing: Path,
        symLink: Boolean,
    ) {
        if (readOnly) {
            throw AccessDeniedException(link.toString(), null, "Server is in read-only mode")
        }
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
        if (readOnly) {
            throw AccessDeniedException(file.toString(), null, "Server is in read-only mode")
        }
        val fullName = "$view:$attribute"
        if (fullName in IGNORED_ATTRS || attribute in IGNORED_ATTRS) {
            return
        }
        try {
            super.setFileAttribute(subsystem, file, view, attribute, value, *options)
        } catch (e: UnsupportedOperationException) {
            if (attribute !in IGNORED_FALLBACK_ATTRS) {
                throw e
            }
        } catch (e: IOException) {
            // FUSE/sdcardfs may reject chown/chmod with EPERM; keep mtime/atime failures visible.
            if (value !is FileTime) {
                return
            }
            throw e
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

        private val IGNORED_FALLBACK_ATTRS = setOf(
            "permissions",
            "owner",
            "group",
            "uid",
            "gid",
            "mode",
        )
    }
}
