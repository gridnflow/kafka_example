package com.docprocessing.enums;

public enum FileType {
    PDF, DOCX, TXT, CSV, IMAGE, UNKNOWN;

    public static FileType fromExtension(String filename) {
        if (filename == null) return UNKNOWN;
        String lower = filename.toLowerCase();
        if (lower.endsWith(".pdf")) return PDF;
        if (lower.endsWith(".docx") || lower.endsWith(".doc")) return DOCX;
        if (lower.endsWith(".txt")) return TXT;
        if (lower.endsWith(".csv")) return CSV;
        if (lower.matches(".*\\.(jpg|jpeg|png|gif|bmp|tiff|webp)$")) return IMAGE;
        return UNKNOWN;
    }
}
