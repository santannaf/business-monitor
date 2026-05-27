package santannaf.monitor.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
class Utf8EncodingPropagationIT {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private BusinessMonitorProperties properties;

    @Test
    void responseContentTypeUsesUtf8() {
        ResponseEntity<byte[]> response = restTemplate.getForEntity("/api/monitors", byte[].class);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        MediaType contentType = response.getHeaders().getContentType();
        assertThat(contentType).isNotNull();
        assertThat(contentType.getCharset()).isEqualTo(StandardCharsets.UTF_8);
    }

    @Test
    void monitorNameSurvivesAsUtf8() {
        ResponseEntity<byte[]> response = restTemplate.getForEntity("/api/monitors", byte[].class);

        String body = new String(response.getBody(), StandardCharsets.UTF_8);
        assertThat(body).contains("Conciliação Diária");
        assertThat(body).doesNotContain("Ã§");
        assertThat(body).doesNotContain("Ã£");
    }

    @Test
    void propertiesLoaderPreservesAccents() {
        assertThat(properties.monitors()).isNotEmpty();
        assertThat(properties.monitors().get(0).name()).isEqualTo("Conciliação Diária");
    }
}
