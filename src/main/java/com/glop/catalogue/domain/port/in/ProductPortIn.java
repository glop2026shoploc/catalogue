package com.glop.catalogue.domain.port.in;

import com.glop.catalogue.domain.model.shop.ProductModel;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;

public interface ProductPortIn {
    List<ProductModel> listProducts(UUID shopId);

    /** Remplace la photo du produit et renvoie l'identifiant de la nouvelle photo. */
    String updateImage(UUID shopId, UUID productId, InputStream content, long size, String contentType);
}
