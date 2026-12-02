package com.glop.catalogue.domain.service;

import com.glop.catalogue.domain.config.exception.OpeningHoursNotValidException;
import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.domain.port.out.NotificationPortOut;
import com.glop.catalogue.domain.port.out.OpeningHoursPortOut;
import com.glop.catalogue.domain.port.out.ShopPortOut;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OpeningHoursServiceTest {
    private static final UUID SHOP_ID = UUID.randomUUID();

    @Mock
    private OpeningHoursPortOut openingHoursPortOut;
    @Mock
    private ShopPortOut shopPortOut;
    @Mock
    private NotificationPortOut notificationPortOut;
    @InjectMocks
    private OpeningHoursService openingHoursService;

    @Test
    void testListOpeningHoursShouldReturnOpeningHoursFromPort() {
        UUID shopId = UUID.randomUUID();
        List<OpeningHoursModel> openingHours = List.of(new OpeningHoursModel(1, LocalTime.of(8, 0), LocalTime.of(12, 30)));
        when(openingHoursPortOut.findByShopId(shopId)).thenReturn(openingHours);

        assertThat(openingHoursService.listOpeningHours(shopId)).isEqualTo(openingHours);
    }

    @Test
    void testUpdateOpeningHoursShouldReplaceAndNotifyFavoriteClients() {
        ShopModel shop = ShopModel.builder().name("MonCommerce").build();
        List<UUID> clientsIds = List.of(UUID.randomUUID(), UUID.randomUUID());

        List<OpeningHoursModel> newHours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("18:00")));

        when(shopPortOut.findById(SHOP_ID)).thenReturn(shop);
        when(openingHoursPortOut.findByShopId(SHOP_ID))
                .thenReturn(List.of(new OpeningHoursModel(1, LocalTime.parse("08:00"), LocalTime.parse("17:00"))));
        when(shopPortOut.findFavoriteClientIds(SHOP_ID)).thenReturn(clientsIds);

        openingHoursService.updateOpeningHours(SHOP_ID, newHours);

        verify(openingHoursPortOut).replaceByShopId(SHOP_ID, newHours);
        verify(notificationPortOut).notifyOpeningHoursUpdated(shop, clientsIds);
    }

    @Test
    void testUpdateOpeningHoursWithoutFavoritesShouldNotNotify() {
        List<OpeningHoursModel> newHours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("18:00")));

        when(openingHoursPortOut.findByShopId(SHOP_ID)).thenReturn(List.of());
        when(shopPortOut.findFavoriteClientIds(SHOP_ID)).thenReturn(List.of());

        openingHoursService.updateOpeningHours(SHOP_ID, newHours);

        verify(openingHoursPortOut).replaceByShopId(SHOP_ID, newHours);
        verifyNoInteractions(notificationPortOut);
    }

    @Test
    void testUpdateOpeningHoursWithSameHoursInDifferentOrderShouldDoNothing() {
        OpeningHoursModel monday = new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("12:00"));
        OpeningHoursModel tuesday = new OpeningHoursModel(2, LocalTime.parse("09:00"), LocalTime.parse("18:00"));
        when(openingHoursPortOut.findByShopId(SHOP_ID)).thenReturn(List.of(monday, tuesday));

        openingHoursService.updateOpeningHours(SHOP_ID, List.of(tuesday, monday));

        verify(openingHoursPortOut, never()).replaceByShopId(any(), any());
        verifyNoInteractions(notificationPortOut);
    }

    @Test
    void testUpdateOpeningHoursWithCloseBeforeOpenShouldThrow() {
        List<OpeningHoursModel> hours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("18:00"), LocalTime.parse("08:00")));

        assertThatThrownBy(() -> openingHoursService.updateOpeningHours(SHOP_ID, hours))
                .isInstanceOf(OpeningHoursNotValidException.class)
                .hasMessage("L'heure de fermeture doit être après l'heure d'ouverture (jour 1).");

        verify(openingHoursPortOut, never()).replaceByShopId(any(), any());
        verifyNoInteractions(notificationPortOut);
    }

    @Test
    void testUpdateOpeningHoursWithCloseEqualToOpenShouldThrow() {
        List<OpeningHoursModel> hours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("08:00"), LocalTime.parse("08:00")));

        assertThatThrownBy(() -> openingHoursService.updateOpeningHours(SHOP_ID, hours))
                .isInstanceOf(OpeningHoursNotValidException.class)
                .hasMessage("L'heure de fermeture doit être après l'heure d'ouverture (jour 1).");

        verify(openingHoursPortOut, never()).replaceByShopId(any(), any());
    }

    @Test
    void testUpdateOpeningHoursWithOverlappingHoursShouldThrow() {
        List<OpeningHoursModel> hours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("08:00"), LocalTime.parse("13:00")),
                new OpeningHoursModel(1, LocalTime.parse("12:00"), LocalTime.parse("17:00")));

        assertThatThrownBy(() -> openingHoursService.updateOpeningHours(SHOP_ID, hours))
                .isInstanceOf(OpeningHoursNotValidException.class)
                .hasMessage("Deux créneaux se chevauchent le jour 1.");

        verify(openingHoursPortOut, never()).replaceByShopId(any(), any());
    }

    @Test
    void testUpdateOpeningHoursWithLunchBreakShouldBeAccepted() {
        List<OpeningHoursModel> hours = List.of(
                new OpeningHoursModel(1, LocalTime.parse("14:00"), LocalTime.parse("18:00")),
                new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("12:00")));

        when(openingHoursPortOut.findByShopId(SHOP_ID)).thenReturn(List.of());
        when(shopPortOut.findFavoriteClientIds(SHOP_ID)).thenReturn(List.of());

        openingHoursService.updateOpeningHours(SHOP_ID, hours);

        verify(openingHoursPortOut).replaceByShopId(SHOP_ID, hours);
    }

    @Test
    void testUpdateOpeningHoursWithNullShouldClearHours() {
        when(openingHoursPortOut.findByShopId(SHOP_ID))
                .thenReturn(List.of(new OpeningHoursModel(1, LocalTime.parse("09:00"), LocalTime.parse("18:00"))));
        when(shopPortOut.findFavoriteClientIds(SHOP_ID)).thenReturn(List.of());

        openingHoursService.updateOpeningHours(SHOP_ID, null);

        verify(openingHoursPortOut).replaceByShopId(SHOP_ID, List.of());
    }
}
