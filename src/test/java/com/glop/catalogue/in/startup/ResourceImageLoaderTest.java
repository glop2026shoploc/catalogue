package com.glop.catalogue.in.startup;

import com.glop.catalogue.domain.port.in.ImagePortIn;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResourceImageLoaderTest {

    private final ImagePortIn imagePortIn = mock(ImagePortIn.class);
    private final ResourceImageLoader loader = new ResourceImageLoader(imagePortIn, new PathMatchingResourcePatternResolver());

    @Test
    void testRunShouldImportEveryPhotoUnderItsFileName() {
        when(imagePortIn.importIfAbsent(anyString(), any(byte[].class))).thenReturn(true);

        loader.run(null);

        verify(imagePortIn).importIfAbsent(eq("croissant.jpg"), any(byte[].class));
        verify(imagePortIn).importIfAbsent(eq("chocolat-chaud.jpg"), any(byte[].class));
    }

    @Test
    void testRunShouldContinueWhenStorageFails() {
        when(imagePortIn.importIfAbsent(anyString(), any(byte[].class)))
                .thenThrow(new IllegalStateException("Garage injoignable"));

        loader.run(null);

        // Aucune exception ne remonte : chaque photo est tentée, le démarrage continue
        verify(imagePortIn, atLeastOnce()).importIfAbsent(eq("gaufre-vanille.jpg"), any(byte[].class));
    }

    @Test
    void testRunShouldDoNothingWhenThePhotosCannotBeListed() throws IOException {
        ResourcePatternResolver resolver = mock(ResourcePatternResolver.class);
        when(resolver.getResources(anyString())).thenThrow(new IOException("dossier illisible"));

        new ResourceImageLoader(imagePortIn, resolver).run(null);

        verify(imagePortIn, never()).importIfAbsent(anyString(), any(byte[].class));
    }

    @Test
    void testRunShouldSkipAResourceWithoutFileName() throws IOException {
        Resource withoutName = mock(Resource.class);
        when(withoutName.getFilename()).thenReturn(null);
        ResourcePatternResolver resolver = mock(ResourcePatternResolver.class);
        when(resolver.getResources(anyString())).thenReturn(new Resource[]{withoutName});

        new ResourceImageLoader(imagePortIn, resolver).run(null);

        verify(imagePortIn, never()).importIfAbsent(anyString(), any(byte[].class));
    }
}
