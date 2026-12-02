package com.glop.catalogue.in.restapi.mapper;

import com.glop.catalogue.domain.model.shop.ProductModel;
import com.glop.catalogue.domain.port.in.ImagePortIn;
import com.glop.catalogue.in.restapi.payload.shop.ProductPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Produits vers l'API REST : le domaine ne connaît que l'identifiant de la photo,
 * le lien temporaire vers Garage n'est calculé qu'ici, pour la réponse.
 */
@Component
@RequiredArgsConstructor
public class ProductInMapper {
    private final ShopInMapper shopInMapper;
    private final ImagePortIn imagePortIn;

    public List<ProductPayload> toPayloads(List<ProductModel> products) {
        return products.stream().map(this::toPayload).toList();
    }

    public ProductPayload toPayload(ProductModel product) {
        ProductPayload payload = shopInMapper.toProductPayload(product);
        payload.setImageUrl(imageUrl(product.getImageId()));
        return payload;
    }

    public String imageUrl(String imageId) {
        return imageId == null ? null : imagePortIn.getDownloadUrl(imageId).toString();
    }
}
