package com.glop.catalogue.in.restapi.controller;

import com.glop.catalogue.config.security.AuthenticatedUser;
import com.glop.catalogue.domain.port.in.ProductPortIn;
import com.glop.catalogue.in.restapi.mapper.ProductInMapper;
import com.glop.catalogue.in.restapi.payload.shop.ProductImagePayload;
import com.glop.catalogue.in.restapi.payload.shop.ProductPayload;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class ProductController {
    private final ProductPortIn productPortIn;
    private final ProductInMapper productInMapper;

    @GetMapping("/shops/{shopId}/products")
    @Operation(summary = "Liste les produits vendus par un commerce")
    public List<ProductPayload> listProducts(@PathVariable UUID shopId) {
        return productInMapper.toPayloads(productPortIn.listProducts(shopId));
    }

    @PutMapping(value = "/shops/{shopId}/products/{productId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Ajoute ou remplace la photo d'un produit (JPEG, PNG ou WebP, 4 Mo max)",
            description = "Réservé au commerçant du commerce et aux administrateurs.")
    @PreAuthorize("hasAnyRole('MERCHANT', 'ADMIN')")
    public ProductImagePayload updateImage(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID shopId,
                                           @PathVariable UUID productId, @RequestPart("file") MultipartFile file) throws IOException {
        if ("MERCHANT".equals(user.role()) && !shopId.equals(user.shopId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce produit appartient à un autre commerce.");
        }
        try (InputStream content = file.getInputStream()) {
            String imageId = productPortIn.updateImage(shopId, productId, content, file.getSize(), file.getContentType());
            return new ProductImagePayload(productInMapper.imageUrl(imageId));
        }
    }
}
