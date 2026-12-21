package io.github.paco208.ratio.parser;

import java.util.Objects;

/** A problem with one row of a statement. The row is left out and the import goes on. */
public final class RowError {

    private final Integer line;
    private final String reason;

    public RowError(Integer line, String reason) {
        this.line = line;
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /** Line in the statement file, or null if unknown. */
    public Integer getLine() {
        return line;
    }

    /** What is wrong, in Slovenian, as written to napake.log. */
    public String getReason() {
        return reason;
    }

    @Override
    public String toString() {
        return (line == null ? "" : line + ": ") + reason;
    }
}
