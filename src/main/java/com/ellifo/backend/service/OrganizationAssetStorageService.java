package com.ellifo.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

@Service
public class OrganizationAssetStorageService {
    private static final long MAX_FILE_SIZE = 50L * 1024 * 1024;
    private final Path root;

    public OrganizationAssetStorageService(
            @Value("${app.storage.organization-assets-dir:./data/organization-assets}") String directory) {
        root = Path.of(directory).toAbsolutePath().normalize();
    }

    public String store(Integer organizationId, String type, MultipartFile file) {
        if (file == null || file.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No file uploaded");
        if (file.getSize() > MAX_FILE_SIZE)
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Image exceeds 50 MB");
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        String extension = switch (contentType) {
            case "image/png" -> ".png";
            case "image/jpeg", "image/jpg" -> ".jpg";
            case "image/webp" -> ".webp";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Invalid file type. Only PNG, JPEG, and WEBP images are allowed");
        };
        Path directory = root.resolve(String.valueOf(organizationId)).resolve(type).normalize();
        if (!directory.startsWith(root))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file path");
        String filename = UUID.randomUUID() + extension;
        try {
            Files.createDirectories(directory);
            file.transferTo(directory.resolve(filename));
            return filename;
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store organization image");
        }
    }

    public Resource load(Integer organizationId, String type, String filename) {
        if (filename == null || filename.contains("/") || filename.contains("\\") || filename.contains(".."))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image filename");
        Path file = root.resolve(String.valueOf(organizationId)).resolve(type).resolve(filename).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization image not found");
        return new FileSystemResource(file);
    }

    public String contentType(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png"))
            return "image/png";
        if (lower.endsWith(".webp"))
            return "image/webp";
        return "image/jpeg";
    }
}
