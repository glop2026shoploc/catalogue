package com.glop.catalogue.in.restapi.mapper;

import com.glop.catalogue.domain.model.shop.ProductModel;
import com.glop.catalogue.in.restapi.payload.shop.ProductPayload;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ProductInMapperTest {
    private final ProductInMapper mapper = new ProductInMapper(new ShopInMapperImpl(), "http://catalogue.test/api/catalogue");

    @Test
    void testToPayloadShouldGiveAPermanentLinkToThePhoto() {
        ProductPayload payload = mapper.toPayload(product("abc.webp"));

        assertThat(payload.getName()).isEqualTo("Gaufre");
        assertThat(payload.getImageUrl()).isEqualTo("http://catalogue.test/api/catalogue/images/abc.webp");
    }

    @Test
    void testToPayloadShouldLeaveImageUrlEmptyWithoutPhoto() {
        assertThat(mapper.toPayload(product(null)).getImageUrl()).isNull();
    }

    private static ProductModel product(String imageId) {
        return new ProductModel(UUID.randomUUID(), "Gaufre", 10, new BigDecimal("3.20"), null, 0, imageId);
    }
}
