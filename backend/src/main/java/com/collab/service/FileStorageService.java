package com.collab.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class FileStorageService {

    @Value("${app.storage.path}")
    private String storagePath;

    private Path getFilePath(Long docId) {
        Path basePath = Paths.get(storagePath);
        // Fix path resolution when running in 'backend' directory with 'backend/...' config
        if (!basePath.isAbsolute() && 
            System.getProperty("user.dir").endsWith("backend") && 
            storagePath.startsWith("backend")) {
            // We are inside 'backend', and config asks for 'backend/...', causing double 'backend'.
            // Resolve from parent directory (project root) instead.
            return Paths.get(System.getProperty("user.dir")).getParent().resolve(storagePath).resolve(docId + ".md");
        }
        return basePath.toAbsolutePath().resolve(docId + ".md");
    }

    public void init() {
        try {
            Path path = Paths.get(storagePath);
            if (!path.isAbsolute() && 
                System.getProperty("user.dir").endsWith("backend") && 
                storagePath.startsWith("backend")) {
                 path = Paths.get(System.getProperty("user.dir")).getParent().resolve(storagePath);
            }
            if (!Files.exists(path)) {
                 Files.createDirectories(path);
            }
        } catch (IOException e) {
            throw new RuntimeException("Could not initialize storage", e);
        }
    }

    public void saveContent(Long docId, String content) {
        try {
            init(); // Ensure dir exists
            Path path = getFilePath(docId);
            System.out.println("Saving content to: " + path.toAbsolutePath());
            Files.write(path, (content != null ? content : "").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new RuntimeException("Failed to save file content", e);
        }
    }

    public String loadContent(Long docId) {
        try {
            Path path = getFilePath(docId);
            System.out.println("Loading content from: " + path.toString());
            if (Files.exists(path)) {
                return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            }
            System.out.println("File not found: " + path.toString());
            return ""; // Return empty if file not found (new doc or deleted)
        } catch (IOException e) {
            // Log warning but return empty to allow recovery
            System.err.println("Failed to load file content for doc " + docId + ": " + e.getMessage());
            return "";
        }
    }

    public void deleteContent(Long docId) {
        try {
            Files.deleteIfExists(getFilePath(docId));
        } catch (IOException e) {
            System.err.println("Failed to delete file for doc " + docId);
        }
    }
}
