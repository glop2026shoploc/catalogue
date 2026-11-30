package com.glop.catalogue.out.postgresdb.repository;

import com.glop.catalogue.TestcontainersConfiguration;
import com.glop.catalogue.domain.model.shop.ShopStatus;
import com.glop.catalogue.out.postgresdb.entity.AddressEntity;
import com.glop.catalogue.out.postgresdb.entity.ClientShopFavoriteEntity;
import com.glop.catalogue.out.postgresdb.entity.ShopEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ClientShopFavoriteRepositoryTest {
    @Autowired
    private ShopRepository shopRepository;
    @Autowired
    private ClientShopFavoriteRepository clientShopFavoriteRepository;

    @Test
    void testFindAllByShopIdShouldReturnOnlyFavoritesOfThisShop() {
        ShopEntity shop = shopRepository.save(newShop("11122233300044"));
        ShopEntity other = shopRepository.save(newShop("55566677700088"));
        UUID client = UUID.randomUUID();
        clientShopFavoriteRepository.save(new ClientShopFavoriteEntity(null, shop, client));
        clientShopFavoriteRepository.save(new ClientShopFavoriteEntity(null, other, UUID.randomUUID()));

        List<ClientShopFavoriteEntity> found = clientShopFavoriteRepository.findAllByShop_ShopId(shop.getShopId());

        assertThat(found).extracting(ClientShopFavoriteEntity::getClientId).containsExactly(client);
    }

    private static ShopEntity newShop(String siret) {
        AddressEntity address = new AddressEntity();
        address.setRoad("rue Nationale");
        address.setCityId(UUID.randomUUID());
        ShopEntity shop = new ShopEntity();
        shop.setName("Commerce " + siret);
        shop.setSiretNumber(siret);
        shop.setStatus(ShopStatus.VALIDATED);
        shop.setAddress(address);
        return shop;
    }
}