package com.glop.catalogue.domain.service;

import com.glop.catalogue.domain.config.exception.ShopAlreadyExistsException;
import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.domain.config.exception.ShopNotFoundException;
import com.glop.catalogue.domain.model.shop.ShopAddressModel;
import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.domain.model.shop.ShopStatus;
import com.glop.catalogue.domain.port.out.CategoryPortOut;
import com.glop.catalogue.domain.port.out.NotificationPortOut;
import com.glop.catalogue.domain.port.out.FileStorage;
import com.glop.catalogue.domain.port.out.ShopPortOut;
import com.glop.catalogue.domain.config.exception.OpeningHoursNotValidException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalTime;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URL;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShopServiceTest {
    private static final UUID KNOWN_CATEGORY = UUID.randomUUID();
    private static final UUID UNKNOWN_CATEGORY = UUID.randomUUID();
    private static final UUID SHOP_ID = UUID.randomUUID();

    @Mock
    private ShopPortOut shopPortOut;
    @Mock
    private CategoryPortOut categoryPortOut;
    @Mock
    private NotificationPortOut notificationPortOut;

    @Mock
    private FileStorage fileStorage;
    @InjectMocks
    private ShopService shopService;

    private ShopModel shop;

    @BeforeEach
    void setUp() {
        shop = ShopModel.builder()
                .name("MonCommercant")
                .siret("12345678900013")
                .categoryIds(List.of(KNOWN_CATEGORY, UNKNOWN_CATEGORY))
                .address(ShopAddressModel.builder().road("rue de la République").cityId(UUID.randomUUID()).build())
                .build();
    }

    @Test
    void testCreateShouldKeepOnlyKnownCategoriesAndSetWaitingStatus() {
        when(shopPortOut.existsBySiret("12345678900013")).thenReturn(false);
        when(categoryPortOut.findExistingIds(shop.getCategoryIds())).thenReturn(List.of(KNOWN_CATEGORY));
        when(shopPortOut.create(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ShopModel created = shopService.create(shop);

        assertThat(created.getCategoryIds()).containsExactly(KNOWN_CATEGORY);
        assertThat(created.getStatus()).isEqualTo(ShopStatus.WAITING);
    }

    @Test
    void testCreateShouldThrowWhenSiretAlreadyExists() {
        when(shopPortOut.existsBySiret("12345678900013")).thenReturn(true);

        assertThatThrownBy(() -> shopService.create(shop)).isInstanceOf(ShopAlreadyExistsException.class);

        verify(shopPortOut, never()).create(any());
    }

    @Test
    void testCreateWithoutCategoriesShouldNotQueryCategories() {
        shop.setCategoryIds(List.of());
        when(shopPortOut.existsBySiret(any())).thenReturn(false);
        when(shopPortOut.create(any())).thenAnswer(invocation -> invocation.getArgument(0));

        shopService.create(shop);

        verifyNoInteractions(categoryPortOut);
    }

    @Test
    void testUpdateOpeningHoursShouldReplaceAndNotifyFavoriteClients() {
        List<UUID> clientsIds = List.of(UUID.randomUUID(), UUID.randomUUID());

        List<OpeningHoursModel> newHours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("18:00")));

        when(shopPortOut.findById(SHOP_ID)).thenReturn(shop);
        when(shopPortOut.findOpeningHours(SHOP_ID))
                .thenReturn(List.of(new OpeningHoursModel(1, LocalTime.parse("08:00"), LocalTime.parse("17:00"))));
        when(shopPortOut.findFavoriteClientIds(SHOP_ID)).thenReturn(clientsIds);

        shopService.updateOpeningHours(SHOP_ID, newHours);

        verify(shopPortOut).replaceOpeningHours(SHOP_ID, newHours);
        verify(notificationPortOut).notifyOpeningHoursUpdated(shop, clientsIds);
    }

    @Test
    void testUpdateOpeningHoursWithoutFavoritesShouldNotNotify() {
        List<OpeningHoursModel> newHours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("18:00")));

        when(shopPortOut.findOpeningHours(SHOP_ID)).thenReturn(List.of());
        when(shopPortOut.findFavoriteClientIds(SHOP_ID)).thenReturn(List.of());

        shopService.updateOpeningHours(SHOP_ID, newHours);

        verify(shopPortOut).replaceOpeningHours(SHOP_ID, newHours);
        verifyNoInteractions(notificationPortOut);
    }

    @Test
    void testUpdateOpeningHoursWithSameHoursInDifferentOrderShouldDoNothing() {
        OpeningHoursModel monday = new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("12:00"));
        OpeningHoursModel tuesday = new OpeningHoursModel(2, LocalTime.parse("09:00"), LocalTime.parse("18:00"));
        when(shopPortOut.findOpeningHours(SHOP_ID)).thenReturn(List.of(monday, tuesday));

        shopService.updateOpeningHours(SHOP_ID, List.of(tuesday, monday));

        verify(shopPortOut, never()).replaceOpeningHours(any(), any());
        verifyNoInteractions(notificationPortOut);
    }

    @Test
    void testUpdateOpeningHoursWithCloseBeforeOpenShouldThrow() {
        List<OpeningHoursModel> hours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("18:00"), LocalTime.parse("08:00")));

        assertThatThrownBy(() -> shopService.updateOpeningHours(SHOP_ID, hours))
                .isInstanceOf(OpeningHoursNotValidException.class)
                .hasMessage("L'heure de fermeture doit être après l'heure d'ouverture (jour 1).");

        verify(shopPortOut, never()).replaceOpeningHours(any(), any());
        verifyNoInteractions(notificationPortOut);
    }

    @Test
    void testUpdateOpeningHoursWithCloseEqualToOpenShouldThrow() {
        List<OpeningHoursModel> hours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("08:00"), LocalTime.parse("08:00")));

        assertThatThrownBy(() -> shopService.updateOpeningHours(SHOP_ID, hours))
                .isInstanceOf(OpeningHoursNotValidException.class)
                .hasMessage("L'heure de fermeture doit être après l'heure d'ouverture (jour 1).");

        verify(shopPortOut, never()).replaceOpeningHours(any(), any());
    }

    @Test
    void testUpdateOpeningHoursWithOverlappingHoursShouldThrow() {
        List<OpeningHoursModel> hours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("08:00"), LocalTime.parse("13:00")),
                new OpeningHoursModel(1, LocalTime.parse("12:00"), LocalTime.parse("17:00")));

        assertThatThrownBy(() -> shopService.updateOpeningHours(SHOP_ID, hours))
                .isInstanceOf(OpeningHoursNotValidException.class)
                .hasMessage("Deux créneaux se chevauchent le jour 1.");

        verify(shopPortOut, never()).replaceOpeningHours(any(), any());
    }

    @Test
    void testUpdateOpeningHoursWithLunchBreakShouldBeAccepted() {
        List<OpeningHoursModel> hours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("14:00"), LocalTime.parse("18:00")),
                new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("12:00")));

        when(shopPortOut.findOpeningHours(SHOP_ID)).thenReturn(List.of());
        when(shopPortOut.findFavoriteClientIds(SHOP_ID)).thenReturn(List.of());

        shopService.updateOpeningHours(SHOP_ID, hours);

        verify(shopPortOut).replaceOpeningHours(SHOP_ID, hours);
    }

    @Test
    void testUpdateOpeningHoursWithNullShouldClearHours() {
        when(shopPortOut.findOpeningHours(SHOP_ID))
                .thenReturn(List.of(new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("18:00"))));
        when(shopPortOut.findFavoriteClientIds(SHOP_ID)).thenReturn(List.of());

        shopService.updateOpeningHours(SHOP_ID, null);

        verify(shopPortOut).replaceOpeningHours(SHOP_ID, List.of());
    }
    @Test
    void testGetValidatedShopShouldReturnValidatedShop() {
        UUID shopId = UUID.randomUUID();
        shop.setStatus(ShopStatus.VALIDATED);
        when(shopPortOut.findById(shopId)).thenReturn(shop);

        assertThat(shopService.getValidatedShop(shopId)).isEqualTo(shop);
    }

    @Test
    void testGetValidatedShopShouldThrowWhenShopIsNotValidated() {
        UUID shopId = UUID.randomUUID();
        shop.setStatus(ShopStatus.WAITING);
        when(shopPortOut.findById(shopId)).thenReturn(shop);

        assertThatThrownBy(() -> shopService.getValidatedShop(shopId)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void testGetValidatedShopShouldThrowWhenShopDoesNotExist() {
        UUID shopId = UUID.randomUUID();
        when(shopPortOut.findById(shopId)).thenReturn(null);

        assertThatThrownBy(() -> shopService.getValidatedShop(shopId)).isInstanceOf(ResponseStatusException.class);
    }


    @Test
    void testListWaitingShouldReturnWaitingShops() {
        when(shopPortOut.findByStatus(ShopStatus.WAITING)).thenReturn(List.of(shop));

        List<ShopModel> result = shopService.listWaiting();

        assertThat(result).containsExactly(shop);
    }

    @Test
    void testUpdateStatusShouldThrowWhenNewStatusIsWaiting() {
        UUID shopId = UUID.randomUUID();

        assertThatThrownBy(() -> shopService.updateStatus(shopId, ShopStatus.WAITING))
                .isInstanceOf(ResponseStatusException.class);

        verify(shopPortOut, never()).updateStatus(any(), any());
    }

    @Test
    void testUpdateStatusShouldThrowWhenShopNotFound() {
        UUID shopId = UUID.randomUUID();
        when(shopPortOut.findById(shopId)).thenReturn(null);

        assertThatThrownBy(() -> shopService.updateStatus(shopId, ShopStatus.VALIDATED))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Commerce introuvable.");

        verify(shopPortOut, never()).updateStatus(any(), any());
    }

    @Test
    void testUpdateStatusShouldThrowWhenAlreadyValidatedOrRejected() {
        UUID shopId = UUID.randomUUID();
        shop.setStatus(ShopStatus.REJECTED);
        when(shopPortOut.findById(shopId)).thenReturn(shop);

        assertThatThrownBy(() -> shopService.updateStatus(shopId, ShopStatus.VALIDATED))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("déjà été validé ou refusé");

        verify(shopPortOut, never()).updateStatus(any(), any());
    }

    @Test
    void testUpdateStatusShouldSaveNewStatus() {
        UUID shopId = UUID.randomUUID();
        shop.setStatus(ShopStatus.WAITING);
        when(shopPortOut.findById(shopId)).thenReturn(shop);

        shopService.updateStatus(shopId, ShopStatus.VALIDATED);

        verify(shopPortOut).updateStatus(shopId, ShopStatus.VALIDATED);
    }

    @Test
    void testUploadDocumentShouldStoreFileInShopFolder() {
        UUID shopId = UUID.randomUUID();
        InputStream content = new ByteArrayInputStream(new byte[10]);
        when(shopPortOut.findById(shopId)).thenReturn(shop);

        shopService.uploadDocument(shopId, content, 10, "application/pdf");

        verify(fileStorage).upload(startsWith("shops/" + shopId + "/documents/"), eq(content), eq(10L), eq("application/pdf"));
    }

    @Test
    void testUploadDocumentShouldThrowWhenTypeIsNotAllowed() {
        UUID shopId = UUID.randomUUID();
        InputStream content = new ByteArrayInputStream(new byte[10]);

        assertThatThrownBy(() -> shopService.uploadDocument(shopId, content, 10, "text/plain"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("PDF, un JPEG ou un PNG");

        verifyNoInteractions(fileStorage);
    }

    @Test
    void testUploadDocumentShouldThrowWhenFileIsTooBig() {
        UUID shopId = UUID.randomUUID();
        InputStream content = new ByteArrayInputStream(new byte[10]);

        assertThatThrownBy(() -> shopService.uploadDocument(shopId, content, 5 * 1024 * 1024, "application/pdf"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("4 Mo");

        verifyNoInteractions(fileStorage);
    }

    @Test
    void testUploadDocumentShouldThrowWhenShopNotFound() {
        UUID shopId = UUID.randomUUID();
        InputStream content = new ByteArrayInputStream(new byte[10]);
        when(shopPortOut.findById(shopId)).thenReturn(null);

        assertThatThrownBy(() -> shopService.uploadDocument(shopId, content, 10, "application/pdf"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Commerce introuvable.");

        verify(fileStorage, never()).upload(any(), any(), anyLong(), any());
    }

    @Test
    void testGetDocumentUrlsShouldReturnOneLinkPerFile() throws Exception {
        UUID shopId = UUID.randomUUID();
        String key = "shops/" + shopId + "/documents/kbis.pdf";
        when(shopPortOut.findById(shopId)).thenReturn(shop);
        when(fileStorage.list("shops/" + shopId + "/documents/")).thenReturn(List.of(key));
        when(fileStorage.presignedDownloadUrl(key, Duration.ofMinutes(10))).thenReturn(new URL("http://garage/kbis.pdf"));

        List<String> result = shopService.getDocumentUrls(shopId);

        assertThat(result).containsExactly("http://garage/kbis.pdf");
    }

    @Test
    void testGetDocumentUrlsShouldThrowWhenShopNotFound() {
        UUID shopId = UUID.randomUUID();
        when(shopPortOut.findById(shopId)).thenReturn(null);

        assertThatThrownBy(() -> shopService.getDocumentUrls(shopId))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Commerce introuvable.");

        verifyNoInteractions(fileStorage);
    }

    @Test
    void testListValidatedByCityShouldOnlyAskValidatedShops() {
        UUID cityId = UUID.randomUUID();
        when(shopPortOut.findByStatusAndCity(ShopStatus.VALIDATED, cityId)).thenReturn(List.of(shop));

        assertThat(shopService.listValidatedByCity(cityId, null)).containsExactly(shop);
    }

    @Test
    @DisplayName("Marque comme favoris uniquement les commerces mis en favori par le client")
    void testListValidatedByCityShouldFlagClientFavorites() {
        UUID cityId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        ShopModel favoriteShop = ShopModel.builder().shopId(UUID.randomUUID()).name("Favori").build();
        ShopModel otherShop = ShopModel.builder().shopId(UUID.randomUUID()).name("Autre").build();
        when(shopPortOut.findByStatusAndCity(ShopStatus.VALIDATED, cityId)).thenReturn(List.of(favoriteShop, otherShop));
        when(shopPortOut.findFavoriteShopIds(clientId)).thenReturn(Set.of(favoriteShop.getShopId(), UUID.randomUUID()));

        List<ShopModel> shops = shopService.listValidatedByCity(cityId, clientId);

        assertThat(shops).extracting(ShopModel::getName, ShopModel::isFavorite)
                .containsExactly(tuple("Favori", true), tuple("Autre", false));
    }

    @Test
    @DisplayName("Sans client connecté, aucun favori n'est recherché ni marqué")
    void testListValidatedByCityWithoutClientShouldNotLookUpFavorites() {
        UUID cityId = UUID.randomUUID();
        when(shopPortOut.findByStatusAndCity(ShopStatus.VALIDATED, cityId)).thenReturn(List.of(shop));

        List<ShopModel> shops = shopService.listValidatedByCity(cityId, null);

        assertThat(shops).extracting(ShopModel::isFavorite).containsExactly(false);
        verify(shopPortOut, never()).findFavoriteShopIds(any());
    }

    @Test
    @DisplayName("Sans commerce dans la ville, les favoris ne sont pas recherchés")
    void testListValidatedByCityWithNoShopShouldNotLookUpFavorites() {
        UUID cityId = UUID.randomUUID();
        when(shopPortOut.findByStatusAndCity(ShopStatus.VALIDATED, cityId)).thenReturn(List.of());

        assertThat(shopService.listValidatedByCity(cityId, UUID.randomUUID())).isEmpty();
        verify(shopPortOut, never()).findFavoriteShopIds(any());
    }

    @Nested
    @DisplayName("addOrRemoveClientFavoriteShop")
    class Favorite {
        private final UUID shopId = UUID.randomUUID();
        private final UUID clientId = UUID.randomUUID();

        @Test
        @DisplayName("Ajoute le commerce aux favoris quand isFavorite = true")
        void testShouldAddFavoriteWhenIsFavoriteIsTrue() {
            when(shopPortOut.exists(shopId)).thenReturn(true);

            shopService.addOrRemoveClientFavoriteShop(shopId, true, clientId);

            verify(shopPortOut).addToFavorite(shopId, clientId);
            verify(shopPortOut, never()).removeFavorite(any(), any());
        }

        @Test
        @DisplayName("Retire le commerce des favoris quand isFavorite = false")
        void testShouldRemoveFavoriteWhenIsFavoriteIsFalse() {
            when(shopPortOut.exists(shopId)).thenReturn(true);

            shopService.addOrRemoveClientFavoriteShop(shopId, false, clientId);

            verify(shopPortOut).removeFavorite(shopId, clientId);
            verify(shopPortOut, never()).addToFavorite(any(), any());
        }

        @ParameterizedTest(name = "isFavorite = {0}")
        @ValueSource(booleans = {true, false})
        @DisplayName("Lève ShopNotFoundException et ne touche pas aux favoris si le commerce n'existe pas")
        void testShouldThrowWhenShopDoesNotExist(boolean isFavorite) {
            when(shopPortOut.exists(shopId)).thenReturn(false);

            assertThatThrownBy(() -> shopService.addOrRemoveClientFavoriteShop(shopId, isFavorite, clientId))
                    .isInstanceOf(ShopNotFoundException.class);

            verify(shopPortOut, never()).addToFavorite(any(), any());
            verify(shopPortOut, never()).removeFavorite(any(), any());
        }
    }


}
