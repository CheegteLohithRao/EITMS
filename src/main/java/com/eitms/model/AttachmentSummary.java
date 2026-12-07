package com.eitms.model;

import java.sql.Timestamp;

public final class AttachmentSummary {
    private final long attachmentId;
    private final String originalFilename;
    private final String mediaType;
    private final long fileSizeBytes;
    private final String uploadedByName;
    private final Timestamp uploadedAt;

    public AttachmentSummary(long attachmentId, String originalFilename, String mediaType,
                             long fileSizeBytes, String uploadedByName, Timestamp uploadedAt) {
        this.attachmentId = attachmentId;
        this.originalFilename = originalFilename;
        this.mediaType = mediaType;
        this.fileSizeBytes = fileSizeBytes;
        this.uploadedByName = uploadedByName;
        this.uploadedAt = uploadedAt;
    }

    public long getAttachmentId() {
        return attachmentId;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getMediaType() {
        return mediaType;
    }

    public long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public String getUploadedByName() {
        return uploadedByName;
    }

    public Timestamp getUploadedAt() {
        return uploadedAt;
    }
}
