package com.glop.catalogue.domain.model;

import java.io.InputStream;

/** Photo lue dans le stockage, prête à être renvoyée au navigateur. */
public record ImageContentModel(InputStream content, String contentType) {
}
