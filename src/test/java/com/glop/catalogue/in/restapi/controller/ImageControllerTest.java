package com.glop.catalogue.in.restapi.controller;

import com.glop.catalogue.domain.model.ImageContentModel;
import com.glop.catalogue.domain.port.in.ImagePortIn;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ImageControllerTest {

    private final ImagePortIn imagePortIn = mock(ImagePortIn.class);
    private final ImageController controller = new ImageController(imagePortIn);

    @Test
    void testGetShouldReturnImageWithItsContentType() {
        when(imagePortIn.open("croissant.jpg"))
                .thenReturn(Optional.of(new ImageContentModel(new ByteArrayInputStream(new byte[]{1, 2}), "image/jpeg")));

        ResponseEntity<InputStreamResource> response = controller.get("croissant.jpg");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_JPEG);
        assertThat(response.getHeaders().getCacheControl()).contains("max-age");
        assertThat(response.getBody()).isNotNull();
    }

    @Test
    void testGetShouldReturn404WhenImageIsMissing() {
        when(imagePortIn.open("absente.jpg")).thenReturn(Optional.empty());

        assertThat(controller.get("absente.jpg").getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
