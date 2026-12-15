package com.glop.catalogue.domain.port.in;

import com.glop.catalogue.domain.model.ImageContentModel;

import java.io.InputStream;
import java.net.URL;
import java.util.Optional;

public interface ImagePortIn {
    String upload(InputStream content, long size, String contentType);
    URL getDownloadUrl(String imageId);

    /** Contenu de la photo, ou vide si elle n'existe pas. */
    Optional<ImageContentModel> open(String imageId);

    /**
     * @return true si la photo a été ajoutée
     */
    boolean importIfAbsent(String imageId, byte[] content);
}
