package com.b204.datame._util.storage.service;


import com.b204.datame._util.storage.Exception.StorageErrorCode;
import com.b204.datame._util.storage.Exception.StorageException;
import com.b204.datame._util.storage.dto.FileUploadResult;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

public interface StorageService {
    public FileUploadResult upload(MultipartFile file, String directory);
    public void delete(String fileKey);
}
