package com.glop.catalogue.in.restapi.controller;

import com.glop.catalogue.config.security.AuthenticatedUser;
import com.glop.catalogue.domain.port.in.OpeningHoursPortIn;
import com.glop.catalogue.in.restapi.mapper.ShopInMapper;
import com.glop.catalogue.in.restapi.payload.shop.OpeningHoursPayload;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class OpeningHoursController {
    private static final String OWNER = "OWNER";

    private final OpeningHoursPortIn openingHoursPortIn;
    private final ShopInMapper shopInMapper;

    @GetMapping("/shops/{shopId}/opening-hours")
    @Operation(summary = "Liste les horaires d'ouverture d'un commerce")
    public List<OpeningHoursPayload> listOpeningHours(@PathVariable UUID shopId) {
        return shopInMapper.toOpeningHoursPayloads(openingHoursPortIn.listOpeningHours(shopId));
    }

    @PutMapping("/shops/{shopId}/opening-hours")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Modifie les horaires d'un commerce et notifie les clients qui l'ont en favori")
    @PreAuthorize("hasRole('MERCHANT')")
    public void updateOpeningHours(@AuthenticationPrincipal AuthenticatedUser user,
                                   @PathVariable UUID shopId,
                                   @RequestBody List<@Valid OpeningHoursPayload> payload) {
        if (!shopId.equals(user.shopId()) || !OWNER.equals(user.employeeRole())) {
            throw new AccessDeniedException("Seul le propriétaire du commerce peut modifier ses horaires.");
        }
        openingHoursPortIn.updateOpeningHours(shopId, shopInMapper.toOpeningHoursModels(payload));
    }
}
