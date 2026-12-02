package com.glop.catalogue.domain.port.out;

import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.domain.model.shop.ShopStatus;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface ShopPortOut {
    boolean existsBySiret(String siret);

    /** Enregistre le magasin, son adresse et ses catégories. */
    ShopModel create(ShopModel shop);
    List<ShopModel> findAllValidated();
    List<ShopModel> findValidatedByCategoryId(UUID categoryId);

    List<ShopModel> findByStatus(ShopStatus status);

    ShopModel findById(UUID shopId);

    ShopModel updateStatus(UUID shopId, ShopStatus status);

    void addToFavorite(UUID shopId, UUID clientId);

    boolean exists(UUID shopId);

    List<UUID> findFavoriteClientIds(UUID shopId);

    void removeFavorite(UUID shopId, UUID clientId);

    /** Identifiants des commerces mis en favori par le client. */
    Set<UUID> findFavoriteShopIds(UUID clientId);

    /** Commerces du statut donné situés dans la ville, triés par nom. */
    List<ShopModel> findByStatusAndCity(ShopStatus status, UUID cityId);
}
