package com.nanolink.unit;

import com.nanolink.config.NanoLinkProperties;
import com.nanolink.domain.UrlEntity;
import com.nanolink.exception.CodeGenerationException;
import com.nanolink.exception.InvalidUrlException;
import com.nanolink.exception.UrlNotFoundException;
import com.nanolink.fixtures.TestDataFactory;
import com.nanolink.repository.UrlRepository;
import com.nanolink.service.ShortCodeGenerator;
import com.nanolink.service.UrlService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for UrlService with mocked dependencies.
 * Tests business logic in isolation using Mockito.
 *
 * Based on ADR-006 testing strategy and PRODUCT-REQUIREMENTS.md scenarios.
 *
 * @author Claude Code - @QA
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("UrlService Unit Tests")
class UrlServiceTest {

    @Mock
    private UrlRepository urlRepository;

    @Mock
    private ShortCodeGenerator codeGenerator;

    @Mock
    private NanoLinkProperties properties;

    @Mock
    private NanoLinkProperties.Retry retryConfig;

    @InjectMocks
    private UrlService urlService;

    private static final String TEST_CODE = TestDataFactory.VALID_CODE_1;
    private static final String TEST_URL = TestDataFactory.VALID_URL_1;

    @BeforeEach
    void setUp() {
        // Configure default retry properties
        when(properties.getRetry()).thenReturn(retryConfig);
        when(retryConfig.getMaxAttempts()).thenReturn(3);
        when(retryConfig.getBackoffMs()).thenReturn(50L);
    }

    @Nested
    @DisplayName("shortenUrl() Tests")
    class ShortenUrlTests {

        @Test
        @DisplayName("Should generate code and save URL on first attempt")
        void shouldGenerateCodeAndSaveOnFirstAttempt() {
            // Given: Code generator returns unique code
            when(codeGenerator.generate()).thenReturn(TEST_CODE);
            when(urlRepository.existsByCode(TEST_CODE)).thenReturn(false);

            UrlEntity savedEntity = new UrlEntity(TEST_CODE, TEST_URL);
            when(urlRepository.save(any(UrlEntity.class))).thenReturn(savedEntity);

            // When: Shortening URL
            UrlEntity result = urlService.shortenUrl(TEST_URL);

            // Then: Response should contain correct data
            assertNotNull(result);
            assertEquals(TEST_CODE, result.getCode());
            assertEquals(TEST_URL, result.getOriginalUrl());

            // And: Dependencies should be called once
            verify(codeGenerator, times(1)).generate();
            verify(urlRepository, times(1)).existsByCode(TEST_CODE);
            verify(urlRepository, times(1)).save(any(UrlEntity.class));
        }

        @Test
        @DisplayName("Should retry on collision and succeed on second attempt")
        void shouldRetryOnCollisionAndSucceedOnSecondAttempt() {
            // Given: First code collides, second succeeds
            String firstCode = "abc123";
            String secondCode = "xyz789";

            when(codeGenerator.generate())
                .thenReturn(firstCode)
                .thenReturn(secondCode);

            when(urlRepository.existsByCode(firstCode)).thenReturn(true);  // Collision
            when(urlRepository.existsByCode(secondCode)).thenReturn(false); // Success

            UrlEntity savedEntity = new UrlEntity(secondCode, TEST_URL);
            when(urlRepository.save(any(UrlEntity.class))).thenReturn(savedEntity);

            // When: Shortening URL
            UrlEntity result = urlService.shortenUrl(TEST_URL);

            // Then: Should use second code
            assertEquals(secondCode, result.getCode());

            // And: Should have generated code twice
            verify(codeGenerator, times(2)).generate();
            verify(urlRepository, times(2)).existsByCode(anyString());
            verify(urlRepository, times(1)).save(any(UrlEntity.class));
        }

        @Test
        @DisplayName("Should throw exception after max retries (3 attempts)")
        void shouldThrowExceptionAfterMaxRetries() {
            // Given: All attempts result in collision
            when(codeGenerator.generate()).thenReturn(TEST_CODE);
            when(urlRepository.existsByCode(anyString())).thenReturn(true); // Always collision

            // When & Then: Should throw CodeGenerationException
            CodeGenerationException exception = assertThrows(CodeGenerationException.class, () -> {
                urlService.shortenUrl(TEST_URL);
            });

            // And: Should have tried 3 times
            verify(codeGenerator, times(3)).generate();
            verify(urlRepository, never()).save(any());

            // And: Exception message should contain retry information
            assertTrue(exception.getMessage().contains("3"));
        }

