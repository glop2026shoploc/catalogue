package com.glop.catalogue.in.restapi.controller;

import com.glop.catalogue.domain.port.in.ImagePortIn;
import com.glop.catalogue.in.restapi.config.error.ErrorResponse;
import com.glop.catalogue.in.restapi.payload.ImagePayload;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;

@RestController
@RequiredArgsConstructor
@RequestMapping("/images")
public class ImageController {

    private final ImagePortIn imagePortIn;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Upload an image")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Image successfully uploaded",
                    content = @Content(schema = @Schema(implementation = ImagePayload.class))),
            @ApiResponse(responseCode = "400", description = "Invalid or unsupported file",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Something went wrong...",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
    })
    public ImagePayload upload(@RequestPart("file") MultipartFile file) throws IOException {
        try (InputStream content = file.getInputStream()) {
            String id = imagePortIn.upload(content, file.getSize(), file.getContentType());
            return new ImagePayload(id, imagePortIn.getDownloadUrl(id).toString());
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an image")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "The image"),
            @ApiResponse(responseCode = "404", description = "Unknown image"),
            @ApiResponse(responseCode = "500", description = "Something went wrong...",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
    })
    public ResponseEntity<InputStreamResource> get(@PathVariable String id) {
        return imagePortIn.open(id)
                .map(image -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(image.contentType()))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                        .body(new InputStreamResource(image.content())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
