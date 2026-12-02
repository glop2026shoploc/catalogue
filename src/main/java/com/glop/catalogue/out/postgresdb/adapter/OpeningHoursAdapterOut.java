package com.glop.catalogue.out.postgresdb.adapter;

import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.domain.port.out.OpeningHoursPortOut;
import com.glop.catalogue.out.postgresdb.entity.OpeningHoursEntity;
import com.glop.catalogue.out.postgresdb.entity.ShopEntity;
import com.glop.catalogue.out.postgresdb.mapper.ShopOutMapper;
import com.glop.catalogue.out.postgresdb.repository.OpeningHoursRepository;
import com.glop.catalogue.out.postgresdb.repository.ShopRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OpeningHoursAdapterOut implements OpeningHoursPortOut {
    private final OpeningHoursRepository openingHoursRepository;
    private final ShopOutMapper shopOutMapper;
    private final ShopRepository shopRepository;

    @Override
    public List<OpeningHoursModel> findByShopId(UUID shopId) {
        return shopOutMapper.toOpeningHoursModels(openingHoursRepository.findByShopShopIdOrderByDayOfWeekAscOpenTimeAsc(shopId));
    }

    @Override
    public void replaceByShopId(UUID shopId, List<OpeningHoursModel> openingHours) {
        openingHoursRepository.deleteAll(openingHoursRepository.findByShopShopIdOrderByDayOfWeekAscOpenTimeAsc(shopId));
        openingHoursRepository.flush();

        ShopEntity shop = shopRepository.findByShopId(shopId);
        for (OpeningHoursModel model : openingHours) {
            OpeningHoursEntity entity = shopOutMapper.toOpeningHoursEntity(model);
            entity.setShop(shop);
            openingHoursRepository.save(entity);
        }
    }
}
