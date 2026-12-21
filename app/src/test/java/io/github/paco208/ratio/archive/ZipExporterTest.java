package io.github.paco208.ratio.archive;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ZipExporterTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void zipContainsAllFilesWithRelativePaths() throws IOException {
        ArchivePaths paths = new ArchivePaths(tmp.newFolder("files").toPath());
        write(paths.archiveFile(), "{}");
        write(paths.statementsDir().resolve("abc123"), "<xml/>");
        write(paths.backupsDir().resolve("arhiv_2026-12-14_103000.json"), "{ }");
        write(paths.reportsDir().resolve("porocilo_2024.csv"), "a;b");
        write(paths.errorLog(), "napaka čšž");
        Files.createDirectories(paths.root().resolve("prazna_mapa"));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int count = ZipExporter.export(paths.root(), out);

        Map<String, String> entries = unzip(out.toByteArray());
        assertEquals(5, count);
        assertEquals(5, entries.size());
        assertEquals("{}", entries.get("arhiv.json"));
        assertEquals("<xml/>", entries.get("izpiski/abc123"));
        assertEquals("{ }", entries.get("varnostne_kopije/arhiv_2026-12-14_103000.json"));
        assertEquals("a;b", entries.get("porocila/porocilo_2024.csv"));
        assertEquals("napaka čšž", entries.get("napake.log"));
    }

    @Test
    public void temporaryFilesAreLeftOut() throws IOException {
        Path root = tmp.newFolder("files").toPath();
        write(root.resolve("arhiv.json"), "{}");
        write(root.resolve("arhiv.json" + AtomicFiles.TEMP_SUFFIX), "half");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ZipExporter.export(root, out);

        Map<String, String> entries = unzip(out.toByteArray());
        assertEquals(1, entries.size());
        assertTrue(entries.containsKey("arhiv.json"));
    }

    @Test
    public void emptyFolderGivesValidEmptyZip() throws IOException {
        Path root = tmp.newFolder("files").toPath();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int count = ZipExporter.export(root, out);

        assertEquals(0, count);
        assertTrue(unzip(out.toByteArray()).isEmpty());
    }

    private static Map<String, String> unzip(byte[] zip) throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                ByteArrayOutputStream content = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) > 0) {
                    content.write(buffer, 0, n);
                }
                entries.put(entry.getName(), new String(content.toByteArray(), StandardCharsets.UTF_8));
            }
        }
        return entries;
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }
}
