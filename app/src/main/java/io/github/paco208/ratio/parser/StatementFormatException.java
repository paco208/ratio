package io.github.paco208.ratio.parser;

/** The whole file cannot be read as a statement (empty, not XML, wrong kind of file). Nothing is imported. */
public class StatementFormatException extends Exception {

    private final Integer line;

    public StatementFormatException(String message) {
        this(message, null, null);
    }

    public StatementFormatException(String message, Integer line, Throwable cause) {
        super(message, cause);
        this.line = line;
    }

    /** Line where the problem was found, or null if unknown. */
    public Integer getLine() {
        return line;
    }
}
