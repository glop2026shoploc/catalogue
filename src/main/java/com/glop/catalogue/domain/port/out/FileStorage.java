package com.glop.catalogue.domain.port.out;

import java.io.InputStream;
import java.net.URL;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

public interface FileStorage {
    void upload(String filePath, InputStream content, long size, String contentType);

    URL presignedDownloadUrl(String filePath, Duration urlValidity);

    List<String> list(String prefix);

    /** Contenu du fichier, ou vide s'il n'existe pas. */
    Optional<InputStream> download(String filePath);

    boolean exists(String filePath);
}
