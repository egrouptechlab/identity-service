package com.stride.identity.platform.notification;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.io.IOException;
import java.util.UUID;

/** Local development outbox; files must be treated as one-time credentials and removed after use. */
@Component
@Profile({"dev", "local", "test"})
public class LocalCredentialDelivery implements CredentialDelivery {
    private final Path directory = Path.of(System.getProperty("java.io.tmpdir"), "stride-onboarding-credential-outbox");

    @Override
    public void deliver(String email, String username, String initialPassword) {
        try {
            Files.createDirectories(directory);
            Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwx------"));
            Path target = directory.resolve(UUID.randomUUID() + ".txt");
            Files.writeString(target, "To: " + email + "\nUsername: " + username + "\nInitial password: " + initialPassword +
                    "\nChange this password at first sign-in.\n", StandardOpenOption.CREATE_NEW);
            Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("rw-------"));
        } catch (IOException e) {
            throw new IllegalStateException("Could not write local credential delivery", e);
        }
    }
}
