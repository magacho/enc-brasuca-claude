package com.nanolink.api;

import com.nanolink.config.NanoLinkProperties;
import com.nanolink.controller.UrlController;
import com.nanolink.domain.UrlEntity;
import com.nanolink.exception.CodeGenerationException;
import com.nanolink.exception.InvalidUrlException;
import com.nanolink.exception.UrlNotFoundException;
import com.nanolink.fixtures.TestDataFactory;
import com.nanolink.service.UrlService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * API tests for UrlController using MockMvc.
 * Tests REST endpoints with mocked service layer.
 *
 * Based on ADR-006 testing strategy - API Tests (15% of pyramid).
 * Implements Gherkin scenarios from PRODUCT-REQUIREMENTS.md.
 *
 * @author Claude Code - @QA
 */
@WebMvcTest(UrlController.class)
@ActiveProfiles("test")
@DisplayName("UrlController API Tests")
class UrlControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UrlService urlService;

    @MockBean
    private NanoLinkProperties properties;

    @Nested
    @DisplayName("POST /api/shorten - Shorten URL")
    class ShortenUrlEndpoint {

        @Test
        @DisplayName("Should return 201 Created with valid URL")
        void shouldReturn201WithValidUrl() throws Exception {
            // Given: Valid request and service response
            UrlEntity entity = new UrlEntity(TestDataFactory.VALID_CODE_1, TestDataFactory.VALID_URL_1);
            entity.setCreatedAt(LocalDateTime.now());

            when(urlService.shortenUrl(TestDataFactory.VALID_URL_1)).thenReturn(entity);
            when(properties.getBaseUrl()).thenReturn("http://localhost:8080");

            // When: POST to /api/shorten
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"originalUrl\": \"" + TestDataFactory.VALID_URL_1 + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString(TestDataFactory.VALID_CODE_1)))
                .andExpect(jsonPath("$.code").value(TestDataFactory.VALID_CODE_1))
                .andExpect(jsonPath("$.originalUrl").value(TestDataFactory.VALID_URL_1))
                .andExpect(jsonPath("$.shortUrl").exists())
                .andExpect(jsonPath("$.createdAt").exists());

            // And: Service should be called once
            verify(urlService, times(1)).shortenUrl(TestDataFactory.VALID_URL_1);
        }

        @Test
        @DisplayName("Should return 400 Bad Request with empty URL")
        void shouldReturn400WithEmptyUrl() throws Exception {
            // When: POST with empty URL
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"originalUrl\": \"\"}"))
                .andExpect(status().isBadRequest());

            // And: Service should not be called
            verify(urlService, never()).shortenUrl(anyString());
        }

        @Test
        @DisplayName("Should return 400 Bad Request with invalid URL format")
        void shouldReturn400WithInvalidUrlFormat() throws Exception {
            // Given: Service throws InvalidUrlException
            when(urlService.shortenUrl("example.com"))
                .thenThrow(new InvalidUrlException("URL must use HTTP or HTTPS protocol"));

            // When: POST with URL without protocol
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"originalUrl\": \"example.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("HTTP")));

            verify(urlService, times(1)).shortenUrl("example.com");
        }

        @Test
        @DisplayName("Should return 400 Bad Request with URL exceeding max length")
        void shouldReturn400WithUrlExceedingMaxLength() throws Exception {
            // Given: URL with 2049 characters
            String tooLongUrl = "https://example.com/" + "a".repeat(2030);

            when(urlService.shortenUrl(tooLongUrl))
                .thenThrow(new InvalidUrlException("URL exceeds maximum length of 2048 characters"));

            // When: POST with too long URL
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"originalUrl\": \"" + tooLongUrl + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("2048")));

            verify(urlService, times(1)).shortenUrl(tooLongUrl);
        }

        @Test
        @DisplayName("Should return 500 Internal Server Error on code generation failure")
        void shouldReturn500OnCodeGenerationFailure() throws Exception {
            // Given: Service throws CodeGenerationException
            when(urlService.shortenUrl(anyString()))
                .thenThrow(new CodeGenerationException(3));

            // When: POST to /api/shorten
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"originalUrl\": \"" + TestDataFactory.VALID_URL_1 + "\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value(containsString("generate")));

            verify(urlService, times(1)).shortenUrl(TestDataFactory.VALID_URL_1);
        }

        @Test
        @DisplayName("Should return 415 Unsupported Media Type with wrong content type")
        void shouldReturn415WithWrongContentType() throws Exception {
            // When: POST with text/plain instead of application/json
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.TEXT_PLAIN)
                    .content("https://example.com"))
                .andExpect(status().isUnsupportedMediaType());

            verify(urlService, never()).shortenUrl(anyString());
        }

        @Test
        @DisplayName("Should return 400 Bad Request with malformed JSON")
        void shouldReturn400WithMalformedJson() throws Exception {
            // When: POST with invalid JSON
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{invalid json"))
                .andExpect(status().isBadRequest());

            verify(urlService, never()).shortenUrl(anyString());
        }

        @Test
        @DisplayName("Should return 400 Bad Request with missing originalUrl field")
        void shouldReturn400WithMissingField() throws Exception {
            // When: POST with empty JSON
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}"))
                .andExpect(status().isBadRequest());

            verify(urlService, never()).shortenUrl(anyString());
        }
    }

    @Nested
    @DisplayName("GET /{code} - Redirect")
    class RedirectEndpoint {

        @Test
        @DisplayName("Should return 302 Found and redirect to original URL")
        void shouldReturn302AndRedirect() throws Exception {
            // Given: Valid code exists
            when(urlService.getOriginalUrlAndIncrementCount(TestDataFactory.VALID_CODE_1))
                .thenReturn(TestDataFactory.VALID_URL_1);

            // When: GET /{code}
            mockMvc.perform(get("/" + TestDataFactory.VALID_CODE_1))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", TestDataFactory.VALID_URL_1));

            // And: Service should increment counter
            verify(urlService, times(1)).getOriginalUrlAndIncrementCount(TestDataFactory.VALID_CODE_1);
        }

        @Test
        @DisplayName("Should return 404 Not Found with invalid code")
        void shouldReturn404WithInvalidCode() throws Exception {
            // Given: Code does not exist
            when(urlService.getOriginalUrlAndIncrementCount("notfound"))
                .thenThrow(new UrlNotFoundException("notfound"));

            // When: GET /{code}
            mockMvc.perform(get("/notfound"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("notfound")));

            verify(urlService, times(1)).getOriginalUrlAndIncrementCount("notfound");
        }

        @Test
        @DisplayName("Should handle multiple redirects correctly")
        void shouldHandleMultipleRedirectsCorrectly() throws Exception {
            // Given: Valid code that will be accessed multiple times
            when(urlService.getOriginalUrlAndIncrementCount(TestDataFactory.VALID_CODE_1))
                .thenReturn(TestDataFactory.VALID_URL_1);

            // When: Accessing same code 3 times
            for (int i = 0; i < 3; i++) {
                mockMvc.perform(get("/" + TestDataFactory.VALID_CODE_1))
                    .andExpect(status().isFound())
                    .andExpect(header().string("Location", TestDataFactory.VALID_URL_1));
            }

            // Then: Service should be called 3 times
            verify(urlService, times(3)).getOriginalUrlAndIncrementCount(TestDataFactory.VALID_CODE_1);
        }

        @Test
        @DisplayName("Should handle special characters in code")
        void shouldHandleSpecialCharactersInCode() throws Exception {
            // Given: Code with Base62 characters
            String base62Code = "aZ9Xb2";
            when(urlService.getOriginalUrlAndIncrementCount(base62Code))
                .thenReturn(TestDataFactory.VALID_URL_1);

            // When: GET /{code}
            mockMvc.perform(get("/" + base62Code))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", TestDataFactory.VALID_URL_1));

            verify(urlService, times(1)).getOriginalUrlAndIncrementCount(base62Code);
        }
    }

    @Nested
    @DisplayName("GET /api/stats/{code} - Statistics")
    class StatsEndpoint {

        @Test
        @DisplayName("Should return 200 OK with complete statistics")
        void shouldReturn200WithCompleteStats() throws Exception {
            // Given: URL with statistics
            UrlEntity entity = new UrlEntity(TestDataFactory.VALID_CODE_1, TestDataFactory.VALID_URL_1);
            entity.setAccessCount(42L);
            entity.setCreatedAt(LocalDateTime.now().minusDays(7));
            entity.setLastAccessedAt(LocalDateTime.now());

            when(urlService.getStats(TestDataFactory.VALID_CODE_1)).thenReturn(entity);

            // When: GET /api/stats/{code}
            mockMvc.perform(get("/api/stats/" + TestDataFactory.VALID_CODE_1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(TestDataFactory.VALID_CODE_1))
                .andExpect(jsonPath("$.originalUrl").value(TestDataFactory.VALID_URL_1))
                .andExpect(jsonPath("$.accessCount").value(42))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.lastAccessedAt").exists());

            verify(urlService, times(1)).getStats(TestDataFactory.VALID_CODE_1);
        }

        @Test
        @DisplayName("Should return 404 Not Found with invalid code")
        void shouldReturn404WithInvalidCodeForStats() throws Exception {
            // Given: Code does not exist
            when(urlService.getStats("notfound"))
                .thenThrow(new UrlNotFoundException("notfound"));

            // When: GET /api/stats/{code}
            mockMvc.perform(get("/api/stats/notfound"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("notfound")));

            verify(urlService, times(1)).getStats("notfound");
        }

        @Test
        @DisplayName("Should return stats for URL with zero accesses")
        void shouldReturnStatsForUrlWithZeroAccesses() throws Exception {
            // Given: URL never accessed
            UrlEntity entity = new UrlEntity(TestDataFactory.VALID_CODE_1, TestDataFactory.VALID_URL_1);
            entity.setAccessCount(0L);
            entity.setCreatedAt(LocalDateTime.now());
            entity.setLastAccessedAt(null);

            when(urlService.getStats(TestDataFactory.VALID_CODE_1)).thenReturn(entity);

            // When: GET /api/stats/{code}
            mockMvc.perform(get("/api/stats/" + TestDataFactory.VALID_CODE_1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessCount").value(0))
                .andExpect(jsonPath("$.lastAccessedAt").doesNotExist());

            verify(urlService, times(1)).getStats(TestDataFactory.VALID_CODE_1);
        }

        @Test
        @DisplayName("Should return JSON content type")
        void shouldReturnJsonContentType() throws Exception {
            // Given: Valid stats
            UrlEntity entity = new UrlEntity(TestDataFactory.VALID_CODE_1, TestDataFactory.VALID_URL_1);
            entity.setAccessCount(10L);
            entity.setCreatedAt(LocalDateTime.now());

            when(urlService.getStats(TestDataFactory.VALID_CODE_1)).thenReturn(entity);

            // When: GET /api/stats/{code}
            mockMvc.perform(get("/api/stats/" + TestDataFactory.VALID_CODE_1))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));

            verify(urlService, times(1)).getStats(TestDataFactory.VALID_CODE_1);
        }
    }

    @Nested
    @DisplayName("Error Handling Tests")
    class ErrorHandlingTests {

        @Test
        @DisplayName("Should handle unexpected exceptions gracefully")
        void shouldHandleUnexpectedExceptionsGracefully() throws Exception {
            // Given: Service throws unexpected exception
            when(urlService.shortenUrl(anyString()))
                .thenThrow(new RuntimeException("Unexpected error"));

            // When: POST to /api/shorten
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"originalUrl\": \"" + TestDataFactory.VALID_URL_1 + "\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").exists());

            verify(urlService, times(1)).shortenUrl(TestDataFactory.VALID_URL_1);
        }

        @Test
        @DisplayName("Should return proper error response format")
        void shouldReturnProperErrorResponseFormat() throws Exception {
            // Given: Invalid URL exception
            when(urlService.shortenUrl(""))
                .thenThrow(new InvalidUrlException("URL cannot be null or blank"));

            // When: Triggering validation error
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"originalUrl\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.timestamp").exists());
        }

        @Test
        @DisplayName("Should handle null pointer exceptions")
        void shouldHandleNullPointerExceptions() throws Exception {
            // Given: Service throws NullPointerException
            when(urlService.getStats("error"))
                .thenThrow(new NullPointerException("Null value encountered"));

            // When: GET /api/stats/{code}
            mockMvc.perform(get("/api/stats/error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").exists());

            verify(urlService, times(1)).getStats("error");
        }
    }

    @Nested
    @DisplayName("Content Negotiation Tests")
    class ContentNegotiationTests {

        @Test
        @DisplayName("Should return JSON by default")
        void shouldReturnJsonByDefault() throws Exception {
            // Given: Valid service response
            UrlEntity entity = new UrlEntity(TestDataFactory.VALID_CODE_1, TestDataFactory.VALID_URL_1);
            entity.setCreatedAt(LocalDateTime.now());

            when(urlService.shortenUrl(TestDataFactory.VALID_URL_1)).thenReturn(entity);
            when(properties.getBaseUrl()).thenReturn("http://localhost:8080");

            // When: POST without Accept header
            mockMvc.perform(post("/api/shorten")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"originalUrl\": \"" + TestDataFactory.VALID_URL_1 + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));

            verify(urlService, times(1)).shortenUrl(TestDataFactory.VALID_URL_1);
        }

        @Test
        @DisplayName("Should respect Accept header for JSON")
        void shouldRespectAcceptHeaderForJson() throws Exception {
            // Given: Valid service response
            UrlEntity entity = new UrlEntity(TestDataFactory.VALID_CODE_1, TestDataFactory.VALID_URL_1);
            entity.setAccessCount(42L);
            entity.setCreatedAt(LocalDateTime.now());
            entity.setLastAccessedAt(LocalDateTime.now());

            when(urlService.getStats(TestDataFactory.VALID_CODE_1)).thenReturn(entity);

            // When: GET with Accept: application/json
            mockMvc.perform(get("/api/stats/" + TestDataFactory.VALID_CODE_1)
                    .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON));

            verify(urlService, times(1)).getStats(TestDataFactory.VALID_CODE_1);
        }
    }
}
