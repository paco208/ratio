package io.github.paco208.ratio.parser;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits CSV text into records (RFC 4180): fields separated by commas, optionally in double quotes;
 * a quoted field may contain commas, line breaks and doubled quotes.
 */
final class CsvReader {

    /** One record and the line it starts on (counted from 1). */
    static final class Record {
        final int line;
        final List<String> fields;

        Record(int line, List<String> fields) {
            this.line = line;
            this.fields = fields;
        }
    }

    /** Thrown when a quoted field is never closed. */
    static final class CsvException extends Exception {
        final int line;

        CsvException(String message, int line) {
            super(message);
            this.line = line;
        }
    }

    private CsvReader() {
    }

    /** Reads all records; empty lines are left out. */
    static List<Record> read(String text) throws CsvException {
        List<Record> records = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean fieldStarted = false;
        int line = 1;
        int recordLine = 1;
        int quoteLine = 1;
        int i = 0;
        if (text.startsWith("\uFEFF")) {
            i = 1;
        }
        for (; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    if (c == '\n') {
                        line++;
                    }
                    field.append(c);
                }
            } else if (c == '"' && field.length() == 0) {
                quoted = true;
                fieldStarted = true;
                quoteLine = line;
            } else if (c == ',') {
                fields.add(field.toString());
                field.setLength(0);
                fieldStarted = true;
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                endRecord(records, fields, field, fieldStarted, recordLine);
                fields = new ArrayList<>();
                field.setLength(0);
                fieldStarted = false;
                line++;
                recordLine = line;
            } else {
                field.append(c);
                fieldStarted = true;
            }
        }
        if (quoted) {
            throw new CsvException("Narekovaj v vrstici " + quoteLine + " ni zaprt", quoteLine);
        }
        endRecord(records, fields, field, fieldStarted, recordLine);
        return records;
    }

    private static void endRecord(List<Record> records, List<String> fields, StringBuilder field,
                                  boolean fieldStarted, int line) {
        if (!fieldStarted && fields.isEmpty()) {
            return;
        }
        fields.add(field.toString());
        records.add(new Record(line, fields));
    }
}
