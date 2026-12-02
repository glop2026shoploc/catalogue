package com.glop.catalogue.in.restapi.controller;

import com.glop.catalogue.config.security.AuthenticatedUser;
import com.glop.catalogue.domain.config.exception.OpeningHoursNotValidException;
import com.glop.catalogue.domain.config.exception.ShopAlreadyExistsException;
import com.glop.catalogue.domain.config.exception.ShopNotFoundException;
import com.glop.catalogue.domain.model.shop.CategoryModel;
import com.glop.catalogue.domain.model.shop.OpeningHoursModel;
import com.glop.catalogue.domain.model.shop.ProductModel;
import com.glop.catalogue.domain.model.shop.ShopAddressModel;
import com.glop.catalogue.domain.model.shop.ShopModel;
import com.glop.catalogue.domain.model.shop.ShopStatus;
import com.glop.catalogue.domain.port.in.CategoryPortIn;
import com.glop.catalogue.domain.port.in.ImagePortIn;
import com.glop.catalogue.domain.port.in.OpeningHoursPortIn;
import com.glop.catalogue.domain.port.in.ProductPortIn;
import com.glop.catalogue.domain.port.in.ShopPortIn;
import com.glop.catalogue.in.restapi.config.error.GlobalControllerExceptionHandler;
import com.glop.catalogue.in.restapi.mapper.ProductInMapper;
import com.glop.catalogue.in.restapi.mapper.ShopInMapperImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ShopControllerTest extends ControllerTest {

    private static final UUID SHOP_ID = UUID.randomUUID();

    private static final String VALID_SHOP = """
            {"name":"MonCommerce","siret":"12345678900013","categoryIds":[],
             "address":{"road":"rue de la République","cityId":"%s"}}
            """.formatted(CITY_ID);

    private static final String VALID_HOURS = """
            [{"dayOfWeek":1,"openTime":"09:00","closeTime":"18:00"}]
            """;

    @Mock
    private ShopPortIn shopPortIn;
    @Mock
    private CategoryPortIn categoryPortIn;
    @Mock
    private OpeningHoursPortIn openingHoursPortIn;
    @Mock
    private ProductPortIn productPortIn;
    @Mock
    private ImagePortIn imagePortIn;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ShopInMapperImpl mapper = new ShopInMapperImpl();
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ShopController(shopPortIn, mapper), new CategoryController(categoryPortIn, mapper),
                        new OpeningHoursController(openingHoursPortIn, mapper), new ProductController(productPortIn, new ProductInMapper(mapper, imagePortIn)))
                .setControllerAdvice(new GlobalControllerExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    /** Remplace le client connecté par défaut (ControllerTest) par un commerçant. */
    private static void authenticateAs(UUID shopId, String employeeRole) {
        AuthenticatedUser user = new AuthenticatedUser("merchant@test.fr", UUID.randomUUID(), null,
                "MERCHANT", null, shopId, UUID.randomUUID(), employeeRole);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of(new SimpleGrantedAuthority("ROLE_MERCHANT"))));
    }

    @Test
    void testCreateShouldReturn201WithCreatedShop() throws Exception {
        when(shopPortIn.create(any())).thenAnswer(invocation -> {
            ShopModel shop = invocation.getArgument(0);
            shop.setShopId(SHOP_ID);
            shop.setStatus(ShopStatus.WAITING);
            return shop;
        });

        mockMvc.perform(post("/shops").contentType(MediaType.APPLICATION_JSON).content(VALID_SHOP))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shopId").value(SHOP_ID.toString()))
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.address.cityId").value(CITY_ID.toString()));

        ArgumentCaptor<ShopModel> captor = ArgumentCaptor.forClass(ShopModel.class);
        verify(shopPortIn).create(captor.capture());
        assertThat(captor.getValue().getSiret()).isEqualTo("12345678900013");
        assertThat(captor.getValue().getAddress().getRoad()).isEqualTo("rue de la République");
    }

    @Test
    void testCreateWithInvalidSiretShouldReturn400() throws Exception {
        mockMvc.perform(post("/shops").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_SHOP.replace("12345678900013", "123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("siret")));

        verifyNoInteractions(shopPortIn);
    }

    @Test
    void testCreateWithExistingSiretShouldReturn409() throws Exception {
        when(shopPortIn.create(any())).thenThrow(new ShopAlreadyExistsException("Un commerce existe déjà avec ce SIRET."));

        mockMvc.perform(post("/shops").contentType(MediaType.APPLICATION_JSON).content(VALID_SHOP))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Un commerce existe déjà avec ce SIRET."));
    }

    @Test
    void testCreateWithDuplicateDataShouldReturn409() throws Exception {
        when(shopPortIn.create(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        mockMvc.perform(post("/shops").contentType(MediaType.APPLICATION_JSON).content(VALID_SHOP))
                .andExpect(status().isConflict());
    }

    @Test
    void testListWaitingShouldReturnWaitingShops() throws Exception {
        ShopModel shop = ShopModel.builder().shopId(SHOP_ID).name("MonCommerce").status(ShopStatus.WAITING).build();
        when(shopPortIn.listWaiting()).thenReturn(List.of(shop));

        mockMvc.perform(get("/shops/admin/waiting"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].shopId").value(SHOP_ID.toString()))
                .andExpect(jsonPath("$[0].name").value("MonCommerce"))
                .andExpect(jsonPath("$[0].status").value("WAITING"));
    }

    @Test
    void testUpdateStatusShouldReturnShopWithNewStatus() throws Exception {
        ShopModel shop = ShopModel.builder().shopId(SHOP_ID).status(ShopStatus.VALIDATED).build();
        when(shopPortIn.updateStatus(SHOP_ID, ShopStatus.VALIDATED)).thenReturn(shop);

        mockMvc.perform(patch("/shops/admin/" + SHOP_ID + "/status").param("status", "VALIDATED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VALIDATED"));
    }

    @Test
    void testUpdateStatusWithUnknownStatusShouldReturn400() throws Exception {
        mockMvc.perform(patch("/shops/admin/" + SHOP_ID + "/status").param("status", "OK"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(shopPortIn);
    }

    @Test
    void testUploadDocumentShouldReturn201() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "kbis.pdf", "application/pdf", new byte[10]);

        mockMvc.perform(multipart("/shops/" + SHOP_ID + "/documents").file(file))
                .andExpect(status().isCreated());

        verify(shopPortIn).uploadDocument(eq(SHOP_ID), any(), eq(10L), eq("application/pdf"));
    }

    @Test
    void testUpdateProductImageAsMerchantOfTheShopShouldReturnTheLink() throws Exception {
        authenticateAs(SHOP_ID, "OWNER");
        UUID productId = UUID.randomUUID();
        MockMultipartFile photo = new MockMultipartFile("file", "gaufre.webp", "image/webp", new byte[10]);
        when(productPortIn.updateImage(eq(SHOP_ID), eq(productId), any(), eq(10L), eq("image/webp"))).thenReturn("abc.webp");
        when(imagePortIn.getDownloadUrl("abc.webp")).thenReturn(java.net.URI.create("http://garage/images/abc.webp").toURL());

        mockMvc.perform(multipart(HttpMethod.PUT, "/shops/" + SHOP_ID + "/products/" + productId + "/image").file(photo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").value("http://garage/images/abc.webp"));
    }

    @Test
    void testUpdateProductImageAsMerchantOfAnotherShopShouldReturn403() throws Exception {
        authenticateAs(UUID.randomUUID(), "OWNER");
        MockMultipartFile photo = new MockMultipartFile("file", "gaufre.webp", "image/webp", new byte[10]);

        mockMvc.perform(multipart(HttpMethod.PUT, "/shops/" + SHOP_ID + "/products/" + UUID.randomUUID() + "/image").file(photo))
                .andExpect(status().isForbidden());
        verify(productPortIn, never()).updateImage(any(), any(), any(), anyLong(), any());
    }

    @Test
    void testUpdateProductImageAsAdminShouldBeAllowed() throws Exception {
        AuthenticatedUser admin = new AuthenticatedUser("admin@test.fr", UUID.randomUUID(), null, "ADMIN", null, null, null, null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        UUID productId = UUID.randomUUID();
        MockMultipartFile photo = new MockMultipartFile("file", "gaufre.png", "image/png", new byte[10]);
        when(productPortIn.updateImage(eq(SHOP_ID), eq(productId), any(), eq(10L), eq("image/png"))).thenReturn("abc.png");
        when(imagePortIn.getDownloadUrl("abc.png")).thenReturn(java.net.URI.create("http://garage/images/abc.png").toURL());

        mockMvc.perform(multipart(HttpMethod.PUT, "/shops/" + SHOP_ID + "/products/" + productId + "/image").file(photo))
                .andExpect(status().isOk());
    }

    @Test
    void testGetDocumentUrlsShouldReturnLinks() throws Exception {
        when(shopPortIn.getDocumentUrls(SHOP_ID)).thenReturn(List.of("http://garage/kbis.pdf"));

        mockMvc.perform(get("/shops/admin/" + SHOP_ID + "/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("http://garage/kbis.pdf"));
    }

    @Test
    void testListCategoriesShouldReturnCategories() throws Exception {
        UUID categoryId = UUID.randomUUID();
        when(categoryPortIn.listCategories()).thenReturn(List.of(new CategoryModel(categoryId, "Café")));

        mockMvc.perform(get("/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryId").value(categoryId.toString()))
                .andExpect(jsonPath("$[0].name").value("Café"));
    }

    /** Tests générés par IA **/
    @Test
    void testUpdateOpeningHoursAsOwnerShouldReturn204() throws Exception {
        authenticateAs(SHOP_ID, "OWNER");

        mockMvc.perform(put("/shops/{id}/opening-hours", SHOP_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_HOURS))
                .andExpect(status().isNoContent());

        ArgumentCaptor<List<OpeningHoursModel>> captor = ArgumentCaptor.captor();
        verify(openingHoursPortIn).updateOpeningHours(eq(SHOP_ID), captor.capture());
        assertThat(captor.getValue())
                .containsExactly(new OpeningHoursModel(1, LocalTime.of(9, 0), LocalTime.of(18, 0)));
    }

    @Test
    void testUpdateOpeningHoursAsEmployeeShouldBeDenied() {
        authenticateAs(SHOP_ID, "EMPLOYEE");

        assertThatThrownBy(() -> mockMvc.perform(put("/shops/{id}/opening-hours", SHOP_ID)
                .contentType(MediaType.APPLICATION_JSON).content(VALID_HOURS)))
                .hasRootCauseInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(openingHoursPortIn);
    }

    @Test
    void testUpdateOpeningHoursOfAnotherShopShouldBeDenied() {
        authenticateAs(UUID.randomUUID(), "OWNER");

        assertThatThrownBy(() -> mockMvc.perform(put("/shops/{id}/opening-hours", SHOP_ID)
                .contentType(MediaType.APPLICATION_JSON).content(VALID_HOURS)))
                .hasRootCauseInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(openingHoursPortIn);
    }

    @Test
    void testUpdateOpeningHoursWithInvalidHoursShouldReturn400() throws Exception {
        authenticateAs(SHOP_ID, "OWNER");
        doThrow(new OpeningHoursNotValidException("Deux créneaux se chevauchent le jour 1."))
                .when(openingHoursPortIn).updateOpeningHours(eq(SHOP_ID), any());

        mockMvc.perform(put("/shops/{id}/opening-hours", SHOP_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_HOURS))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Deux créneaux se chevauchent le jour 1."));
    }

    @Test
    void testUpdateOpeningHoursWithInvalidDayShouldReturn400() throws Exception {
        authenticateAs(SHOP_ID, "OWNER");

        mockMvc.perform(put("/shops/{id}/opening-hours", SHOP_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_HOURS.replace("\"dayOfWeek\":1", "\"dayOfWeek\":8")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(openingHoursPortIn);
    }

    @Test
    void testGetShopShouldReturnShop() throws Exception {
        ShopModel shop = ShopModel.builder().shopId(SHOP_ID).name("MonCommerce").status(ShopStatus.VALIDATED).build();
        when(shopPortIn.getValidatedShop(SHOP_ID)).thenReturn(shop);

        mockMvc.perform(get("/shops/" + SHOP_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shopId").value(SHOP_ID.toString()))
                .andExpect(jsonPath("$.name").value("MonCommerce"));
    }

    @Test
    void testGetShopShouldReturn404WhenNotFound() throws Exception {
        when(shopPortIn.getValidatedShop(SHOP_ID))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Commerce introuvable."));

        mockMvc.perform(get("/shops/" + SHOP_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void testListOpeningHoursShouldReturnOpeningHours() throws Exception {
        when(openingHoursPortIn.listOpeningHours(SHOP_ID))
                .thenReturn(List.of(new OpeningHoursModel(1, LocalTime.of(8, 0), LocalTime.of(12, 30))));

        mockMvc.perform(get("/shops/" + SHOP_ID + "/opening-hours"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].dayOfWeek").value(1))
                .andExpect(jsonPath("$[0].openTime").value("08:00:00"))
                .andExpect(jsonPath("$[0].closeTime").value("12:30:00"));
    }

    @Test
    void testListProductsShouldReturnProducts() throws Exception {
        when(productPortIn.listProducts(SHOP_ID))
                .thenReturn(List.of(new ProductModel(UUID.randomUUID(), "Croissant", 0, new BigDecimal("1.20"), null, 3, "abc.webp")));
        when(imagePortIn.getDownloadUrl("abc.webp")).thenReturn(java.net.URI.create("http://garage/images/abc.webp").toURL());

        mockMvc.perform(get("/shops/" + SHOP_ID + "/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Croissant"))
                .andExpect(jsonPath("$[0].price").value(1.2))
                .andExpect(jsonPath("$[0].pointsPrice").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$[0].earnedPoints").value(3))
                .andExpect(jsonPath("$[0].imageUrl").value("http://garage/images/abc.webp"))
                .andExpect(jsonPath("$[0].imageId").doesNotExist());
    }

    @Test
    void testListByCityShouldReturnShopsOfTheCity() throws Exception {
        when(shopPortIn.listValidatedByCity(CITY_ID, CLIENT_ID)).thenReturn(List.of(ShopModel.builder()
                .shopId(SHOP_ID)
                .name("MonCommerce")
                .status(ShopStatus.VALIDATED)
                .favorite(true)
                .address(ShopAddressModel.builder().road("rue de la République").cityId(CITY_ID)
                        .latitude(50.631).longitude(3.061).build())
                .build()));

        mockMvc.perform(get("/shops").param("cityId", CITY_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].shopId").value(SHOP_ID.toString()))
                .andExpect(jsonPath("$[0].name").value("MonCommerce"))
                .andExpect(jsonPath("$[0].address.cityId").value(CITY_ID.toString()))
                .andExpect(jsonPath("$[0].address.latitude").value(50.631))
                .andExpect(jsonPath("$[0].address.longitude").value(3.061))
                .andExpect(jsonPath("$[0].favorite").value(true));
    }

    @Test
    void testCreateWithOutOfRangeLatitudeShouldReturn400() throws Exception {
        mockMvc.perform(post("/shops").contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_SHOP.replace("\"road\"", "\"latitude\":123,\"road\"")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(shopPortIn);
    }

    @Nested
    @DisplayName("POST /shops/{id}/favorite")
    class Favorite {

        @ParameterizedTest(name = "isFavorite = {0}")
        @ValueSource(booleans = {true, false})
        @DisplayName("Renvoie 204 et transmet le commerce, le choix et le client connecté au service")
        void testUpdateFavoriteShouldReturn204(boolean isFavorite) throws Exception {
            mockMvc.perform(post("/shops/{id}/favorite", SHOP_ID).param("isFavorite", String.valueOf(isFavorite)))
                    .andExpect(status().isNoContent());

            verify(shopPortIn).addOrRemoveClientFavoriteShop(SHOP_ID, isFavorite, CLIENT_ID);
        }

        @Test
        @DisplayName("Renvoie 404 quand le commerce n'existe pas")
        void testUpdateFavoriteOnUnknownShopShouldReturn404() throws Exception {
            doThrow(new ShopNotFoundException()).when(shopPortIn)
                    .addOrRemoveClientFavoriteShop(SHOP_ID, true, CLIENT_ID);

            mockMvc.perform(post("/shops/{id}/favorite", SHOP_ID).param("isFavorite", "true"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Le magasin renseigné n'existe pas."));
        }

        @Test
        @DisplayName("Renvoie 400 sans le paramètre isFavorite")
        void testUpdateFavoriteWithoutIsFavoriteShouldReturn400() throws Exception {
            mockMvc.perform(post("/shops/{id}/favorite", SHOP_ID))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(shopPortIn);
        }

        @Test
        @DisplayName("Renvoie 400 quand l'identifiant du commerce n'est pas un UUID")
        void testUpdateFavoriteWithInvalidShopIdShouldReturn400() throws Exception {
            mockMvc.perform(post("/shops/{id}/favorite", "pas-un-uuid").param("isFavorite", "true"))
                    .andExpect(status().isBadRequest());

            verifyNoInteractions(shopPortIn);
        }
    }
}