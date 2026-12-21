package io.github.paco208.ratio.archive;

import java.nio.file.Path;
import java.util.Objects;

/** Layout of Ratio's files inside the app's private folder. */
public final class ArchivePaths {

    private final Path root;

    public ArchivePaths(Path root) {
        this.root = Objects.requireNonNull(root, "root");
    }

    public Path root() {
        return root;
    }

    public Path archiveFile() {
        return root.resolve("arhiv.json");
    }

    /** Unchanged copies of imported statements, named by their SHA-256. */
    public Path statementsDir() {
        return root.resolve("izpiski");
    }

    public Path backupsDir() {
        return root.resolve("varnostne_kopije");
    }

    public Path reportsDir() {
        return root.resolve("porocila");
    }

    public Path errorLog() {
        return root.resolve("napake.log");
    }
}
