package com.nanolink.repository;

import com.nanolink.domain.UrlEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Spring Data JPA Repository for {@link UrlEntity}.
 *
 * Provides data access methods for URL entities including:
 * - Standard CRUD operations (inherited from JpaRepository)
 * - Custom query methods for finding and checking URLs by code
 * - Atomic increment operation for access count
 *
 * Business Rules:
 * - RN-001: Enforces unique short codes via database constraint
 * - RN-004: Provides atomic increment for access count
 *
 * @author Claude Code - @Dev
 * @version 1.0.0
 */
@Repository
public interface UrlRepository extends JpaRepository<UrlEntity, Long> {

    /**
     * Finds a URL entity by its short code.
     *
     * @param code the short code to search for
     * @return an Optional containing the URL entity if found, empty otherwise
     */
    Optional<UrlEntity> findByCode(String code);

    /**
     * Checks if a URL entity exists with the given short code.
     * More efficient than findByCode when only existence check is needed.
     *
     * @param code the short code to check
     * @return true if a URL with this code exists, false otherwise
     */
    boolean existsByCode(String code);

    /**
     * Atomically increments the access count for a URL by its code.
     *
     * This is a custom native query that performs the increment at the database level,
     * ensuring atomicity even under concurrent access. This is more efficient than
     * loading the entity, incrementing in memory, and saving back.
     *
     * Business Rule: RN-004 - Access count must be incremented atomically
     *
     * @param code the short code of the URL to increment
     * @param lastAccessedAt the timestamp to set as last access time
     * @return the number of rows affected (should be 1 if successful, 0 if code not found)
     */
    @Modifying
    @Query("""
        UPDATE UrlEntity u
        SET u.accessCount = u.accessCount + 1,
            u.lastAccessedAt = :lastAccessedAt,
            u.updatedAt = :lastAccessedAt
        WHERE u.code = :code
        """)
    int incrementAccessCountByCode(
        @Param("code") String code,
        @Param("lastAccessedAt") LocalDateTime lastAccessedAt
    );
}
