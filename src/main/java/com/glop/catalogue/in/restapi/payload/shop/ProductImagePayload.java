package com.glop.catalogue.in.restapi.payload.shop;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "ProductImage", description = "Photo d'un produit")
public record ProductImagePayload(
        @Schema(description = "Lien temporaire (10 min) vers la photo") String imageUrl
) {
}
