package santannaf.monitor.entrypoint.controller.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@TestPropertySource(
        locations = "classpath:application-monitor-it.properties",
        properties = "wiremock.base-url=http://localhost:1"
)
class StaticDashboardSameOriginIT {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void indexHtmlIsServedAtRoot() {
        ResponseEntity<String> response = restTemplate.getForEntity("/", String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().toString()).startsWith(MediaType.TEXT_HTML_VALUE);
        assertThat(response.getBody()).contains("<html");
    }

    @Test
    void cssIsServedAtAbsolutePath() {
        ResponseEntity<String> response = restTemplate.getForEntity("/css/app.css", String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().toString()).startsWith("text/css");
    }

    @Test
    void jsIsServedAtAbsolutePath() {
        ResponseEntity<String> response = restTemplate.getForEntity("/js/app.js", String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        String contentType = response.getHeaders().getContentType().toString();
        assertThat(contentType).matches("^(application/javascript|text/javascript).*");
    }

    @Test
    void dashboardConfigApiIsServedFromSameOrigin() {
        ResponseEntity<String> response = restTemplate.getForEntity("/api/config/dashboard", String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().includes(MediaType.APPLICATION_JSON)).isTrue();
    }

    @Test
    void allResourcesShareSameLocalServerPort() {
        assertThat(port).isGreaterThan(0);

        ResponseEntity<String> index = restTemplate.getForEntity("/", String.class);
        ResponseEntity<String> css = restTemplate.getForEntity("/css/app.css", String.class);
        ResponseEntity<String> js = restTemplate.getForEntity("/js/app.js", String.class);
        ResponseEntity<String> api = restTemplate.getForEntity("/api/config/dashboard", String.class);

        assertThat(index.getStatusCode().value()).isEqualTo(200);
        assertThat(css.getStatusCode().value()).isEqualTo(200);
        assertThat(js.getStatusCode().value()).isEqualTo(200);
        assertThat(api.getStatusCode().value()).isEqualTo(200);
        assertThat(restTemplate.getRootUri()).contains(":" + port);
    }
}
