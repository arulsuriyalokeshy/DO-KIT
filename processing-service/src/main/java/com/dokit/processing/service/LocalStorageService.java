package com.dokit.processing.service;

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
            log.info("Processing service connected to local storage: {}", rootLocation);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to initialize local storage path", e);
        }
    }

    @Override
    public String store(String bucket, String objectKey, InputStream inputStream, long size, String contentType) {
        try {
            Path target = resolveSafePath(bucket, objectKey);
            Files.createDirectories(target.getParent());
            Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Stored processed artifact locally: bucket={}, key={}", bucket, objectKey);
            return objectKey;
        } catch (IOException e) {
            throw new RuntimeException("Failed to store processed artifact: " + objectKey, e);
        }
    }

    @Override
    public InputStream retrieve(String bucket, String objectKey) {
        try {
            Path target = resolveSafePath(bucket, objectKey);
            if (!Files.exists(target)) {
                throw new ResourceNotFoundException("Stored artifact not found: " + bucket + "/" + objectKey);
            }
            return Files.newInputStream(target);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read stored artifact: " + objectKey, e);
        }
    }

    @Override
    public boolean exists(String bucket, String objectKey) {
        return Files.exists(resolveSafePath(bucket, objectKey));
    }

    private Path resolveSafePath(String bucket, String objectKey) {
        if (rootLocation == null) {
            init();
        }
        Path bucketRoot = rootLocation.resolve(bucket).normalize();
        Path resolved = bucketRoot.resolve(objectKey).normalize();
        if (!resolved.startsWith(bucketRoot)) {
            throw new BadRequestException("Invalid storage path");
        }
        return resolved;
    }
}
