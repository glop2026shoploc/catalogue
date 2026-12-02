package com.glop.catalogue.out.notification;

import com.glop.catalogue.domain.model.shop.ShopModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class MockNotificationAdapterOutTest {

    private final MockNotificationAdapterOut adapter = new MockNotificationAdapterOut();

    @Test
    void testNotifyOpeningHoursUpdatedShouldLogOneMessagePerClient(CapturedOutput output) {
        UUID client1 = UUID.randomUUID();
        UUID client2 = UUID.randomUUID();
        ShopModel shop = ShopModel.builder().name("MonCommerce").build();

        adapter.notifyOpeningHoursUpdated(shop, List.of(client1, client2));

        assertThat(output)
                .contains("client " + client1)
                .contains("client " + client2)
                .contains("votre commerçant MonCommerce a changé ses horaires");
    }
}