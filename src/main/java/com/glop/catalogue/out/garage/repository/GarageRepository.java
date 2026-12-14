package com.glop.catalogue.out.garage.repository;

import com.glop.catalogue.out.garage.config.GarageProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class GarageRepository{
    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final GarageProperties props;

    public void upload(String key, InputStream content, long size, String contentType) {
        // En HTTP le SDK signe le contenu et doit le relire : un InputStream ne se lit qu'une fois, on le charge en mémoire
        byte[] bytes;
        try {
            bytes = content.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        s3Client.putObject(
                r -> r.bucket(props.bucket()).key(key).contentType(contentType),
                RequestBody.fromBytes(bytes));
    }

    public Optional<InputStream> download(String key) {
        try {
            return Optional.of(s3Client.getObject(r -> r.bucket(props.bucket()).key(key)));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        }
    }

    public boolean exists(String key) {
        try {
            s3Client.headObject(r -> r.bucket(props.bucket()).key(key));
            return true;
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return false;
            }
            throw e;
        }
    }

    public void delete(String key) {
        s3Client.deleteObject(r -> r.bucket(props.bucket()).key(key));
    }

    public URL presignedDownloadUrl(String key, Duration validity) {
        return s3Presigner.presignGetObject(r -> r
                        .signatureDuration(validity)
                        .getObjectRequest(g -> g.bucket(props.bucket()).key(key)))
                .url();
    }

    public List<String> list(String prefix) {
        ListObjectsV2Response response = s3Client.listObjectsV2(r -> r.bucket(props.bucket()).prefix(prefix));
        List<String> keys = new ArrayList<>();
        for (S3Object object : response.contents()) {
            keys.add(object.key());
        }
        return keys;
    }

}
