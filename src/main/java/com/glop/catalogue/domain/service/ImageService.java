package com.glop.catalogue.domain.service;

import com.glop.catalogue.domain.model.ImageContentModel;
import com.glop.catalogue.domain.port.in.ImagePortIn;
import com.glop.catalogue.domain.port.out.FileStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URL;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ImageService implements ImagePortIn {

    private static final String PREFIX = "images/";
    private static final Duration URL_VALIDITY = Duration.ofMinutes(10);
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp");

    private final FileStorage fileStorage;

    @Override
    public String upload(InputStream content, long size, String contentType) {
        String extension = EXTENSIONS.get(contentType);
        if (extension == null) {
            throw new IllegalArgumentException("Type de fichier non supporté : " + contentType);
        }
        String imageId = UUID.randomUUID() + extension;
        fileStorage.upload(PREFIX + imageId, content, size, contentType);
        return imageId;
    }

    @Override
    public URL getDownloadUrl(String imageId) {
        return fileStorage.presignedDownloadUrl(PREFIX + imageId, URL_VALIDITY);
    }

    @Override
    public Optional<ImageContentModel> open(String imageId) {
        return contentType(imageId)
                .flatMap(type -> fileStorage.download(PREFIX + imageId)
                        .map(content -> new ImageContentModel(content, type)));
    }

    @Override
    public boolean importIfAbsent(String imageId, byte[] content) {
        String type = contentType(imageId)
                .orElseThrow(() -> new IllegalArgumentException("Extension de photo non supportée : " + imageId));
        if (fileStorage.exists(PREFIX + imageId)) {
            return false;
        }
        fileStorage.upload(PREFIX + imageId, new ByteArrayInputStream(content), content.length, type);
        return true;
    }

    /** Type MIME déduit de l'extension de l'identifiant (".jpg" → image/jpeg). */
    private static Optional<String> contentType(String imageId) {
        return EXTENSIONS.entrySet().stream()
                .filter(entry -> imageId.endsWith(entry.getValue()))
                .map(Map.Entry::getKey)
                .findFirst();
    }
}