        @Test
        @DisplayName("Should validate URL format before processing")
        void shouldValidateUrlFormatBeforeProcessing() {
            // Given: Invalid URL without protocol
            String invalidUrl = "example.com";

            // When & Then: Should throw InvalidUrlException
            assertThrows(InvalidUrlException.class, () -> {
                urlService.shortenUrl(invalidUrl);
            });

            // And: Should not call repository
            verify(codeGenerator, never()).generate();
            verify(urlRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("getOriginalUrlAndIncrementCount() Tests")
    class GetOriginalUrlTests {

        @Test
        @DisplayName("Should return URL and increment counter")
        void shouldReturnUrlAndIncrementCounter() {
            // Given: URL exists in database
            UrlEntity entity = new UrlEntity(TEST_CODE, TEST_URL);

            when(urlRepository.findByCode(TEST_CODE)).thenReturn(Optional.of(entity));
            when(urlRepository.incrementAccessCountByCode(eq(TEST_CODE), any(LocalDateTime.class))).thenReturn(1);

            // When: Getting original URL
            String originalUrl = urlService.getOriginalUrlAndIncrementCount(TEST_CODE);

            // Then: Should return correct URL
            assertEquals(TEST_URL, originalUrl);

            // And: Should increment counter
            verify(urlRepository, times(1)).findByCode(TEST_CODE);
            verify(urlRepository, times(1)).incrementAccessCountByCode(eq(TEST_CODE), any(LocalDateTime.class));
        }

        @Test
        @DisplayName("Should throw UrlNotFoundException when code not found")
        void shouldThrowExceptionWhenCodeNotFound() {
            // Given: Code does not exist
            when(urlRepository.findByCode("notfound")).thenReturn(Optional.empty());

            // When & Then: Should throw UrlNotFoundException
            UrlNotFoundException exception = assertThrows(UrlNotFoundException.class, () -> {
                urlService.getOriginalUrlAndIncrementCount("notfound");
            });

            // And: Exception should have meaningful message
            assertTrue(exception.getMessage().contains("notfound"));

            // And: Counter should not be incremented
            verify(urlRepository, never()).incrementAccessCountByCode(anyString(), any(LocalDateTime.class));
        }
    }

    @Nested
    @DisplayName("getStats() Tests")
    class GetStatsTests {

        @Test
        @DisplayName("Should return complete statistics")
        void shouldReturnCompleteStatistics() {
            // Given: URL with statistics
            UrlEntity entity = new UrlEntity(TEST_CODE, TEST_URL);
            entity.setAccessCount(42L);
            entity.setLastAccessedAt(LocalDateTime.now());

            when(urlRepository.findByCode(TEST_CODE)).thenReturn(Optional.of(entity));

            // When: Getting stats
            UrlEntity stats = urlService.getStats(TEST_CODE);

            // Then: Stats should be complete
            assertNotNull(stats);
            assertEquals(TEST_CODE, stats.getCode());
            assertEquals(TEST_URL, stats.getOriginalUrl());
            assertEquals(42L, stats.getAccessCount());
            assertNotNull(stats.getCreatedAt());

            verify(urlRepository, times(1)).findByCode(TEST_CODE);
        }

        @Test
        @DisplayName("Should throw UrlNotFoundException when code not found")
        void shouldThrowExceptionWhenCodeNotFoundForStats() {
            // Given: Code does not exist
            when(urlRepository.findByCode("notfound")).thenReturn(Optional.empty());

            // When & Then: Should throw UrlNotFoundException
            assertThrows(UrlNotFoundException.class, () -> {
                urlService.getStats("notfound");
            });

            verify(urlRepository, times(1)).findByCode("notfound");
        }

        @Test
        @DisplayName("Should handle URL with zero accesses")
        void shouldHandleUrlWithZeroAccesses() {
            // Given: URL never accessed
            UrlEntity entity = new UrlEntity(TEST_CODE, TEST_URL);
            entity.setAccessCount(0L);

            when(urlRepository.findByCode(TEST_CODE)).thenReturn(Optional.of(entity));

            // When: Getting stats
            UrlEntity stats = urlService.getStats(TEST_CODE);

            // Then: Stats should show zero accesses
            assertEquals(0L, stats.getAccessCount());
            assertNull(stats.getLastAccessedAt());

            verify(urlRepository, times(1)).findByCode(TEST_CODE);
        }
    }

    @Nested
    @DisplayName("Validation Tests")
    class ValidationTests {

        @Test
        @DisplayName("Should reject empty URL")
        void shouldRejectEmptyUrl() {
            // When & Then: Should throw InvalidUrlException
            assertThrows(InvalidUrlException.class, () -> {
                urlService.shortenUrl("");
            });

            // And: Should not call repository
            verify(codeGenerator, never()).generate();
        }

        @Test
        @DisplayName("Should reject null URL")
        void shouldRejectNullUrl() {
            // When & Then: Should throw InvalidUrlException
            assertThrows(InvalidUrlException.class, () -> {
                urlService.shortenUrl(null);
            });

            verify(codeGenerator, never()).generate();
        }

        @Test
        @DisplayName("Should reject URL without protocol")
        void shouldRejectUrlWithoutProtocol() {
            // When & Then: Should throw InvalidUrlException
            assertThrows(InvalidUrlException.class, () -> {
                urlService.shortenUrl("example.com");
            });

            verify(codeGenerator, never()).generate();
        }

        @Test
        @DisplayName("Should reject URL exceeding 2048 characters")
        void shouldRejectUrlExceedingMaxLength() {
            // Given: URL with 2049 characters
            String tooLongUrl = "https://example.com/" + "a".repeat(2030);

            // When & Then: Should throw InvalidUrlException
            InvalidUrlException exception = assertThrows(InvalidUrlException.class, () -> {
                urlService.shortenUrl(tooLongUrl);
            });

            // And: Exception should mention max length
            assertTrue(exception.getMessage().contains("2048"));

            verify(codeGenerator, never()).generate();
        }

        @Test
        @DisplayName("Should accept URL with exactly 2048 characters")
        void shouldAcceptUrlWithExactlyMaxLength() {
            // Given: URL with exactly 2048 characters
            String maxLengthUrl = "https://example.com/" + "a".repeat(2029);
            assertEquals(2048, maxLengthUrl.length());

            when(codeGenerator.generate()).thenReturn(TEST_CODE);
            when(urlRepository.existsByCode(TEST_CODE)).thenReturn(false);

            UrlEntity savedEntity = new UrlEntity(TEST_CODE, maxLengthUrl);
            when(urlRepository.save(any(UrlEntity.class))).thenReturn(savedEntity);

            // When: Shortening URL
            UrlEntity result = urlService.shortenUrl(maxLengthUrl);

            // Then: Should succeed
            assertNotNull(result);
            assertEquals(maxLengthUrl, result.getOriginalUrl());

            verify(codeGenerator, times(1)).generate();
            verify(urlRepository, times(1)).save(any(UrlEntity.class));
        }

        @Test
        @DisplayName("Should accept valid HTTPS URL")
        void shouldAcceptValidHttpsUrl() {
            // Given: Valid HTTPS URL
            String httpsUrl = "https://example.com/path";

            when(codeGenerator.generate()).thenReturn(TEST_CODE);
            when(urlRepository.existsByCode(TEST_CODE)).thenReturn(false);

            UrlEntity savedEntity = new UrlEntity(TEST_CODE, httpsUrl);
            when(urlRepository.save(any(UrlEntity.class))).thenReturn(savedEntity);

            // When: Shortening URL
            UrlEntity result = urlService.shortenUrl(httpsUrl);

            // Then: Should succeed
            assertNotNull(result);
            assertEquals(httpsUrl, result.getOriginalUrl());
        }

        @Test
        @DisplayName("Should accept valid HTTP URL")
        void shouldAcceptValidHttpUrl() {
            // Given: Valid HTTP URL
            String httpUrl = "http://example.com/path";

            when(codeGenerator.generate()).thenReturn(TEST_CODE);
            when(urlRepository.existsByCode(TEST_CODE)).thenReturn(false);

            UrlEntity savedEntity = new UrlEntity(TEST_CODE, httpUrl);
            when(urlRepository.save(any(UrlEntity.class))).thenReturn(savedEntity);

            // When: Shortening URL
            UrlEntity result = urlService.shortenUrl(httpUrl);

            // Then: Should succeed
            assertNotNull(result);
            assertEquals(httpUrl, result.getOriginalUrl());
        }

        @Test
        @DisplayName("Should reject FTP protocol")
        void shouldRejectFtpProtocol() {
            // Given: FTP URL
            String ftpUrl = "ftp://example.com/file.txt";

            // When & Then: Should throw InvalidUrlException
            InvalidUrlException exception = assertThrows(InvalidUrlException.class, () -> {
                urlService.shortenUrl(ftpUrl);
            });

            assertTrue(exception.getMessage().toLowerCase().contains("http"));
        }
    }
}
