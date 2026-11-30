package com.glop.catalogue.domain.service;

import com.glop.catalogue.domain.config.exception.ShopAlreadyExistsException;
import com.glop.catalogue.domain.config.exception.ShopNotFoundException;
import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.domain.model.shop.ShopStatus;
import com.glop.catalogue.domain.port.in.ShopPortIn;
import com.glop.catalogue.domain.port.out.CategoryPortOut;
import com.glop.catalogue.domain.port.out.NotificationPortOut;
import com.glop.catalogue.domain.port.out.FileStorage;
import com.glop.catalogue.domain.port.out.ShopPortOut;
import com.glop.catalogue.util.OpeningHoursNotValidException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class ShopService implements ShopPortIn {
    private final ShopPortOut shopPortOut;
    private final CategoryPortOut categoryPortOut;
    private final NotificationPortOut notificationPortOut;
    private final FileStorage fileStorage;

    @Override
    public ShopModel create(ShopModel shop) {
        if (shopPortOut.existsBySiret(shop.getSiret())) {
            throw new ShopAlreadyExistsException("Un commerce existe déjà avec ce SIRET.");
        }
        List<UUID> categoryIds = shop.getCategoryIds() == null || shop.getCategoryIds().isEmpty()
                ? List.of()
                : categoryPortOut.findExistingIds(shop.getCategoryIds());
        shop.setCategoryIds(categoryIds);
        shop.setStatus(ShopStatus.WAITING);
        return shopPortOut.create(shop);
    }

    @Override
    public ShopModel getValidatedShop(UUID shopId) {
        ShopModel shop = shopPortOut.findById(shopId);
        if (shop == null || shop.getStatus() != ShopStatus.VALIDATED) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Commerce introuvable.");
        }
        return shop;
    }

    @Override
    public List<ShopModel> listWaiting() {
        return shopPortOut.findByStatus(ShopStatus.WAITING);
    }

    @Override
    public ShopModel updateStatus(UUID shopId, ShopStatus status) {
        if (status == ShopStatus.WAITING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le statut doit être VALIDATED ou REJECTED.");
        }
        ShopModel shop = shopPortOut.findById(shopId);
        if (shop == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Commerce introuvable.");
        }
        if (shop.getStatus() != ShopStatus.WAITING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ce commerce a déjà été validé ou refusé.");
        }
        return shopPortOut.updateStatus(shopId, status);
    }

    @Override
    public void uploadDocument(UUID shopId, InputStream content, long size, String contentType) {
        String extension;
        if ("application/pdf".equals(contentType)) {
            extension = ".pdf";
        } else if ("image/jpeg".equals(contentType)) {
            extension = ".jpg";
        } else if ("image/png".equals(contentType)) {
            extension = ".png";
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le fichier doit être un PDF, un JPEG ou un PNG.");
        }
        if (size > 4 * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le fichier ne doit pas dépasser 4 Mo.");
        }
        if (shopPortOut.findById(shopId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Commerce introuvable.");
        }
        fileStorage.upload("shops/" + shopId + "/documents/" + UUID.randomUUID() + extension, content, size, contentType);
    }

    @Override
    public List<String> getDocumentUrls(UUID shopId) {
        if (shopPortOut.findById(shopId) == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Commerce introuvable.");
        }
        List<String> urls = new ArrayList<>();
        for (String key : fileStorage.list("shops/" + shopId + "/documents/")) {
            urls.add(fileStorage.presignedDownloadUrl(key, Duration.ofMinutes(10)).toString());
        }
        return urls;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ShopModel> listValidatedByCity(UUID cityId, UUID clientId) {
        List<ShopModel> shops = shopPortOut.findByStatusAndCity(ShopStatus.VALIDATED, cityId);
        if (clientId == null || shops.isEmpty()) {
            return shops;
        }
        Set<UUID> favoriteShopIds = shopPortOut.findFavoriteShopIds(clientId);
        shops.forEach(shop -> shop.setFavorite(favoriteShopIds.contains(shop.getShopId())));
        return shops;
    }

    @Override
    public void addOrRemoveClientFavoriteShop(UUID shopId, boolean isFavorite, UUID clientId) {
        if (!shopPortOut.exists(shopId))throw new ShopNotFoundException();
        if(isFavorite){
            shopPortOut.addToFavorite(shopId,clientId);
        }else{
            shopPortOut.removeFavorite(shopId,clientId);
        }



    }

    @Override
    public void updateOpeningHours(UUID shopId, List<OpeningHoursModel> openingHours) {
        ShopModel shop = shopPortOut.findById(shopId);
        List<OpeningHoursModel> newHours = openingHours == null ? List.of() : openingHours;
        checkOpeningHours(newHours);

        List<OpeningHoursModel> oldHours = shopPortOut.findOpeningHours(shopId);
        if (new HashSet<>(oldHours).equals(new HashSet<>(newHours))) {
            return; // aucun changement : pas de mise à jour, pas de notification
        }

        shopPortOut.replaceOpeningHours(shopId, newHours);

        List<UUID> favoriteClientIds = shopPortOut.findFavoriteClientIds(shopId);
        if (!favoriteClientIds.isEmpty()) {
            notificationPortOut.notifyOpeningHoursUpdated(shop, favoriteClientIds);
        }
    }

    private void checkOpeningHours(List<OpeningHoursModel> hours) {
        List<OpeningHoursModel> sorted = new ArrayList<>(hours);
        sorted.sort(Comparator.comparing(OpeningHoursModel::getDayOfWeek)
                .thenComparing(OpeningHoursModel::getOpenTime));

        OpeningHoursModel previous = null;
        for (OpeningHoursModel current : sorted) {
            if (!current.getCloseTime().isAfter(current.getOpenTime())) {
                throw new OpeningHoursNotValidException("L'heure de fermeture doit être après l'heure d'ouverture (jour "
                        + current.getDayOfWeek() + ").");
            }
            if (previous != null
                    && previous.getDayOfWeek().equals(current.getDayOfWeek())
                    && current.getOpenTime().isBefore(previous.getCloseTime())) {
                throw new OpeningHoursNotValidException("Deux créneaux se chevauchent le jour " + current.getDayOfWeek() + ".");
            }
            previous = current;
        }
    }

}
