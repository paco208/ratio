package io.github.paco208.ratio.ui;

import android.app.Application;

import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.github.paco208.ratio.archive.ArchivePaths;
import io.github.paco208.ratio.archive.ArchiveStore;
import io.github.paco208.ratio.archive.BackupManager;
import io.github.paco208.ratio.archive.StatementImporter;
import io.github.paco208.ratio.log.ErrorLog;
import io.github.paco208.ratio.report.ReportFiles;

/**
 * Wires the core classes to the app's private folder (files/). All file work runs on one
 * background thread, so two writes to the archive never overlap.
 */
public class RatioApp extends Application {

    private ArchivePaths paths;
    private ArchiveStore store;
    private BackupManager backups;
    private ErrorLog errorLog;
    private StatementImporter importer;
    private ReportFiles reports;
    private final ExecutorService fileThread = Executors.newSingleThreadExecutor();

    @Override
    public void onCreate() {
        super.onCreate();
        Clock clock = Clock.systemDefaultZone();
        paths = new ArchivePaths(getFilesDir().toPath());
        backups = new BackupManager(paths.backupsDir(), clock, BackupManager.DEFAULT_MAX_BACKUPS);
        store = new ArchiveStore(paths.archiveFile(), backups);
        errorLog = new ErrorLog(paths.errorLog(), clock);
        importer = new StatementImporter(paths, store, errorLog, clock);
        reports = new ReportFiles(paths.reportsDir());
    }

    public static RatioApp of(android.content.Context context) {
        return (RatioApp) context.getApplicationContext();
    }

    public ArchivePaths paths() {
        return paths;
    }

    public ArchiveStore store() {
        return store;
    }

    public BackupManager backups() {
        return backups;
    }

    public ErrorLog errorLog() {
        return errorLog;
    }

    public StatementImporter importer() {
        return importer;
    }

    public ReportFiles reports() {
        return reports;
    }

    /** The single thread on which all file work runs. */
    public ExecutorService fileThread() {
        return fileThread;
    }
}
