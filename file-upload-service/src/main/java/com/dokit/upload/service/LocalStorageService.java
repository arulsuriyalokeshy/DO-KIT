package com.dokit.upload.service;

import com.dokit.common.exception.BadRequestException;
import com.dokit.common.exception.ResourceNotFoundException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Service
@Slf4j
@ConditionalOnProperty(name = "dokit.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    @Value("${dokit.storage.local-path:${user.home}/.dokit/storage}")
    private String localPath;

    private Path rootLocation;

    @PostConstruct
    public void init() {
        this.rootLocation = Paths.get(localPath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(rootLocation);
            log.info("Initialized local object storage at: {}", rootLocation);
        } catch (IOException e) {
            throw new IllegalStateException("Could not initialize local storage directory: " + rootLocation, e);
        }
    }

    @Override
    public String store(String bucket, String objectKey, InputStream inputStream, long size, String contentType) {
        try {
            Path target = resolveSafePath(bucket, objectKey);
            Files.createDirectories(target.getParent());
            Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Stored file locally: bucket={}, key={}, size={} bytes", bucket, objectKey, size);
            return objectKey;
        } catch (IOException e) {
            throw new RuntimeException("Failed to store file locally: " + objectKey, e);
        }
    }

    @Override
    public InputStream retrieve(String bucket, String objectKey) {
        try {
            Path target = resolveSafePath(bucket, objectKey);
            if (!Files.exists(target)) {
                throw new ResourceNotFoundException("Stored file not found: " + objectKey);
            }
            return Files.newInputStream(target);
        } catch (IOException e) {
            throw new RuntimeException("Failed to retrieve file locally: " + objectKey, e);
        }
    }

    @Override
    public void delete(String bucket, String objectKey) {
        try {
            Path target = resolveSafePath(bucket, objectKey);
            Files.deleteIfExists(target);
            log.info("Deleted local file: bucket={}, key={}", bucket, objectKey);
        } catch (IOException e) {
            log.warn("Failed to delete local file {}: {}", objectKey, e.getMessage());
        }
    }

    @Override
    public boolean exists(String bucket, String objectKey) {
        Path target = resolveSafePath(bucket, objectKey);
        return Files.exists(target);
    }

    private Path resolveSafePath(String bucket, String objectKey) {
        if (rootLocation == null) {
            init();
        }
        Path bucketRoot = rootLocation.resolve(bucket).normalize();
        Path resolved = bucketRoot.resolve(objectKey).normalize();
        if (!resolved.startsWith(bucketRoot)) {
            throw new BadRequestException("Invalid storage path traversal attempt");
        }
        return resolved;
    }
}
