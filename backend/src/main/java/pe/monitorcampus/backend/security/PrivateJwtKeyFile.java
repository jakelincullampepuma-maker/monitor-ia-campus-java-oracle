package pe.monitorcampus.backend.security;

import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

/** Read-only mounted secret file, outside the protected repository. Never generates, copies or changes keys/ACLs. */
public final class PrivateJwtKeyFile implements ExternalJwtKeySource {
    private final Path repository;
    private final Path file;
    public PrivateJwtKeyFile(Path repository, Path file) {
        if (repository == null || file == null || !repository.isAbsolute() || !file.isAbsolute())
            throw new AcademicAuthConfigurationException();
        this.repository = repository.normalize(); this.file = file.normalize();
    }
    @Override public InputStream open() {
        try {
            if (file.startsWith(repository) || Files.isSymbolicLink(file)) throw new AcademicAuthConfigurationException();
            Path realRepository = repository.toRealPath();
            Path real = file.toRealPath();
            if (real.startsWith(realRepository) || !Files.isRegularFile(real,LinkOption.NOFOLLOW_LINKS))
                throw new AcademicAuthConfigurationException();
            requirePrivatePermissions(real);
            return Channels.newInputStream(Files.newByteChannel(real,Set.of(StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)));
        } catch (Exception unavailable) { throw new AcademicAuthConfigurationException(); }
    }
    private static void requirePrivatePermissions(Path file) throws Exception {
        var posix = Files.getFileAttributeView(file,PosixFileAttributeView.class,LinkOption.NOFOLLOW_LINKS);
        if (posix != null) {
            var permissions = posix.readAttributes().permissions();
            if (!permissions.contains(PosixFilePermission.OWNER_READ)
                || permissions.stream().anyMatch(permission -> !permission.name().startsWith("OWNER_")))
                throw new AcademicAuthConfigurationException();
            return;
        }
        var acl = Files.getFileAttributeView(file,AclFileAttributeView.class,LinkOption.NOFOLLOW_LINKS);
        if (acl == null) throw new AcademicAuthConfigurationException();
        var entries = acl.getAcl();
        var owner = aclOwner(acl);
        if (entries.isEmpty() || entries.stream().noneMatch(entry -> entry.type() == AclEntryType.ALLOW
            && entry.principal().equals(owner) && entry.permissions().contains(java.nio.file.attribute.AclEntryPermission.READ_DATA))
            || entries.stream().anyMatch(entry -> entry.type() == AclEntryType.ALLOW && !entry.principal().equals(owner)))
            throw new AcademicAuthConfigurationException();
    }
    private static java.nio.file.attribute.UserPrincipal aclOwner(AclFileAttributeView view) {
        try { return view.getOwner(); }
        catch (java.io.IOException invalid) { throw new AcademicAuthConfigurationException(); }
    }
    @Override public String toString() { return "PrivateJwtKeyFile[redacted]"; }
}
