package com.glop.catalogue.domain.service;

import com.glop.catalogue.domain.model.ImageContentModel;
import com.glop.catalogue.domain.port.out.FileStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImageServiceTest {
    @Mock
    private FileStorage fileStorage;
    @InjectMocks
    private ImageService imageService;

    @Test
    void testOpenShouldReturnContentWithTypeFromExtension() {
        InputStream content = new ByteArrayInputStream(new byte[]{1, 2, 3});
        when(fileStorage.download("images/croissant.jpg")).thenReturn(Optional.of(content));

        Optional<ImageContentModel> image = imageService.open("croissant.jpg");

        assertThat(image).isPresent();
        assertThat(image.get().contentType()).isEqualTo("image/jpeg");
        assertThat(image.get().content()).isSameAs(content);
    }

    @Test
    void testOpenShouldBeEmptyWhenImageIsMissing() {
        when(fileStorage.download("images/absente.png")).thenReturn(Optional.empty());

        assertThat(imageService.open("absente.png")).isEmpty();
    }

    @Test
    void testOpenShouldBeEmptyForUnknownExtensionWithoutCallingStorage() {
        assertThat(imageService.open("document.pdf")).isEmpty();
        verify(fileStorage, never()).download(anyString());
    }

    @Test
    void testImportIfAbsentShouldUploadMissingImage() {
        when(fileStorage.exists("images/croissant.jpg")).thenReturn(false);

        boolean added = imageService.importIfAbsent("croissant.jpg", new byte[]{1, 2, 3});

        assertThat(added).isTrue();
        verify(fileStorage).upload(eq("images/croissant.jpg"), any(InputStream.class), eq(3L), eq("image/jpeg"));
    }

    @Test
    void testImportIfAbsentShouldNotUploadExistingImage() {
        when(fileStorage.exists("images/croissant.jpg")).thenReturn(true);

        boolean added = imageService.importIfAbsent("croissant.jpg", new byte[]{1, 2, 3});

        assertThat(added).isFalse();
        verify(fileStorage, never()).upload(anyString(), any(InputStream.class), anyLong(), anyString());
    }

    @Test
    void testImportIfAbsentShouldRejectUnknownExtension() {
        byte[] content = new byte[]{1};
        assertThatThrownBy(() -> imageService.importIfAbsent("notes.txt", content))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
