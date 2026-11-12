package com.dokit.common.constants;

import java.util.Set;

/**
 * File validation constants shared across upload and processing services.
 */
public final class FileConstants {

    private FileConstants() {
        // Utility class — prevent instantiation
    }

    /** Maximum file size: 10 MB */
    public static final long MAX_FILE_SIZE = 10 * 1024 * 1024;

    /** Allowed MIME types */
    public static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "text/plain"
    );

    /** Allowed file extensions */
    public static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "docx", "txt"
    );

    /** MinIO bucket name for uploaded documents */
    public static final String DOCUMENTS_BUCKET = "documents";

    /** MinIO bucket name for generated reports */
    public static final String REPORTS_BUCKET = "reports";
}

