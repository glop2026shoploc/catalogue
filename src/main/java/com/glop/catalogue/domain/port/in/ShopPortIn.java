package com.glop.catalogue.domain.port.in;

import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.domain.model.shop.ShopStatus;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;

public interface ShopPortIn {
    /** Crée un commerce en attente de validation */
    ShopModel create(ShopModel shop);

    ShopModel getValidatedShop(UUID shopId);

    List<ShopModel> listWaiting();

    ShopModel updateStatus(UUID shopId, ShopStatus status);

    void uploadDocument(UUID shopId, InputStream content, long size, String contentType);

    List<String> getDocumentUrls(UUID shopId);

    void addOrRemoveClientFavoriteShop(UUID shopId, boolean isFavorite, UUID clientId);

    /** Commerces validés de la ville donnée, triés par nom. */
    List<ShopModel> listValidatedByCity(UUID cityId, UUID clientId);

    void updateOpeningHours(UUID shopId, List<OpeningHoursModel> openingHours);
    ShopModel getValidatedShop(UUID shopId);

    List<ShopModel> listWaiting();

    ShopModel updateStatus(UUID shopId, ShopStatus status);

    void uploadDocument(UUID shopId, InputStream content, long size, String contentType);

    List<String> getDocumentUrls(UUID shopId);

    void addOrRemoveClientFavoriteShop(UUID shopId, boolean isFavorite, UUID clientId);

    /** Commerces validés de la ville donnée, triés par nom. */
    List<ShopModel> listValidatedByCity(UUID cityId, UUID clientId);
}
