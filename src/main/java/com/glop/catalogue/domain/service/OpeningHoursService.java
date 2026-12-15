package com.glop.catalogue.domain.service;

import com.glop.catalogue.domain.config.exception.OpeningHoursNotValidException;
import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.domain.port.in.OpeningHoursPortIn;
import com.glop.catalogue.domain.port.out.NotificationPortOut;
import com.glop.catalogue.domain.port.out.OpeningHoursPortOut;
import com.glop.catalogue.domain.port.out.ShopPortOut;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OpeningHoursService implements OpeningHoursPortIn {
    private final OpeningHoursPortOut openingHoursPortOut;
    private final ShopPortOut shopPortOut;
    private final NotificationPortOut notificationPortOut;

    @Override
    public List<OpeningHoursModel> listOpeningHours(UUID shopId) {
        return openingHoursPortOut.findByShopId(shopId);
    }

    @Override
    @Transactional
    public void updateOpeningHours(UUID shopId, List<OpeningHoursModel> openingHours) {
        ShopModel shop = shopPortOut.findById(shopId);
        List<OpeningHoursModel> newHours = openingHours == null ? List.of() : openingHours;
        checkOpeningHours(newHours);

        List<OpeningHoursModel> oldHours = openingHoursPortOut.findByShopId(shopId);
        if (new HashSet<>(oldHours).equals(new HashSet<>(newHours))) {
            return; // aucun changement : pas de mise à jour, pas de notification
        }

        openingHoursPortOut.replaceByShopId(shopId, newHours);

        List<UUID> favoriteClientIds = shopPortOut.findFavoriteClientIds(shopId);
        if (!favoriteClientIds.isEmpty()) {
            notificationPortOut.notifyOpeningHoursUpdated(shop, favoriteClientIds);
        }
    }

    private void checkOpeningHours(List<OpeningHoursModel> hours) {
        List<OpeningHoursModel> sorted = new ArrayList<>(hours);
        sorted.sort(Comparator.comparing(OpeningHoursModel::getDayOfWeek)
                .thenComparing(OpeningHoursModel::getOpenTime));

        OpeningHoursModel previous = null;
        for (OpeningHoursModel current : sorted) {
            if (!current.getCloseTime().isAfter(current.getOpenTime())) {
                throw new OpeningHoursNotValidException("L'heure de fermeture doit être après l'heure d'ouverture (jour "
                        + current.getDayOfWeek() + ").");
            }
            if (previous != null
                    && previous.getDayOfWeek().equals(current.getDayOfWeek())
                    && current.getOpenTime().isBefore(previous.getCloseTime())) {
                throw new OpeningHoursNotValidException("Deux créneaux se chevauchent le jour " + current.getDayOfWeek() + ".");
            }
            previous = current;
        }
    }
}
