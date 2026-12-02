package com.glop.catalogue.out.postgresdb.adapter;

import com.glop.catalogue.domain.model.shop.ShopAddressModel;
import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.domain.model.shop.ShopStatus;
import com.glop.catalogue.domain.model.shop.CategoryModel;
import com.glop.catalogue.out.postgresdb.entity.CategoryEntity;
import com.glop.catalogue.out.postgresdb.entity.ClientShopFavoriteEntity;
import com.glop.catalogue.out.postgresdb.entity.ShopEntity;
import com.glop.catalogue.out.postgresdb.mapper.ShopOutMapperImpl;
import com.glop.catalogue.out.postgresdb.repository.CategoryRepository;
import com.glop.catalogue.out.postgresdb.repository.ClientShopFavoriteRepository;
import com.glop.catalogue.out.postgresdb.repository.ShopRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShopAdapterOutTest {
    private static final UUID CATEGORY_ID = UUID.randomUUID();
    private static final UUID CITY_ID = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();

    @Mock
    private ShopRepository shopRepository;

    @Mock
    private ClientShopFavoriteRepository clientShopFavoriteRepository;

    @Mock
    private CategoryRepository categoryRepository;

    private ShopAdapterOut adapter;

    @BeforeEach
    void setUp() {
        adapter = new ShopAdapterOut(shopRepository, clientShopFavoriteRepository,categoryRepository,
                new ShopOutMapperImpl(new com.glop.catalogue.out.postgresdb.mapper.AddressOutMapperImpl()));
    }

    private static ShopModel shop(UUID categoryId) {
        return ShopModel.builder()
                .name("MonCommerce")
                .siret("12345678900013")
                .status(ShopStatus.WAITING)
                .category(categoryId == null ? null : new CategoryModel(categoryId, "Boulangerie"))
                .address(ShopAddressModel.builder().road("rue de la République").number("12").cityId(CITY_ID).build())
                .build();
    }

    @Test
    void testExistsBySiretShouldAskRepository() {
        when(shopRepository.existsBySiretNumber("12345678900013")).thenReturn(true);

        assertThat(adapter.existsBySiret("12345678900013")).isTrue();
    }

    @Test
    void testCreateShouldSaveShopWithCategoryAndAddress() {
        CategoryEntity category = new CategoryEntity();
        category.setCategoryId(CATEGORY_ID);
        category.setName("Boulangerie");
        when(categoryRepository.getReferenceById(CATEGORY_ID)).thenReturn(category);
        when(shopRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ShopModel created = adapter.create(shop(CATEGORY_ID));

        ArgumentCaptor<ShopEntity> captor = ArgumentCaptor.forClass(ShopEntity.class);
        verify(shopRepository).saveAndFlush(captor.capture());
        ShopEntity saved = captor.getValue();
        assertThat(saved.getSiretNumber()).isEqualTo("12345678900013");
        assertThat(saved.getAddress().getCityId()).isEqualTo(CITY_ID);
        assertThat(saved.getCategory()).isEqualTo(category);
        assertThat(created.getCategory().getCategoryId()).isEqualTo(CATEGORY_ID);
        assertThat(created.getAddress().getRoad()).isEqualTo("rue de la République");
    }

    @Test
    void testFindValidatedShopsReturnsMappedShop() {
        ShopEntity entity = new ShopEntity();
        entity.setShopId(UUID.randomUUID());
        entity.setName("MonCommerce");
        entity.setSiretNumber("12345678900013");
        entity.setStatus(ShopStatus.VALIDATED);
        entity.setCategory(categoryEntity());
        when(shopRepository.findByStatusOrderByNameAsc(ShopStatus.VALIDATED)).thenReturn(List.of(entity));

        List<ShopModel> result = adapter.findAllValidated();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getCategory().getCategoryId()).isEqualTo(CATEGORY_ID);
        verify(shopRepository).findByStatusOrderByNameAsc(ShopStatus.VALIDATED);
    }

    @Test
    void testFindValidatedByCategoryUsesCategoryId() {
        when(shopRepository.findByStatusAndCategory_CategoryIdOrderByNameAsc(ShopStatus.VALIDATED, CATEGORY_ID))
                .thenReturn(List.of());

        assertThat(adapter.findValidatedByCategoryId(CATEGORY_ID)).isEmpty();
        verify(shopRepository).findByStatusAndCategory_CategoryIdOrderByNameAsc(ShopStatus.VALIDATED, CATEGORY_ID);
    }

    private static CategoryEntity categoryEntity() {
        CategoryEntity category = new CategoryEntity();
        category.setCategoryId(CATEGORY_ID);
        category.setName("Boulangerie");
        return category;
    }

    @Test
    void testFindFavoriteClientIdsShouldReturnClientsIds() {
        UUID client1 = UUID.randomUUID();
        UUID client2 = UUID.randomUUID();
        when(clientShopFavoriteRepository.findAllByShop_ShopId(SHOP_ID)).thenReturn(List.of(
                new ClientShopFavoriteEntity(null, null, client1),
                new ClientShopFavoriteEntity(null, null, client2)));

        assertThat(adapter.findFavoriteClientIds(SHOP_ID)).containsExactly(client1, client2);
    }

    @Test
    void testFindByIdShouldReturnShopFromRepository() {
        UUID shopId = UUID.randomUUID();
        ShopEntity entity = new ShopEntity();
        entity.setShopId(shopId);
        entity.setName("MonCommerce");
        when(shopRepository.findByShopId(shopId)).thenReturn(entity);

        ShopModel result = adapter.findById(shopId);

        assertThat(result.getShopId()).isEqualTo(shopId);
        assertThat(result.getName()).isEqualTo("MonCommerce");
    }

    @Test
    void testFindByStatusShouldReturnShopsWithThisStatus() {
        ShopEntity entity = new ShopEntity();
        entity.setName("MonCommerce");
        entity.setStatus(ShopStatus.WAITING);
        when(shopRepository.findByStatus(ShopStatus.WAITING)).thenReturn(List.of(entity));

        List<ShopModel> result = adapter.findByStatus(ShopStatus.WAITING);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("MonCommerce");
    }

    @Test
    void testUpdateStatusShouldSaveShopWithNewStatus() {
        UUID shopId = UUID.randomUUID();
        ShopEntity entity = new ShopEntity();
        entity.setShopId(shopId);
        entity.setStatus(ShopStatus.WAITING);
        when(shopRepository.findByShopId(shopId)).thenReturn(entity);
        when(shopRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ShopModel result = adapter.updateStatus(shopId, ShopStatus.VALIDATED);

        assertThat(entity.getStatus()).isEqualTo(ShopStatus.VALIDATED);
        assertThat(result.getStatus()).isEqualTo(ShopStatus.VALIDATED);
    }

    @Test
    void testFindByStatusAndCityShouldMapShopsFromRepository() {
        ShopEntity entity = new ShopEntity();
        entity.setName("MonCommerce");
        entity.setStatus(ShopStatus.VALIDATED);
        when(shopRepository.findByStatusAndAddressCityIdOrderByNameAsc(ShopStatus.VALIDATED, CITY_ID))
                .thenReturn(List.of(entity));

        List<ShopModel> shops = adapter.findByStatusAndCity(ShopStatus.VALIDATED, CITY_ID);

        assertThat(shops).extracting(ShopModel::getName).containsExactly("MonCommerce");
        assertThat(shops).extracting(ShopModel::isFavorite).containsExactly(false);
    }

    @Test
    void testFindFavoriteShopIdsShouldAskRepository() {
        UUID clientId = UUID.randomUUID();
        UUID shopId = UUID.randomUUID();
        when(clientShopFavoriteRepository.findShopIdsByClientId(clientId)).thenReturn(Set.of(shopId));

        assertThat(adapter.findFavoriteShopIds(clientId)).containsExactly(shopId);
    }

    @Test
    @DisplayName("Add Favorite (Single).")
    void testAddFavoriteShouldCallSave() {
        UUID shopId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        ShopEntity shopEntity = new ShopEntity();
        shopEntity.setShopId(shopId);
        when(shopRepository.findById(any())).thenReturn(Optional.of(shopEntity));

        adapter.addToFavorite(shopId, clientId);

        verify(clientShopFavoriteRepository).save(argThat(fav ->
                fav.getClientId().equals(clientId)
                        && fav.getShop().getShopId().equals(shopId)));
    }

    @Test
    @DisplayName("Remove Favorite (Single).")
    void testRemoveFavoriteShouldCallDelete() {
        UUID shopId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();

        adapter.removeFavorite(shopId, clientId);

        verify(clientShopFavoriteRepository).deleteByClientIdAndShop_ShopId(clientId, shopId);
    }
}