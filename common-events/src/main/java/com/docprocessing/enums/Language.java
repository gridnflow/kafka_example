package com.docprocessing.enums;

public enum Language {
    ENGLISH("en"),
    KOREAN("ko"),
    FRENCH("fr"),
    SPANISH("es"),
    ITALIAN("it"),
    CHINESE("zh"),
    JAPANESE("ja"),
    GERMAN("de"),
    UNKNOWN("unknown");

    private final String code;

    Language(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public static Language fromCode(String code) {
        for (Language lang : values()) {
            if (lang.code.equalsIgnoreCase(code)) return lang;
        }
        return UNKNOWN;
    }
}
