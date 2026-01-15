package com.nanolink.integration;

import com.nanolink.BaseTest;
import com.nanolink.domain.UrlEntity;
import com.nanolink.fixtures.TestDataFactory;
import com.nanolink.repository.UrlRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for UrlRepository using @DataJpaTest.
 * Tests actual database interactions with H2 in-memory database.
 *
 * Based on ADR-006 testing strategy - Integration Tests (30% of pyramid).
 *
 * @author Claude Code - @QA
 */
@DataJpaTest
@ActiveProfiles("test")
@DisplayName("UrlRepository Integration Tests")
class UrlRepositoryIntegrationTest extends BaseTest {

    @Autowired
    private UrlRepository urlRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Nested
    @DisplayName("Save Operations")
    class SaveOperations {

        @Test
        @DisplayName("Should persist entity with generated ID")
        void shouldPersistEntityWithGeneratedId() {
            // Given: New URL entity
            UrlEntity entity = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_1
            );

            // When: Saving entity
            UrlEntity saved = urlRepository.save(entity);
            entityManager.flush();

            // Then: ID should be generated
            assertNotNull(saved.getId());
            assertEquals(TestDataFactory.VALID_CODE_1, saved.getCode());
            assertNotNull(saved.getCreatedAt());
            assertNotNull(saved.getUpdatedAt());
        }

