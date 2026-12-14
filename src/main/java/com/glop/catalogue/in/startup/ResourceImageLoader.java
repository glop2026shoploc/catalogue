package com.glop.catalogue.in.startup;

import com.glop.catalogue.domain.port.in.ImagePortIn;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;

/**
 * Envoie dans Garage, au démarrage, les photos livrées avec le code (src/main/resources/images).
 * Le nom du fichier est l'identifiant de la photo : c'est la valeur
 * à mettre dans product.image_id. Une photo déjà présente n'est pas renvoyée : pour changer une photo, lui donner
 * un nouveau nom. Si Garage est injoignable, le catalogue démarre quand même.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.resource-images.enabled", havingValue = "true", matchIfMissing = true)
public class ResourceImageLoader implements ApplicationRunner {

    static final String LOCATION = "classpath:images/*";

    private final ImagePortIn imagePortIn;
    private final ResourcePatternResolver resourceResolver;

    @Override
    public void run(ApplicationArguments args) {
        Resource[] photos;
        try {
            photos = resourceResolver.getResources(LOCATION);
        } catch (IOException e) {
            log.warn("Photos du dossier resources/images introuvables : {}", e.getMessage());
            return;
        }
        int added = 0;
        for (Resource photo : photos) {
            if (load(photo)) {
                added++;
            }
        }
        log.info("Photos de resources/images : {} ajoutée(s) dans Garage, {} au total", added, photos.length);
    }

    private boolean load(Resource photo) {
        String imageId = photo.getFilename();
        if (imageId == null) {
            return false;
        }
        try (InputStream content = photo.getInputStream()) {
            return imagePortIn.importIfAbsent(imageId, content.readAllBytes());
        } catch (IOException | RuntimeException e) {
            // Garage arrêté ou fichier illisible : on continue sans cette photo
            log.warn("Photo {} non chargée dans Garage : {}", imageId, e.getMessage());
            return false;
        }
    }
}
