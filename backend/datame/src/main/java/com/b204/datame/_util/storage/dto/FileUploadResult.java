package com.b204.datame._util.storage.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@Builder
public class FileUploadResult {private String originalFileName;
    private String storedFileName;
    private String fileKey;
    private String fileUrl;
    private String contentType;
    private long fileSize;
}
