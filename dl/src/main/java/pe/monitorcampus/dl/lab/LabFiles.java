package pe.monitorcampus.dl.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

import static pe.monitorcampus.dl.lab.SyntheticLaboratory.Issue;

final class LabFiles {
    private LabFiles() {}

    static Path file(Path path) throws IOException {
        return checked(path, false);
    }

    static Path directory(Path path) throws IOException {
        return checked(path, true);
    }

    private static Path checked(Path path, boolean directory) throws IOException {
        if (path == null || path.toString().isBlank() || !path.getFileSystem().equals(Path.of(".").getFileSystem())) {
            throw new Experiment.OpenFailure(Issue.INVALID_CONFIGURATION);
        }
        var attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (directory ? !attributes.isDirectory() : !attributes.isRegularFile()) {
            throw new Experiment.OpenFailure(Issue.INVALID_RESOURCE);
        }
        return path.toRealPath();
    }
}
