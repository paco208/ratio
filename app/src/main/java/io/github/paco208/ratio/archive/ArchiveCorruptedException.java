package io.github.paco208.ratio.archive;

import java.io.IOException;

/**
 * The archive file exists but cannot be read: it is empty, not valid JSON, misses required
 * fields or was written by a newer version of Ratio. The file is left untouched so that the
 * user can restore a backup.
 */
public class ArchiveCorruptedException extends IOException {

    public ArchiveCorruptedException(String message) {
        super(message);
    }

    public ArchiveCorruptedException(String message, Throwable cause) {
        super(message, cause);
    }
}
