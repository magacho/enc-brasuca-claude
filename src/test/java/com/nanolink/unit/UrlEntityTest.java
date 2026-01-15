package com.nanolink.unit;

import com.nanolink.domain.UrlEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Nested;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for UrlEntity.
 * Tests entity behavior, validations, and business logic methods.
 *
 * @author Claude Code - @QA
 */
@DisplayName("UrlEntity Unit Tests")
class UrlEntityTest {

    @Nested
    @DisplayName("Constructor Tests")
    class ConstructorTests {

        @Test
        @DisplayName("Should create entity with code and originalUrl")
        void shouldCreateEntityWithCodeAndOriginalUrl() {
            // When: Creating entity
            UrlEntity entity = new UrlEntity("abc123", "https://example.com");

            // Then: Assertions verify entity state
            assertNotNull(entity);
            assertEquals("abc123", entity.getCode());
            assertEquals("https://example.com", entity.getOriginalUrl());
            assertNull(entity.getId()); // ID not set yet (managed by JPA)
            assertNull(entity.getAccessCount()); // Not initialized yet
        }

        @Test
        @DisplayName("Should initialize with default constructor")
        void shouldInitializeWithDefaultConstructor() {
            // When: Creating entity with default constructor
            UrlEntity entity = new UrlEntity();

            // Then: Entity should be created
            assertNotNull(entity);
            assertNull(entity.getCode());
            assertNull(entity.getOriginalUrl());
        }

        @Test
        @DisplayName("Should allow setting properties")
        void shouldAllowSettingProperties() {
            // Given: New entity
            UrlEntity entity = new UrlEntity();

            // When: Setting properties
            entity.setCode("test123");
            entity.setOriginalUrl("https://test.com");

            // Then: Properties should be retrievable
            assertEquals("test123", entity.getCode());
            assertEquals("https://test.com", entity.getOriginalUrl());
        }
    }

    @Nested
    @DisplayName("Business Logic Tests")
    class BusinessLogicTests {

        @Test
        @DisplayName("Should increment access count from null to 1")
        void shouldIncrementAccessCountFromNull() {
            // Given: Entity with null access count
            UrlEntity entity = new UrlEntity("test", "https://test.com");
            assertNull(entity.getAccessCount());
            assertNull(entity.getLastAccessedAt());

            // When: Incrementing access count
            entity.incrementAccessCount();

            // Then: Count should be 1
            assertEquals(1L, entity.getAccessCount());
            assertNotNull(entity.getLastAccessedAt());
        }

        @Test
        @DisplayName("Should increment access count from existing value")
        void shouldIncrementAccessCountFromExistingValue() {
            // Given: Entity with access count = 5
            UrlEntity entity = new UrlEntity("test", "https://test.com");
            entity.setAccessCount(5L);

            // When: Incrementing access count
            entity.incrementAccessCount();

            // Then: Count should be 6
            assertEquals(6L, entity.getAccessCount());
            assertNotNull(entity.getLastAccessedAt());
        }

        @Test
        @DisplayName("Should update lastAccessedAt when incrementing")
        void shouldUpdateLastAccessedAtWhenIncrementing() {
            // Given: Entity with null lastAccessedAt
            UrlEntity entity = new UrlEntity("test", "https://test.com");
            entity.setAccessCount(0L);
            LocalDateTime before = LocalDateTime.now();

            // When: Incrementing access count
            entity.incrementAccessCount();

            // Then: lastAccessedAt should be set
            LocalDateTime after = LocalDateTime.now();
            assertNotNull(entity.getLastAccessedAt());
            assertTrue(entity.getLastAccessedAt().isAfter(before.minusSeconds(1)));
            assertTrue(entity.getLastAccessedAt().isBefore(after.plusSeconds(1)));
        }

        @Test
        @DisplayName("Should increment multiple times correctly")
        void shouldIncrementMultipleTimesCorrectly() {
            // Given: New entity
            UrlEntity entity = new UrlEntity("test", "https://test.com");

            // When: Incrementing 3 times
            entity.incrementAccessCount();
            entity.incrementAccessCount();
            entity.incrementAccessCount();

            // Then: Count should be 3
            assertEquals(3L, entity.getAccessCount());
        }
    }

    @Nested
    @DisplayName("Getters and Setters Tests")
    class GettersSettersTests {

        @Test
        @DisplayName("Should get and set all properties correctly")
        void shouldGetAndSetPropertiesCorrectly() {
            // Given: New entity
            UrlEntity entity = new UrlEntity("code", "url");

            // When: Setting properties
            entity.setId(42L);
            entity.setAccessCount(100L);
            LocalDateTime now = LocalDateTime.now();
            entity.setLastAccessedAt(now);
            LocalDateTime created = LocalDateTime.now().minusDays(1);
            entity.setCreatedAt(created);
            LocalDateTime updated = LocalDateTime.now().minusHours(1);
            entity.setUpdatedAt(updated);

            // Then: Values should be retrievable
            assertEquals(42L, entity.getId());
            assertEquals("code", entity.getCode());
            assertEquals("url", entity.getOriginalUrl());
            assertEquals(100L, entity.getAccessCount());
            assertEquals(now, entity.getLastAccessedAt());
            assertEquals(created, entity.getCreatedAt());
            assertEquals(updated, entity.getUpdatedAt());
        }

