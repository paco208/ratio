package io.github.paco208.ratio.archive;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Packs the whole Ratio folder (archive, statements, backups, reports, log) into one ZIP. */
public final class ZipExporter {

    private ZipExporter() {
    }

    /**
     * Writes every regular file under {@code root} to {@code out} as a ZIP, with paths relative
     * to {@code root}. Temporary files of unfinished writes are left out. The stream is finished
     * but not closed.
     *
     * @return number of files written
     */
    public static int export(Path root, OutputStream out) throws IOException {
        List<Path> files = new ArrayList<>();
        if (Files.isDirectory(root)) {
            try (Stream<Path> walk = Files.walk(root)) {
                files = walk.filter(Files::isRegularFile)
                        .filter(p -> !p.getFileName().toString().endsWith(AtomicFiles.TEMP_SUFFIX))
                        .sorted()
                        .collect(Collectors.toList());
            }
        }
        ZipOutputStream zip = new ZipOutputStream(out);
        for (Path file : files) {
            ZipEntry entry = new ZipEntry(entryName(root.relativize(file)));
            entry.setTime(Files.getLastModifiedTime(file).toMillis());
            zip.putNextEntry(entry);
            Files.copy(file, zip);
            zip.closeEntry();
        }
        zip.finish();
        zip.flush();
        return files.size();
    }

    private static String entryName(Path relative) {
        List<String> parts = new ArrayList<>();
        for (Path part : relative) {
            parts.add(part.toString());
        }
        return String.join("/", parts);
    }
}
