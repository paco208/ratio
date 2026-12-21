package io.github.paco208.ratio.ui;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reading and writing documents the user picked with the system file picker (SAF). */
public final class Documents {

    /** Statements larger than this are refused, so a wrong pick cannot fill the memory. */
    public static final int MAX_STATEMENT_BYTES = 50 * 1024 * 1024;

    private Documents() {
    }

    /** The file name shown in the picker, or the last part of the URI. */
    public static String displayName(ContentResolver resolver, Uri uri) {
        try (Cursor c = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String name = c.getString(0);
                if (name != null) {
                    return name;
                }
            }
        } catch (RuntimeException ignored) {
            // Some providers do not answer queries; fall back to the URI.
        }
        String last = uri.getLastPathSegment();
        return last == null ? "izpisek" : last;
    }

    public static byte[] read(ContentResolver resolver, Uri uri) throws IOException {
        try (InputStream in = open(resolver, uri)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[64 * 1024];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
                if (out.size() > MAX_STATEMENT_BYTES) {
                    throw new IOException("Datoteka je prevelika");
                }
            }
            return out.toByteArray();
        }
    }

    /** Copies a file from the private folder to a document the user created. */
    public static void copyTo(ContentResolver resolver, Path source, Uri target) throws IOException {
        try (OutputStream out = openForWrite(resolver, target)) {
            Files.copy(source, out);
        }
    }

    public static OutputStream openForWrite(ContentResolver resolver, Uri uri) throws IOException {
        OutputStream out = resolver.openOutputStream(uri, "wt");
        if (out == null) {
            throw new FileNotFoundException(uri.toString());
        }
        return out;
    }

    private static InputStream open(ContentResolver resolver, Uri uri) throws IOException {
        InputStream in = resolver.openInputStream(uri);
        if (in == null) {
            throw new FileNotFoundException(uri.toString());
        }
        return in;
    }
}
