package com.glop.catalogue.in.restapi.mapper;

import com.glop.catalogue.domain.model.shop.ProductModel;
import com.glop.catalogue.in.restapi.payload.shop.ProductPayload;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Produits vers l'API REST : le domaine ne connaît que l'identifiant de la photo,
 * le lien vers la photo n'est construit qu'ici, pour la réponse.
 */
@Component
public class ProductInMapper {
    private final ShopInMapper shopInMapper;
    private final String publicUrl;

    public ProductInMapper(ShopInMapper shopInMapper, @Value("${app.public-url}") String publicUrl) {
        this.shopInMapper = shopInMapper;
        this.publicUrl = publicUrl;
    }

    public List<ProductPayload> toPayloads(List<ProductModel> products) {
        return products.stream().map(this::toPayload).toList();
    }

    public ProductPayload toPayload(ProductModel product) {
        ProductPayload payload = shopInMapper.toProductPayload(product);
        payload.setImageUrl(imageUrl(product.getImageId()));
        return payload;
    }

    /**
     * Lien permanent vers la photo : GET /images/{id} redirige vers Garage.
     * Null si le produit n'a pas de photo.
     */
    public String imageUrl(String imageId) {
        return imageId == null ? null : publicUrl + "/images/" + imageId;
    }
}
