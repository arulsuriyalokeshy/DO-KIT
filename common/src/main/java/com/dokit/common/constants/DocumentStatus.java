package com.dokit.common.constants;

/**
 * Document processing status values used by Metadata and Processing services.
 */
public final class DocumentStatus {

    private DocumentStatus() {
        // Utility class — prevent instantiation
    }

    public static final String UPLOADED = "UPLOADED";
    public static final String PROCESSING = "PROCESSING";
    public static final String COMPLETED = "COMPLETED";
    public static final String FAILED = "FAILED";
}

