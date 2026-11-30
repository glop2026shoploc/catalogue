package com.glop.catalogue.in.restapi.controller;

import com.glop.catalogue.domain.model.shop.ShopStatus;
import com.glop.catalogue.config.security.AuthenticatedUser;
import com.glop.catalogue.domain.port.in.ShopPortIn;
import com.glop.catalogue.in.restapi.mapper.ShopInMapper;
import com.glop.catalogue.in.restapi.payload.shop.OpeningHoursPayload;
import com.glop.catalogue.in.restapi.payload.shop.ShopCreationPayload;
import com.glop.catalogue.in.restapi.payload.shop.ShopPayload;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/shops")
@RequiredArgsConstructor
public class ShopController {
    private static final String OWNER = "OWNER";

    private final ShopPortIn shopPortIn;
    private final ShopInMapper shopInMapper;

    /** Called par le service users à l'inscription d'un commerçant. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crée un commerce en attente de validation")
    public ShopPayload create(@Valid @RequestBody ShopCreationPayload payload) {
        return shopInMapper.toShopPayload(shopPortIn.create(shopInMapper.toShopModel(payload)));
    }

    @GetMapping("/{shopId}")
    @Operation(summary = "Donne la fiche d'un commerce validé")
    public ShopPayload getShop(@PathVariable UUID shopId) {
        return shopInMapper.toShopPayload(shopPortIn.getValidatedShop(shopId));
    }

    @GetMapping("/admin/waiting")
    @Operation(summary = "Liste les commerces en attente de validation")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ShopPayload> listWaiting() {
        return shopInMapper.toShopPayloads(shopPortIn.listWaiting());
    }

    @PatchMapping("/admin/{shopId}/status")
    @Operation(summary = "Accepte ou refuse un commerce en attente")
    @PreAuthorize("hasRole('ADMIN')")
    public ShopPayload updateStatus(@PathVariable UUID shopId, @RequestParam ShopStatus status) {
        return shopInMapper.toShopPayload(shopPortIn.updateStatus(shopId, status));
    }

    @PostMapping(value = "/{shopId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajoute une pièce justificative au commerce")
    @PreAuthorize("hasRole('MERCHANT')")
    public void uploadDocument(@PathVariable UUID shopId, @RequestPart("file") MultipartFile file) throws IOException {
        try (InputStream content = file.getInputStream()) {
            shopPortIn.uploadDocument(shopId, content, file.getSize(), file.getContentType());
        }
    }

    @GetMapping("/admin/{shopId}/documents")
    @Operation(summary = "Donne les liens des pièces justificatives, valables 10 minutes")
    @PreAuthorize("hasRole('ADMIN')")
    public List<String> getDocumentUrls(@PathVariable UUID shopId) {
        return shopPortIn.getDocumentUrls(shopId);
    }

    @PostMapping("/{id}/favorite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mettre un magasin en favoris")
    @PreAuthorize("hasRole('CLIENT')")
    public void updateFavorite(@AuthenticationPrincipal AuthenticatedUser user,
                              @PathVariable(name = "id") UUID shopId, @RequestParam(name = "isFavorite")boolean isFavorite ) {
        shopPortIn.addOrRemoveClientFavoriteShop(shopId, isFavorite,user.clientId());
    }

    /** GET /shops?cityId=(la ville de l'utilisateur) */
    @GetMapping
    @Operation(summary = "Liste les commerces validés d'une ville, triés par nom, avec les favoris du client connecté")
    public List<ShopPayload> listByCity(@AuthenticationPrincipal AuthenticatedUser user, @RequestParam UUID cityId) {
        UUID clientId = user == null ? null : user.clientId();
        return shopInMapper.toShopPayloads(shopPortIn.listValidatedByCity(cityId, clientId));
    }

    @PutMapping("/{id}/opening-hours")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Modifie les horaires d'un commerce et notifie les clients qui l'ont en favori")
    @PreAuthorize("hasRole('MERCHANT')")
    public void updateOpeningHours(@AuthenticationPrincipal AuthenticatedUser user,
                                   @PathVariable(name = "id") UUID shopId,
                                   @RequestBody List<@Valid OpeningHoursPayload> payload) {
        if (!shopId.equals(user.shopId()) || !OWNER.equals(user.employeeRole())) {
            throw new AccessDeniedException("Seul le propriétaire du commerce peut modifier ses horaires.");
        }
        shopPortIn.updateOpeningHours(shopId, shopInMapper.toOpeningHoursModels(payload));
    }
}