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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BackupManagerTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private Path archive;
    private Path backupsDir;
    private MutableClock clock;

    @Before
    public void setUp() throws IOException {
        Path root = tmp.newFolder("files").toPath();
        archive = root.resolve("arhiv.json");
        backupsDir = root.resolve("varnostne_kopije");
        clock = new MutableClock(LocalDateTime.of(2026, 12, 14, 10, 30, 0));
    }

    @Test
    public void backupNameContainsDateAndTime() throws IOException {
        write(archive, "a");
        BackupManager manager = new BackupManager(backupsDir, clock, 30);

        Path backup = manager.backup(archive);

        assertEquals("arhiv_2026-12-14_103000.json", backup.getFileName().toString());
        assertEquals("a", read(backup));
        assertEquals(LocalDateTime.of(2026, 12, 14, 10, 30, 0), BackupManager.backupTime(backup));
    }

    @Test
    public void twoBackupsInSameSecondGetDifferentNames() throws IOException {
        BackupManager manager = new BackupManager(backupsDir, clock, 30);
        write(archive, "first");
        manager.backup(archive);
        write(archive, "second");
        manager.backup(archive);
        for (int i = 3; i <= 10; i++) {
            write(archive, "v" + i);
            manager.backup(archive);
        }

        List<Path> list = manager.list();

        assertEquals(10, list.size());
        assertEquals("arhiv_2026-12-14_103000_10.json", list.get(0).getFileName().toString());
        assertEquals("v10", read(list.get(0)));
        assertEquals("arhiv_2026-12-14_103000.json", list.get(9).getFileName().toString());
        assertEquals("first", read(list.get(9)));
    }

    @Test
    public void listIsNewestFirstAndIgnoresOtherFiles() throws IOException {
        BackupManager manager = new BackupManager(backupsDir, clock, 30);
        write(archive, "x");
        manager.backup(archive);
        clock.advance(Duration.ofDays(1));
        manager.backup(archive);
        write(backupsDir.resolve("opomba.txt"), "not a backup");

        List<Path> list = manager.list();

        assertEquals(2, list.size());
        assertEquals("arhiv_2026-12-15_103000.json", list.get(0).getFileName().toString());
        assertEquals("arhiv_2026-12-14_103000.json", list.get(1).getFileName().toString());
    }

    @Test
    public void listOfMissingFolderIsEmpty() throws IOException {
        assertTrue(new BackupManager(backupsDir, clock, 30).list().isEmpty());
    }

    @Test
    public void oldestBackupsOverLimitAreDeleted() throws IOException {
        BackupManager manager = new BackupManager(backupsDir, clock, 3);
        for (int i = 1; i <= 5; i++) {
            write(archive, "v" + i);
            manager.backup(archive);
            clock.advance(Duration.ofMinutes(1));
        }

        List<Path> list = manager.list();

        assertEquals(3, list.size());
        assertEquals("v5", read(list.get(0)));
        assertEquals("v3", read(list.get(2)));
    }

    @Test
    public void zeroLimitKeepsAllBackups() throws IOException {
        BackupManager manager = new BackupManager(backupsDir, clock, 0);
        write(archive, "x");
        for (int i = 0; i < 40; i++) {
            manager.backup(archive);
            clock.advance(Duration.ofMinutes(1));
        }

        assertEquals(40, manager.list().size());
    }

    @Test
    public void restoreOfOldestBackupWorksWhenLimitIsReached() throws IOException {
        BackupManager manager = new BackupManager(backupsDir, clock, 2);
        write(archive, "old");
        manager.backup(archive);
        clock.advance(Duration.ofMinutes(1));
        write(archive, "middle");
        manager.backup(archive);
        clock.advance(Duration.ofMinutes(1));
        write(archive, "current");
        Path oldest = manager.list().get(1);

        manager.restore(oldest, archive);

        assertEquals("old", read(archive));
        assertEquals("current", read(manager.list().get(0)));
    }

    @Test
    public void restoreWithoutCurrentArchive() throws IOException {
        BackupManager manager = new BackupManager(backupsDir, clock, 30);
        write(archive, "saved");
        Path backup = manager.backup(archive);
        Files.delete(archive);

        manager.restore(backup, archive);

        assertEquals("saved", read(archive));
        assertEquals(1, manager.list().size());
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
