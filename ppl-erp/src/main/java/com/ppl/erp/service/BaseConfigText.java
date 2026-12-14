package com.ppl.erp.service;

import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

final class BaseConfigText {

    static final DateTimeFormatter CSV_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern FORMULA_PREFIX = Pattern.compile("^[\\p{Z}\\p{C}\\s]*[=+\\-@＝＋－＠]");

    private BaseConfigText() {
    }

    static String contains(String value) {
        return "%" + value.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    static String csvCell(String value) {
        if (FORMULA_PREFIX.matcher(value).find() || value.startsWith("\t")
                || value.startsWith("\r") || value.startsWith("\n")) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
