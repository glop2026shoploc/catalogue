package com.glop.catalogue.out.garage.repository;

import com.glop.catalogue.out.garage.config.GarageProperties;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked") // any(Consumer.class) : le SDK attend un Consumer<Builder>
class GarageRepositoryTest {

    private final S3Client s3Client = mock(S3Client.class);
    private final GarageRepository repository = new GarageRepository(
            s3Client, mock(S3Presigner.class),
            new GarageProperties("http://garage:3900", "GKtest", "secret", "garage", "active"));

    @Test
    void testDownloadShouldReturnTheContent() {
        ResponseInputStream<GetObjectResponse> content = new ResponseInputStream<>(
                GetObjectResponse.builder().build(),
                AbortableInputStream.create(new ByteArrayInputStream(new byte[]{1, 2, 3})));
        when(s3Client.getObject(any(Consumer.class))).thenReturn(content);

        Optional<InputStream> result = repository.download("images/croissant.jpg");

        assertThat(result).containsSame(content);
    }

    @Test
    void testDownloadShouldBeEmptyWhenTheFileDoesNotExist() {
        when(s3Client.getObject(any(Consumer.class))).thenThrow(NoSuchKeyException.builder().build());

        assertThat(repository.download("images/absente.jpg")).isEmpty();
    }

    @Test
    void testExistsShouldBeTrueWhenTheFileIsFound() {
        when(s3Client.headObject(any(Consumer.class))).thenReturn(HeadObjectResponse.builder().build());

        assertThat(repository.exists("images/croissant.jpg")).isTrue();
    }

    @Test
    void testExistsShouldBeFalseOn404() {
        when(s3Client.headObject(any(Consumer.class)))
                .thenThrow(S3Exception.builder().statusCode(404).build());

        assertThat(repository.exists("images/absente.jpg")).isFalse();
    }

    @Test
    void testExistsShouldRethrowOtherErrors() {
        when(s3Client.headObject(any(Consumer.class)))
                .thenThrow(S3Exception.builder().statusCode(403).build());

        assertThatThrownBy(() -> repository.exists("images/croissant.jpg"))
                .isInstanceOf(S3Exception.class);
    }
}
