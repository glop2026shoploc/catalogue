package com.glop.catalogue.domain.service;

import com.glop.catalogue.domain.model.shop.ProductModel;
import com.glop.catalogue.domain.port.in.ImagePortIn;
import com.glop.catalogue.domain.port.in.ProductPortIn;
import com.glop.catalogue.domain.port.out.ProductPortOut;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService implements ProductPortIn {
    private static final Set<String> IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final long MAX_IMAGE_SIZE = 4L * 1024 * 1024;

    private final ProductPortOut productPortOut;
    private final ImagePortIn imagePortIn;

    @Override
    public List<ProductModel> listProducts(UUID shopId) {
        return productPortOut.findByShopId(shopId);
    }

    @Override
    @Transactional
    public String updateImage(UUID shopId, UUID productId, InputStream content, long size, String contentType) {
        if (!IMAGE_TYPES.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La photo doit être un JPEG, un PNG ou un WebP.");
        }
        if (size > MAX_IMAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La photo ne doit pas dépasser 4 Mo.");
        }
        if (!productPortOut.existsInShop(productId, shopId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ce produit n'existe pas dans ce commerce.");
        }
        String imageId = imagePortIn.upload(content, size, contentType);
        productPortOut.updateImage(productId, imageId);
        return imageId;
    }
}
