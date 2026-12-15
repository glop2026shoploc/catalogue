package com.glop.catalogue.in.restapi.controller;

import com.glop.catalogue.TestcontainersConfiguration;
import com.glop.catalogue.domain.port.out.FileStorage;
import io.jsonwebtoken.Jwts;
import io.restassured.RestAssured;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.crypto.SecretKey;
import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.mockito.Mockito.when;

@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ShopSecurityTest {

    @LocalServerPort
    int port;

    @Autowired
    private SecretKey jwtKey;

    // Pas de Garage pendant les tests : le stockage des photos est simulé
    @MockitoBean
    private FileStorage fileStorage;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.basePath = "/api/catalogue";
    }

    @Test
    void adminCanListWaitingShops() {
        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("ADMIN"))
        .when()
                .get("/shops/admin/waiting")
        .then()
                .statusCode(200);
    }

    @Test
    void clientCannotListWaitingShops() {
        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("CLIENT"))
        .when()
                .get("/shops/admin/waiting")
        .then()
                .statusCode(403);
    }

    @Test
    void listWaitingShopsNeedsAToken() {
        given()
        .when()
                .get("/shops/admin/waiting")
        .then()
                .statusCode(401);
    }

    @Test
    void clientCannotUploadADocument() {
        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("CLIENT"))
                .multiPart("file", "kbis.pdf", "contenu".getBytes(), "application/pdf")
        .when()
                .post("/shops/" + UUID.randomUUID() + "/documents")
        .then()
                .statusCode(403);
    }

    @Test
    void productPhotoIsReadableWithoutToken() {
        when(fileStorage.download("images/abc.webp"))
                .thenReturn(Optional.of(new ByteArrayInputStream(new byte[]{1, 2, 3})));

        given()
        .when()
                .get("/images/abc.webp")
        .then()
                .statusCode(200)
                .contentType("image/webp");
    }

    @Test
    void clientCannotChangeAProductPhoto() {
        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("CLIENT"))
                .multiPart("file", "gaufre.png", new byte[]{1}, "image/png")
        .when()
                .put("/shops/" + UUID.randomUUID() + "/products/" + UUID.randomUUID() + "/image")
        .then()
                .statusCode(403);
    }

    @Test
    void merchantCannotChangeThePhotoOfAnotherShop() {
        String merchantOfAnotherShop = Jwts.builder()
                .subject("commercant@test.fr")
                .claim("role", "MERCHANT")
                .claim("shopId", UUID.randomUUID().toString())
                .signWith(jwtKey)
                .compact();

        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + merchantOfAnotherShop)
                .multiPart("file", "gaufre.png", new byte[]{1}, "image/png")
        .when()
                .put("/shops/" + UUID.randomUUID() + "/products/" + UUID.randomUUID() + "/image")
        .then()
                .statusCode(403);
    }

    private String token(String role) {
        return Jwts.builder()
                .subject("test@test.fr")
                .claim("userId", UUID.randomUUID().toString())
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plus(Duration.ofMinutes(5))))
                .signWith(jwtKey)
                .compact();
    }
}
