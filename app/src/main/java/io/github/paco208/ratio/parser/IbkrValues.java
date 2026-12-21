package io.github.paco208.ratio.parser;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Parsing of dates and numbers as IBKR writes them. */
final class IbkrValues {

    private static final DateTimeFormatter COMPACT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter COMPACT_TIME = DateTimeFormatter.ofPattern("HHmmss");
    private static final DateTimeFormatter COLON_TIME = DateTimeFormatter.ofPattern("HH:mm[:ss]");

    private IbkrValues() {
    }

    /** Accepts yyyyMMdd (Flex default) and yyyy-MM-dd. */
    static LocalDate parseDate(String text) {
        String t = text.trim();
        try {
            if (t.length() == 8 && t.chars().allMatch(Character::isDigit)) {
                return LocalDate.parse(t, COMPACT_DATE);
            }
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("napačen datum »" + text + "«", e);
        }
    }

    /**
     * Accepts a date alone or a date and time separated by ';', ',', ' ' or 'T',
     * with time as HHmmss or HH:mm:ss.
     */
    static LocalDateTime parseDateTime(String text) {
        String t = text.trim();
        int sep = -1;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == ';' || c == ',' || c == ' ' || c == 'T') {
                sep = i;
                break;
            }
        }
        if (sep < 0) {
            return parseDate(t).atStartOfDay();
        }
        LocalDate date = parseDate(t.substring(0, sep));
        String time = t.substring(sep + 1).trim();
        try {
            LocalTime parsed = time.contains(":") ? LocalTime.parse(time, COLON_TIME) : LocalTime.parse(time, COMPACT_TIME);
            return date.atTime(parsed);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("napačen čas »" + text + "«", e);
        }
    }

    /** Plain decimal number; thousands separators are not allowed. */
    static BigDecimal parseDecimal(String text, String field) {
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("napačno število v polju " + field + " »" + text + "«", e);
        }
    }

    static boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
