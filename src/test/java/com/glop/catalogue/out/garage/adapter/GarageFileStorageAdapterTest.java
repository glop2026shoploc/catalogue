package com.glop.catalogue.out.garage.adapter;

import com.glop.catalogue.out.garage.repository.GarageRepository;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GarageFileStorageAdapterTest {

    private final GarageRepository garageRepository = mock(GarageRepository.class);
    private final GarageFileStorageAdapter adapter = new GarageFileStorageAdapter(garageRepository);

    @Test
    void testDownloadShouldDelegateToTheRepository() {
        Optional<InputStream> content = Optional.of(new ByteArrayInputStream(new byte[]{1}));
        when(garageRepository.download("images/croissant.jpg")).thenReturn(content);

        assertThat(adapter.download("images/croissant.jpg")).isSameAs(content);
    }

    @Test
    void testExistsShouldDelegateToTheRepository() {
        when(garageRepository.exists("images/croissant.jpg")).thenReturn(true);

        assertThat(adapter.exists("images/croissant.jpg")).isTrue();
    }
}
