package com.b204.datame._util.storage.service;

import com.b204.datame._util.storage.Exception.StorageErrorCode;
import com.b204.datame._util.storage.Exception.StorageException;
import com.b204.datame._util.storage.dto.FileUploadResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetUrlRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class S3StorageService implements StorageService {
    private final S3Client s3Client;
    @Value("${cloud.aws.s3.bucket}")
    private String bucket;

    @Value("${cloud.aws.s3.base-dir:uploads}")
    private String baseDir;

    @Value("${cloud.aws.s3.max-file-size:10485760}")
    private long maxFileSize;

    private final StorageFileService storageFileService;
    @Override
    public FileUploadResult upload(MultipartFile file, String directory) {
        storageFileService.validateFile(file, maxFileSize);
        String contentType = file.getContentType();

        String originalFileName = StringUtils.cleanPath(file.getOriginalFilename());

        String storedFileName = createStoredFileName(file);
        String fileKey = createFileKey(directory, storedFileName);

        try {
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(fileKey)
                    .contentType(contentType)
                    .contentLength(file.getSize())
                    .build();

            s3Client.putObject(request, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));

            return FileUploadResult.builder()
                    .originalFileName(originalFileName)
                    .storedFileName(storedFileName)
                    .fileKey(fileKey)
                    .fileUrl(getFileUrl(fileKey))
                    .contentType(contentType)
                    .fileSize(file.getSize())
                    .build();
        } catch (IOException e) {
            throw new StorageException(StorageErrorCode.CANNOT_READ_FILE);
        } catch (RuntimeException e) {
            throw new StorageException(StorageErrorCode.FAILED_FILE_UPLOAD);
        }
    }
    @Override
    public void delete(String fileKey) {
        // TODO: Repository에 연결해서 fileName으로 fileKey를 얻어야함
        if (!StringUtils.hasText(fileKey)) {
            return;
        }

        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(fileKey)
                .build();
        s3Client.deleteObject(request);
    }

    private String createStoredFileName(MultipartFile image) {
        String extension = storageFileService.getExtension(image);

        return UUID.randomUUID() + extension;
    }

    private String createFileKey(String directory, String storedFileName) {
        String normalizedBaseDir = trimSlashes(baseDir);
        String normalizedDirectory = trimSlashes(directory);

        if (StringUtils.hasText(normalizedBaseDir) && StringUtils.hasText(normalizedDirectory)) {
            return normalizedBaseDir + "/" + normalizedDirectory + "/" + storedFileName;
        }
        if (StringUtils.hasText(normalizedBaseDir)) {
            return normalizedBaseDir + "/" + storedFileName;
        }
        if (StringUtils.hasText(normalizedDirectory)) {
            return normalizedDirectory + "/" + storedFileName;
        }
        return storedFileName;
    }
    private String trimSlashes(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        return value.replaceAll("^/+", "").replaceAll("/+$", "");
    }

    private String getFileUrl(String fileKey) {
        return s3Client.utilities()
                .getUrl(GetUrlRequest.builder()
                        .bucket(bucket)
                        .key(fileKey)
                        .build())
                .toString();
    }
}
