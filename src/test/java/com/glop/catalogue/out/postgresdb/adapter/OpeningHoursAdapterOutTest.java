package com.glop.catalogue.out.postgresdb.adapter;

import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.out.postgresdb.entity.OpeningHoursEntity;
import com.glop.catalogue.out.postgresdb.entity.ShopEntity;
import com.glop.catalogue.out.postgresdb.mapper.AddressOutMapperImpl;
import com.glop.catalogue.out.postgresdb.mapper.ShopOutMapperImpl;
import com.glop.catalogue.out.postgresdb.repository.OpeningHoursRepository;
import com.glop.catalogue.out.postgresdb.repository.ShopRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OpeningHoursAdapterOutTest {
    private static final UUID SHOP_ID = UUID.randomUUID();

    @Mock
    private OpeningHoursRepository openingHoursRepository;
    @Mock
    private ShopRepository shopRepository;

    private OpeningHoursAdapterOut adapter;

    @BeforeEach
    void setUp() {
        adapter = new OpeningHoursAdapterOut(openingHoursRepository, new ShopOutMapperImpl(new AddressOutMapperImpl()), shopRepository);
    }

    @Test
    void testFindByShopIdShouldReturnOpeningHoursOfShop() {
        UUID shopId = UUID.randomUUID();
        OpeningHoursEntity hours = new OpeningHoursEntity();
        hours.setDayOfWeek(1);
        hours.setOpenTime(LocalTime.of(8, 0));
        hours.setCloseTime(LocalTime.of(12, 30));
        when(openingHoursRepository.findByShopShopIdOrderByDayOfWeekAscOpenTimeAsc(shopId)).thenReturn(List.of(hours));

        List<OpeningHoursModel> result = adapter.findByShopId(shopId);

        assertThat(result).containsExactly(new OpeningHoursModel(1, LocalTime.of(8, 0), LocalTime.of(12, 30)));
    }

    private static OpeningHoursEntity openingHoursEntity(int day, String open, String close) {
        OpeningHoursEntity openingHoursEntity = new OpeningHoursEntity();
        openingHoursEntity.setDayOfWeek(day);
        openingHoursEntity.setOpenTime(LocalTime.parse(open));
        openingHoursEntity.setCloseTime(LocalTime.parse(close));
        return openingHoursEntity;
    }

    /** Test généré par IA **/
    @Test
    void testReplaceByShopIdShouldDeleteOldThenSaveNewLinkedToShop() {
        ShopEntity shopEntity = new ShopEntity();
        shopEntity.setShopId(SHOP_ID);
        List<OpeningHoursEntity> oldHours = List.of(openingHoursEntity(1, "08:00", "12:00"));
        when(openingHoursRepository.findByShopShopIdOrderByDayOfWeekAscOpenTimeAsc(SHOP_ID)).thenReturn(oldHours);
        when(shopRepository.findByShopId(SHOP_ID)).thenReturn(shopEntity);

        adapter.replaceByShopId(SHOP_ID, List.of(new OpeningHoursModel(2, LocalTime.of(9, 0), LocalTime.of(18, 0))));

        InOrder inOrder = inOrder(openingHoursRepository);
        inOrder.verify(openingHoursRepository).deleteAll(oldHours);
        inOrder.verify(openingHoursRepository).flush();
        ArgumentCaptor<OpeningHoursEntity> captor = ArgumentCaptor.forClass(OpeningHoursEntity.class);
        inOrder.verify(openingHoursRepository).save(captor.capture());

        OpeningHoursEntity saved = captor.getValue();
        assertThat(saved.getShop()).isSameAs(shopEntity);
        assertThat(saved.getDayOfWeek()).isEqualTo(2);
        assertThat(saved.getOpenTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(saved.getCloseTime()).isEqualTo(LocalTime.of(18, 0));
        assertThat(saved.getOpeningHoursId()).isNull();
    }
}