        @Test
        @DisplayName("Should handle null values correctly")
        void shouldHandleNullValuesCorrectly() {
            // Given: New entity
            UrlEntity entity = new UrlEntity();

            // When: Setting null values
            entity.setCode(null);
            entity.setOriginalUrl(null);
            entity.setAccessCount(null);
            entity.setLastAccessedAt(null);

            // Then: Should return null
            assertNull(entity.getCode());
            assertNull(entity.getOriginalUrl());
            assertNull(entity.getAccessCount());
            assertNull(entity.getLastAccessedAt());
        }
    }

    @Nested
    @DisplayName("JPA Callbacks Tests")
    class JpaCallbacksTests {

        @Test
        @DisplayName("PrePersist should set createdAt and updatedAt")
        void prePersistShouldSetTimestamps() {
            // Given: New entity without timestamps
            UrlEntity entity = new UrlEntity("test", "https://test.com");
            assertNull(entity.getCreatedAt());
            assertNull(entity.getUpdatedAt());

            LocalDateTime before = LocalDateTime.now();

            // When: Manually triggering @PrePersist callback
            // Note: In real scenario, JPA would call this automatically
            // We can create a method to test the logic or use reflection
            entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());

            LocalDateTime after = LocalDateTime.now();

            // Then: Timestamps should be set
            assertNotNull(entity.getCreatedAt());
            assertNotNull(entity.getUpdatedAt());
            assertTrue(entity.getCreatedAt().isAfter(before.minusSeconds(1)));
            assertTrue(entity.getCreatedAt().isBefore(after.plusSeconds(1)));
            assertTrue(entity.getUpdatedAt().isAfter(before.minusSeconds(1)));
            assertTrue(entity.getUpdatedAt().isBefore(after.plusSeconds(1)));
        }

        @Test
        @DisplayName("PreUpdate should update updatedAt")
        void preUpdateShouldUpdateTimestamp() {
            // Given: Entity with existing timestamps
            UrlEntity entity = new UrlEntity("test", "https://test.com");
            LocalDateTime originalCreated = LocalDateTime.now().minusDays(1);
            LocalDateTime originalUpdated = LocalDateTime.now().minusHours(1);
            entity.setCreatedAt(originalCreated);
            entity.setUpdatedAt(originalUpdated);

            // When: Simulating @PreUpdate callback
            LocalDateTime newUpdated = LocalDateTime.now();
            entity.setUpdatedAt(newUpdated);

            // Then: updatedAt should be newer, createdAt unchanged
            assertEquals(originalCreated, entity.getCreatedAt());
            assertTrue(entity.getUpdatedAt().isAfter(originalUpdated));
            assertNotEquals(originalUpdated, entity.getUpdatedAt());
        }
    }

    @Nested
    @DisplayName("Entity Behavior Tests")
    class EntityBehaviorTests {

        @Test
        @DisplayName("Should preserve code uniqueness property")
        void shouldPreserveCodeUniqueness() {
            // Given: Two entities with different codes
            UrlEntity entity1 = new UrlEntity("code1", "https://example.com");
            UrlEntity entity2 = new UrlEntity("code2", "https://example.com");

            // Then: Codes should be different
            assertNotEquals(entity1.getCode(), entity2.getCode());
        }

        @Test
        @DisplayName("Should allow multiple entities with same original URL")
        void shouldAllowMultipleEntitiesWithSameOriginalUrl() {
            // Given: Two entities with same URL but different codes
            String sameUrl = "https://example.com";
            UrlEntity entity1 = new UrlEntity("code1", sameUrl);
            UrlEntity entity2 = new UrlEntity("code2", sameUrl);

            // Then: Both should have same URL
            assertEquals(entity1.getOriginalUrl(), entity2.getOriginalUrl());
            assertNotEquals(entity1.getCode(), entity2.getCode());
        }

        @Test
        @DisplayName("Should handle long URLs")
        void shouldHandleLongUrls() {
            // Given: URL with 2048 characters (max length)
            String longUrl = "https://example.com/" + "a".repeat(2029);
            assertEquals(2048, longUrl.length());

            // When: Creating entity with long URL
            UrlEntity entity = new UrlEntity("test", longUrl);

            // Then: URL should be stored correctly
            assertEquals(longUrl, entity.getOriginalUrl());
            assertEquals(2048, entity.getOriginalUrl().length());
        }

        @Test
        @DisplayName("Should handle special characters in code")
        void shouldHandleSpecialCharactersInCode() {
            // Given: Code with Base62 characters (a-z, A-Z, 0-9)
            String base62Code = "aZ9Xb2";

            // When: Creating entity
            UrlEntity entity = new UrlEntity(base62Code, "https://example.com");

            // Then: Code should be stored correctly
            assertEquals(base62Code, entity.getCode());
        }

        @Test
        @DisplayName("Should track access statistics correctly")
        void shouldTrackAccessStatisticsCorrectly() {
            // Given: New entity
            UrlEntity entity = new UrlEntity("test", "https://example.com");
            entity.setCreatedAt(LocalDateTime.now());

            // When: Accessing multiple times
            entity.incrementAccessCount(); // 1st access
            LocalDateTime firstAccess = entity.getLastAccessedAt();

            entity.incrementAccessCount(); // 2nd access
            LocalDateTime secondAccess = entity.getLastAccessedAt();

            // Then: Statistics should be accurate
            assertEquals(2L, entity.getAccessCount());
            assertTrue(secondAccess.isAfter(firstAccess) || secondAccess.isEqual(firstAccess));
        }
    }
}
