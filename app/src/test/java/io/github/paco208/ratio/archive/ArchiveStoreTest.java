package io.github.paco208.ratio.archive;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import io.github.paco208.ratio.model.Archive;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ArchiveStoreTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private ArchivePaths paths;
    private MutableClock clock;
    private BackupManager backups;
    private ArchiveStore store;

    @Before
    public void setUp() throws IOException {
        paths = new ArchivePaths(tmp.newFolder("files").toPath());
        clock = new MutableClock(LocalDateTime.of(2026, 12, 14, 10, 30, 0));
        backups = new BackupManager(paths.backupsDir(), clock, BackupManager.DEFAULT_MAX_BACKUPS);
        store = new ArchiveStore(paths.archiveFile(), backups);
    }

    @Test
    public void missingFileGivesEmptyArchive() throws IOException {
        Archive archive = store.load();

        assertEquals(Archive.CURRENT_FORMAT_VERSION, archive.getFormatVersion());
        assertTrue(archive.getTrades().isEmpty());
        assertFalse(Files.exists(paths.archiveFile()));
    }

    @Test
    public void writeAndReadGiveSameArchive() throws IOException {
        Archive original = TestData.sampleArchive();

        store.save(original);
        Archive loaded = store.load();

        assertEquals(original, loaded);
        assertEquals("0.123456789012345678", loaded.getTrades().get(1).getQuantity().toPlainString());
        assertEquals("180.00", loaded.getTrades().get(0).getPrice().toPlainString());
    }

    @Test
    public void jsonUsesIsoDatesAndPlainNumbers() throws IOException {
        store.save(TestData.sampleArchive());

        String json = new String(Files.readAllBytes(paths.archiveFile()), StandardCharsets.UTF_8);
        assertTrue(json.contains("\"formatVersion\": 1"));
        assertTrue(json.contains("\"dateTime\": \"2024-01-15T15:30:12\""));
        assertTrue(json.contains("\"quantity\": 0.123456789012345678"));
        assertTrue(json.contains("čšž"));
    }

    @Test
    public void firstSaveMakesNoBackup() throws IOException {
        store.save(TestData.sampleArchive());

        assertTrue(backups.list().isEmpty());
    }

    @Test
    public void everySaveBacksUpPreviousArchive() throws IOException {
        store.save(Archive.empty());
        byte[] first = Files.readAllBytes(paths.archiveFile());
        clock.advance(Duration.ofMinutes(1));

        store.save(TestData.sampleArchive());

        List<Path> list = backups.list();
        assertEquals(1, list.size());
        assertEquals("arhiv_2026-12-14_103100.json", list.get(0).getFileName().toString());
        assertArrayEquals(first, Files.readAllBytes(list.get(0)));
    }

    @Test
    public void saveLeavesNoTemporaryFile() throws IOException {
        store.save(TestData.sampleArchive());
        store.save(TestData.sampleArchive());

        assertFalse(Files.exists(paths.root().resolve("arhiv.json" + AtomicFiles.TEMP_SUFFIX)));
    }

    @Test
    public void restoreFromBackup() throws IOException {
        Archive original = TestData.sampleArchive();
        store.save(original);
        clock.advance(Duration.ofSeconds(5));
        store.save(Archive.empty());
        Path backup = backups.list().get(0);

        Archive restored = store.restore(backup);

        assertEquals(original, restored);
        assertEquals(original, store.load());
    }

    @Test
    public void restoreBacksUpCurrentArchiveFirst() throws IOException {
        store.save(TestData.sampleArchive());
        clock.advance(Duration.ofSeconds(5));
        store.save(Archive.empty());
        Path backup = backups.list().get(0);
        clock.advance(Duration.ofSeconds(5));

        store.restore(backup);

        List<Path> list = backups.list();
        assertEquals(2, list.size());
        assertEquals(Archive.empty(), readBackup(list.get(0)));
    }

    @Test
    public void restoreFromCorruptBackupChangesNothing() throws IOException {
        store.save(TestData.sampleArchive());
        byte[] before = Files.readAllBytes(paths.archiveFile());
        Path badBackup = paths.backupsDir().resolve("arhiv_2026-01-01_000000.json");
        Files.createDirectories(paths.backupsDir());
        Files.write(badBackup, "{ broken".getBytes(StandardCharsets.UTF_8));

        try {
            store.restore(badBackup);
            fail("Expected ArchiveCorruptedException");
        } catch (ArchiveCorruptedException expected) {
            // ok
        }
        assertArrayEquals(before, Files.readAllBytes(paths.archiveFile()));
        assertEquals(1, backups.list().size());
    }

    @Test
    public void emptyFileIsReportedAndLeftAlone() throws IOException {
        assertCorruptAndUntouched("");
    }

    @Test
    public void whitespaceOnlyFileIsReported() throws IOException {
        assertCorruptAndUntouched("   \n");
    }

    @Test
    public void invalidJsonIsReported() throws IOException {
        assertCorruptAndUntouched("{ \"formatVersion\": 1, \"trades\": [ { \"ibTradeId\": ");
    }

    @Test
    public void wrongTypeIsReported() throws IOException {
        assertCorruptAndUntouched("[1, 2, 3]");
    }

    @Test
    public void badDateIsReported() throws IOException {
        assertCorruptAndUntouched("{ \"formatVersion\": 1, \"statements\": [ { \"sha256\": \"ab\","
                + " \"importedAt\": \"14.12.2026\" } ] }");
    }

    @Test
    public void badNumberIsReported() throws IOException {
        assertCorruptAndUntouched("{ \"formatVersion\": 1, \"trades\": [ { \"ibTradeId\": \"1\","
                + " \"dateTime\": \"2024-01-15T15:30:12\", \"conid\": \"1\", \"quantity\": \"deset\","
                + " \"price\": 1, \"commission\": 0, \"currency\": \"USD\", \"fxRateToEur\": 1 } ] }");
    }

    @Test
    public void tradeWithMissingFieldIsReported() throws IOException {
        assertCorruptAndUntouched("{ \"formatVersion\": 1, \"trades\": [ { \"ibTradeId\": \"1\" } ] }");
    }

    @Test
    public void missingVersionIsReported() throws IOException {
        assertCorruptAndUntouched("{ \"trades\": [] }");
    }

    @Test
    public void newerVersionIsReported() throws IOException {
        assertCorruptAndUntouched("{ \"formatVersion\": 2 }");
    }

    @Test
    public void missingListsReadAsEmpty() throws IOException {
        Files.write(paths.archiveFile(), "{ \"formatVersion\": 1 }".getBytes(StandardCharsets.UTF_8));

        Archive archive = store.load();

        assertTrue(archive.getTrades().isEmpty());
        assertTrue(archive.getCashTransactions().isEmpty());
        assertTrue(archive.getInstruments().isEmpty());
        assertTrue(archive.getStatements().isEmpty());
    }

    private void assertCorruptAndUntouched(String content) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        Files.write(paths.archiveFile(), bytes);
        try {
            store.load();
            fail("Expected ArchiveCorruptedException");
        } catch (ArchiveCorruptedException expected) {
            // ok
        }
        assertArrayEquals(bytes, Files.readAllBytes(paths.archiveFile()));
        assertTrue(backups.list().isEmpty());
    }

    private Archive readBackup(Path backup) throws IOException {
        return new ArchiveStore(backup, new BackupManager(tmp.newFolder().toPath(), clock, 0)).load();
    }
}
