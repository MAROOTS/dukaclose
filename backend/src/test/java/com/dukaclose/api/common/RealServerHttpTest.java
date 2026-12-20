package com.dukaclose.api.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * A real server with the production proxy settings, called over HTTP from 127.0.0.1 (a trusted proxy address).
 * Things the in-memory test client cannot show: the lockout sees the client's address and not the proxy's,
 * HTTPS at the front counts as HTTPS, and the CSRF cookie really reaches the browser.
 * Not transactional: the server runs on its own threads, so the test cleans up after itself.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.forward-headers-strategy=native",
        "server.tomcat.remoteip.remote-ip-header=x-forwarded-for",
        "server.tomcat.remoteip.protocol-header=x-forwarded-proto"})
@ActiveProfiles("test")
class RealServerHttpTest {

    static final String UNKNOWN_PHONE = "+254799555001";

    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;

    final HttpClient http = HttpClient.newHttpClient();

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from login_failures where identifier = ?", UNKNOWN_PHONE);
    }

    private HttpResponse<String> ping(String... headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/ping"));
        if (headers.length > 0) request.headers(headers);
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String csrfCookie(HttpResponse<?> response) {
        return response.headers().allValues("Set-Cookie").stream()
                .filter(c -> c.startsWith("XSRF-TOKEN=")).findFirst().orElseThrow();
    }

    /** A failed sign-in through the "proxy", carrying the CSRF cookie and header like the app does. */
    private void failedSignIn(String... forwarded) throws Exception {
        String token = csrfCookie(ping()).split(";")[0].substring("XSRF-TOKEN=".length());

        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .header("Cookie", "XSRF-TOKEN=" + token)
                .header("X-XSRF-TOKEN", token)
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"identifier\":\"" + UNKNOWN_PHONE + "\",\"password\":\"not-the-password\"}"));
        if (forwarded.length > 0) request.headers(forwarded);

        assertThat(http.send(request.build(), HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(401);
    }

    private List<String> recordedAddresses() {
        return jdbc.queryForList("select ip from login_failures where identifier = ?", String.class, UNKNOWN_PHONE);
    }

    // ---------- the client's real address ----------

    @Test
    void theLockoutCountsTheClientsAddressNotTheProxys() throws Exception {
        failedSignIn("X-Forwarded-For", "203.0.113.7");
        assertThat(recordedAddresses()).containsExactly("203.0.113.7");
    }

    @Test
    void proxiesFurtherAlongTheChainAreSkipped() throws Exception {
        failedSignIn("X-Forwarded-For", "198.51.100.9, 10.0.0.2");
        assertThat(recordedAddresses()).containsExactly("198.51.100.9");
    }

    @Test
    void withoutTheHeaderTheConnectionsOwnAddressIsUsed() throws Exception {
        failedSignIn();
        assertThat(recordedAddresses()).singleElement().asString().isIn("127.0.0.1", "0:0:0:0:0:0:0:1");
    }

    // ---------- HTTPS and cookies ----------

    @Test
    void httpsAtTheFrontCountsAsHttps() throws Exception {
        assertThat(ping("X-Forwarded-Proto", "https").headers().firstValue("Strict-Transport-Security")).isPresent();
        assertThat(ping().headers().firstValue("Strict-Transport-Security")).isEmpty();
    }

    @Test
    void theCsrfCookieReachesTheBrowserAndTheAppCanReadIt() throws Exception {
        String cookie = csrfCookie(ping());

        assertThat(cookie).matches("XSRF-TOKEN=[^;]{16,};.*").contains("Path=/");
        assertThat(cookie.toLowerCase()).doesNotContain("httponly");      // the app reads it to send it back
    }
}
