package com.b204.datame._util.storage.service;

import com.b204.datame._util.storage.Exception.StorageErrorCode;
import com.b204.datame._util.storage.Exception.StorageException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class StorageFileService {
    public void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new StorageException(StorageErrorCode.BLANK_FILE);
        }
        if (!StringUtils.hasText(file.getOriginalFilename())) {
            throw new StorageException(StorageErrorCode.INVALID_FILE_NAME);
        }
    }

    public void validateFile(MultipartFile file, long maxFileSize) {
        if (file == null || file.isEmpty()) {
            throw new StorageException(StorageErrorCode.BLANK_FILE);
        }
        if (maxFileSize > 0 && file.getSize() > maxFileSize) {
            throw new StorageException(StorageErrorCode.INVALID_FILE_SIZE);
        }
        if (!StringUtils.hasText(file.getOriginalFilename())) {
            throw new StorageException(StorageErrorCode.INVALID_FILE_NAME);
        }
    }

    public String getExtension(MultipartFile file) {
        String fileName = file.getOriginalFilename();
        int dotIndex = fileName.lastIndexOf(".");
        if (dotIndex == -1 || dotIndex == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dotIndex);
    }
}
