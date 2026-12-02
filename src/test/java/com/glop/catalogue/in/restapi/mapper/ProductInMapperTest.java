package com.glop.catalogue.in.restapi.mapper;

import com.glop.catalogue.domain.model.shop.ProductModel;
import com.glop.catalogue.domain.port.in.ImagePortIn;
import com.glop.catalogue.in.restapi.payload.shop.ProductPayload;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.net.URI;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductInMapperTest {
    @Mock
    private ImagePortIn imagePortIn;

    @Test
    void testToPayloadShouldGiveALinkToThePhoto() throws Exception {
        when(imagePortIn.getDownloadUrl("abc.webp")).thenReturn(URI.create("http://garage/images/abc.webp").toURL());
        ProductInMapper mapper = new ProductInMapper(new ShopInMapperImpl(), imagePortIn);

        ProductPayload payload = mapper.toPayload(product("abc.webp"));

        assertThat(payload.getName()).isEqualTo("Gaufre");
        assertThat(payload.getImageUrl()).isEqualTo("http://garage/images/abc.webp");
    }

    @Test
    void testToPayloadShouldLeaveImageUrlEmptyWithoutPhoto() {
        ProductInMapper mapper = new ProductInMapper(new ShopInMapperImpl(), imagePortIn);

        assertThat(mapper.toPayload(product(null)).getImageUrl()).isNull();
        verify(imagePortIn, never()).getDownloadUrl(any());
    }

    private static ProductModel product(String imageId) {
        return new ProductModel(UUID.randomUUID(), "Gaufre", 10, new BigDecimal("3.20"), null, 0, imageId);
    }
}