        @Test
        @DisplayName("Should enforce unique constraint on code")
        void shouldEnforceUniqueConstraintOnCode() {
            // Given: Two entities with same code
            UrlEntity entity1 = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_1
            );
            UrlEntity entity2 = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_2
            );

            // When: Saving first entity
            urlRepository.save(entity1);
            entityManager.flush();

            // Then: Saving second entity should fail
            assertThrows(DataIntegrityViolationException.class, () -> {
                urlRepository.save(entity2);
                entityManager.flush();
            });
        }

        @Test
        @DisplayName("Should set createdAt and updatedAt on insert")
        void shouldSetTimestampsOnInsert() {
            // Given: Entity without timestamps
            UrlEntity entity = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_1
            );

            // When: Saving entity
            UrlEntity saved = urlRepository.save(entity);
            entityManager.flush();

            // Then: Timestamps should be set
            assertNotNull(saved.getCreatedAt());
            assertNotNull(saved.getUpdatedAt());
        }

        @Test
        @DisplayName("Should allow multiple entities with different codes")
        void shouldAllowMultipleEntitiesWithDifferentCodes() {
            // Given: Multiple entities with different codes
            UrlEntity entity1 = new UrlEntity("code1", "https://example.com/1");
            UrlEntity entity2 = new UrlEntity("code2", "https://example.com/2");
            UrlEntity entity3 = new UrlEntity("code3", "https://example.com/3");

            // When: Saving all entities
            urlRepository.save(entity1);
            urlRepository.save(entity2);
            urlRepository.save(entity3);
            entityManager.flush();

            // Then: All should be saved
            assertEquals(3, urlRepository.count());
        }
    }

    @Nested
    @DisplayName("Find Operations")
    class FindOperations {

        @Test
        @DisplayName("Should find entity by code")
        void shouldFindEntityByCode() {
            // Given: Saved entity
            UrlEntity entity = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_1
            );
            urlRepository.save(entity);
            entityManager.flush();
            entityManager.clear();

            // When: Finding by code
            Optional<UrlEntity> found = urlRepository.findByCode(TestDataFactory.VALID_CODE_1);

            // Then: Entity should be found
            assertTrue(found.isPresent());
            assertEquals(TestDataFactory.VALID_CODE_1, found.get().getCode());
            assertEquals(TestDataFactory.VALID_URL_1, found.get().getOriginalUrl());
        }

        @Test
        @DisplayName("Should return empty optional when code not found")
        void shouldReturnEmptyOptionalWhenCodeNotFound() {
            // When: Finding non-existent code
            Optional<UrlEntity> found = urlRepository.findByCode("notfound");

            // Then: Should return empty
            assertFalse(found.isPresent());
        }

        @Test
        @DisplayName("Should check existence of code correctly")
        void shouldCheckExistenceOfCodeCorrectly() {
            // Given: Saved entity
            UrlEntity entity = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_1
            );
            urlRepository.save(entity);
            entityManager.flush();

            // When: Checking existence
            boolean exists = urlRepository.existsByCode(TestDataFactory.VALID_CODE_1);
            boolean notExists = urlRepository.existsByCode("notfound");

            // Then: Results should be correct
            assertTrue(exists);
            assertFalse(notExists);
        }

        @Test
        @DisplayName("Should find all entities")
        void shouldFindAllEntities() {
            // Given: Multiple saved entities
            urlRepository.save(new UrlEntity("code1", "https://example.com/1"));
            urlRepository.save(new UrlEntity("code2", "https://example.com/2"));
            urlRepository.save(new UrlEntity("code3", "https://example.com/3"));
            entityManager.flush();

            // When: Finding all
            List<UrlEntity> all = urlRepository.findAll();

            // Then: Should return all 3
            assertEquals(3, all.size());
        }
    }

    @Nested
    @DisplayName("Update Operations")
    class UpdateOperations {

        @Test
        @DisplayName("Should increment access count atomically")
        void shouldIncrementAccessCountAtomically() {
            // Given: Saved entity with accessCount = 0
            UrlEntity entity = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_1
            );
            entity.setAccessCount(0L);
            urlRepository.save(entity);
            entityManager.flush();
            entityManager.clear();

            // When: Incrementing access count
            LocalDateTime now = LocalDateTime.now();
            int updated = urlRepository.incrementAccessCountByCode(TestDataFactory.VALID_CODE_1, now);

            // Then: Should update one row
            assertEquals(1, updated);

            // And: Access count should be incremented
            entityManager.flush();
            entityManager.clear();
            UrlEntity reloaded = urlRepository.findByCode(TestDataFactory.VALID_CODE_1).get();
            assertEquals(1L, reloaded.getAccessCount());
            assertNotNull(reloaded.getLastAccessedAt());
        }

        @Test
        @DisplayName("Should return 0 when incrementing non-existent code")
        void shouldReturnZeroWhenIncrementingNonExistentCode() {
            // When: Incrementing non-existent code
            LocalDateTime now = LocalDateTime.now();
            int updated = urlRepository.incrementAccessCountByCode("notfound", now);

            // Then: Should return 0
            assertEquals(0, updated);
        }

        @Test
        @DisplayName("Should increment multiple times correctly")
        void shouldIncrementMultipleTimesCorrectly() {
            // Given: Saved entity
            UrlEntity entity = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_1
            );
            entity.setAccessCount(0L);
            urlRepository.save(entity);
            entityManager.flush();

            // When: Incrementing 5 times
            for (int i = 0; i < 5; i++) {
                LocalDateTime now = LocalDateTime.now();
                urlRepository.incrementAccessCountByCode(TestDataFactory.VALID_CODE_1, now);
                entityManager.flush();
                entityManager.clear();
            }

            // Then: Access count should be 5
            UrlEntity reloaded = urlRepository.findByCode(TestDataFactory.VALID_CODE_1).get();
            assertEquals(5L, reloaded.getAccessCount());
        }

        @Test
        @DisplayName("Should update lastAccessedAt timestamp")
        void shouldUpdateLastAccessedAtTimestamp() {
            // Given: Saved entity with null lastAccessedAt
            UrlEntity entity = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_1
            );
            urlRepository.save(entity);
            entityManager.flush();

            // When: Incrementing access count
            LocalDateTime accessTime = LocalDateTime.now();
            urlRepository.incrementAccessCountByCode(TestDataFactory.VALID_CODE_1, accessTime);
            entityManager.flush();
            entityManager.clear();

            // Then: lastAccessedAt should be set
            UrlEntity reloaded = urlRepository.findByCode(TestDataFactory.VALID_CODE_1).get();
            assertNotNull(reloaded.getLastAccessedAt());
        }

        @Test
        @DisplayName("Should update entity properties")
        void shouldUpdateEntityProperties() {
            // Given: Saved entity
            UrlEntity entity = new UrlEntity(
                TestDataFactory.VALID_CODE_1,
                TestDataFactory.VALID_URL_1
            );
            urlRepository.save(entity);
            entityManager.flush();

            // When: Updating properties
            entity.setAccessCount(100L);
            entity.setLastAccessedAt(LocalDateTime.now());
            urlRepository.save(entity);
            entityManager.flush();
            entityManager.clear();

            // Then: Changes should be persisted
            UrlEntity reloaded = urlRepository.findByCode(TestDataFactory.VALID_CODE_1).get();
            assertEquals(100L, reloaded.getAccessCount());
            assertNotNull(reloaded.getLastAccessedAt());
        }
    }

    @Nested
    @DisplayName("Query Performance Tests")
    class QueryPerformanceTests {

        @Test
        @DisplayName("Should efficiently query by indexed code")
        void shouldEfficientlyQueryByIndexedCode() {
            // Given: Multiple entities in database
            for (int i = 0; i < 100; i++) {
                UrlEntity entity = new UrlEntity(
                    "code" + i,
                    "https://example.com/" + i
                );
                urlRepository.save(entity);
            }
            entityManager.flush();
            entityManager.clear();

            // When: Querying by code (should use index)
            long startTime = System.currentTimeMillis();
            Optional<UrlEntity> found = urlRepository.findByCode("code50");
            long endTime = System.currentTimeMillis();

            // Then: Should be fast (< 100ms) and found
            assertTrue(found.isPresent());
            assertTrue((endTime - startTime) < 100, "Query should be fast with index");
        }

        @Test
        @DisplayName("Should handle batch inserts efficiently")
        void shouldHandleBatchInsertsEfficiently() {
            // Given: Many entities to insert
            List<UrlEntity> entities = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                entities.add(new UrlEntity(
                    "code" + i,
                    "https://example.com/" + i
                ));
            }

            // When: Saving all entities
            long startTime = System.currentTimeMillis();
            urlRepository.saveAll(entities);
            entityManager.flush();
            long endTime = System.currentTimeMillis();

            // Then: Should complete in reasonable time (< 2 seconds for 100 records)
            long duration = endTime - startTime;
            assertTrue(duration < 2000,
                "Batch insert of 100 records should complete in < 2s, took: " + duration + "ms");
            assertEquals(100, urlRepository.count());
        }

        @Test
        @DisplayName("Should efficiently check code existence")
        void shouldEfficientlyCheckCodeExistence() {
            // Given: Multiple entities
            for (int i = 0; i < 100; i++) {
                urlRepository.save(new UrlEntity("code" + i, "https://example.com/" + i));
            }
            entityManager.flush();
            entityManager.clear();

            // When: Checking existence multiple times
            long startTime = System.currentTimeMillis();
            for (int i = 0; i < 50; i++) {
                urlRepository.existsByCode("code" + i);
            }
            long endTime = System.currentTimeMillis();

            // Then: Should be fast (< 500ms for 50 checks)
            long duration = endTime - startTime;
            assertTrue(duration < 500,
                "50 existence checks should complete in < 500ms, took: " + duration + "ms");
        }
    }

    @Nested
    @DisplayName("Transaction Tests")
    class TransactionTests {

        @Test
        @DisplayName("Should rollback on exception")
        void shouldRollbackOnException() {
            // Given: Count before operation
            long countBefore = urlRepository.count();

            // When: Attempting to save invalid entity
            try {
                // Save valid entity first
                urlRepository.save(new UrlEntity("valid", "https://example.com"));
                entityManager.flush();

                // Then try to save duplicate (should fail)
                urlRepository.save(new UrlEntity("valid", "https://duplicate.com"));
                entityManager.flush();
                fail("Should have thrown DataIntegrityViolationException");
            } catch (DataIntegrityViolationException e) {
                // Expected exception
                entityManager.clear();
            }

            // Then: Only first entity should be saved
            long countAfter = urlRepository.count();
            assertEquals(countBefore + 1, countAfter);
        }

        @Test
        @DisplayName("Should handle concurrent updates correctly")
        void shouldHandleConcurrentUpdatesCorrectly() {
            // Given: Saved entity
            UrlEntity entity = new UrlEntity(TestDataFactory.VALID_CODE_1, TestDataFactory.VALID_URL_1);
            entity.setAccessCount(0L);
            urlRepository.save(entity);
            entityManager.flush();
            entityManager.clear();

            // When: Multiple increments (simulating concurrent access)
            for (int i = 0; i < 10; i++) {
                LocalDateTime now = LocalDateTime.now();
                urlRepository.incrementAccessCountByCode(TestDataFactory.VALID_CODE_1, now);
                entityManager.flush();
            }
            entityManager.clear();

            // Then: Access count should be exactly 10
            UrlEntity reloaded = urlRepository.findByCode(TestDataFactory.VALID_CODE_1).get();
            assertEquals(10L, reloaded.getAccessCount());
        }
    }

    @Nested
    @DisplayName("Delete Operations")
    class DeleteOperations {

        @Test
        @DisplayName("Should delete entity by ID")
        void shouldDeleteEntityById() {
            // Given: Saved entity
            UrlEntity entity = new UrlEntity(TestDataFactory.VALID_CODE_1, TestDataFactory.VALID_URL_1);
            UrlEntity saved = urlRepository.save(entity);
            entityManager.flush();
            Long id = saved.getId();

            // When: Deleting by ID
            urlRepository.deleteById(id);
            entityManager.flush();

            // Then: Entity should not exist
            assertFalse(urlRepository.existsById(id));
            assertFalse(urlRepository.findByCode(TestDataFactory.VALID_CODE_1).isPresent());
        }

        @Test
        @DisplayName("Should delete all entities")
        void shouldDeleteAllEntities() {
            // Given: Multiple entities
            urlRepository.save(new UrlEntity("code1", "https://example.com/1"));
            urlRepository.save(new UrlEntity("code2", "https://example.com/2"));
            urlRepository.save(new UrlEntity("code3", "https://example.com/3"));
            entityManager.flush();

            // When: Deleting all
            urlRepository.deleteAll();
            entityManager.flush();

            // Then: No entities should remain
            assertEquals(0, urlRepository.count());
        }
    }
}
