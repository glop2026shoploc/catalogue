package com.glop.catalogue.domain.service;

import com.glop.catalogue.domain.model.shop.ProductModel;
import com.glop.catalogue.domain.port.in.ImagePortIn;
import com.glop.catalogue.domain.port.out.ProductPortOut;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock
    private ProductPortOut productPortOut;
    @Mock
    private ImagePortIn imagePortIn;
    @InjectMocks
    private ProductService productService;

    private final UUID shopId = UUID.randomUUID();
    private final UUID productId = UUID.randomUUID();
    private final InputStream photo = new ByteArrayInputStream(new byte[]{1, 2, 3});

    @Test
    void testListProductsShouldReturnProductsFromPort() {
        List<ProductModel> products = List.of(new ProductModel(UUID.randomUUID(), "Café allongé", 40, new BigDecimal("2.50"), 25, 0, null));
        when(productPortOut.findByShopId(shopId)).thenReturn(products);

        assertThat(productService.listProducts(shopId)).isEqualTo(products);
    }

    @Test
    void testUpdateImageShouldStoreThePhotoAndLinkItToTheProduct() {
        when(productPortOut.existsInShop(productId, shopId)).thenReturn(true);
        when(imagePortIn.upload(photo, 3, "image/webp")).thenReturn("abc.webp");

        String imageId = productService.updateImage(shopId, productId, photo, 3, "image/webp");

        assertThat(imageId).isEqualTo("abc.webp");
        verify(productPortOut).updateImage(productId, "abc.webp");
    }

    @Test
    void testUpdateImageShouldRejectNonImageFiles() {
        assertThatThrownBy(() -> productService.updateImage(shopId, productId, photo, 3, "application/pdf"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("JPEG, un PNG ou un WebP");
        verify(imagePortIn, never()).upload(any(), anyLong(), anyString());
    }

    @Test
    void testUpdateImageShouldRejectTooLargeFiles() {
        assertThatThrownBy(() -> productService.updateImage(shopId, productId, photo, 5L * 1024 * 1024, "image/png"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("4 Mo");
    }

    @Test
    void testUpdateImageShouldRejectProductOfAnotherShop() {
        when(productPortOut.existsInShop(productId, shopId)).thenReturn(false);

        assertThatThrownBy(() -> productService.updateImage(shopId, productId, photo, 3, "image/png"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("n'existe pas dans ce commerce");
        verify(imagePortIn, never()).upload(any(), anyLong(), anyString());
    }
}
