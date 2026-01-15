package com.nanolink.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

/**
 * Service responsible for generating random short codes using Base62 encoding.
 *
 * Base62 uses characters: a-z, A-Z, 0-9 (62 possible characters)
 * With 6 characters: 62^6 = 56,800,235,584 possible combinations
 *
 * Algorithm (from ADR-005):
 * - Uses SecureRandom for cryptographically strong random generation
 * - Generates codes of configurable length (default 6 characters)
 * - Thread-safe implementation
 *
 * Collision Probability (from ADR-005):
 * - With 1M URLs: 0.88% chance of at least one collision
 * - With 10M URLs: 62% chance of at least one collision
 * - Retry logic is handled by UrlService
 *
 * @author Claude Code - @Dev
 * @version 1.0.0
 */
@Service
public class ShortCodeGenerator {

    private static final Logger logger = LoggerFactory.getLogger(ShortCodeGenerator.class);

    /**
     * Base62 character set: lowercase + uppercase + digits.
     * Total: 62 characters (26 + 26 + 10)
     */
    private static final String BASE62_CHARACTERS =
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    /**
     * Default code length in characters.
     */
    private static final int DEFAULT_CODE_LENGTH = 6;

    /**
     * SecureRandom instance for cryptographically strong random number generation.
     * Thread-safe and can be shared across threads.
     */
    private final SecureRandom secureRandom;

    /**
     * Length of the generated short codes.
     */
    private final int codeLength;

    /**
     * Default constructor using default code length.
     */
    public ShortCodeGenerator() {
        this(DEFAULT_CODE_LENGTH);
    }

    /**
     * Constructor with custom code length.
     *
     * @param codeLength the desired length of generated codes
     */
    public ShortCodeGenerator(int codeLength) {
        this.secureRandom = new SecureRandom();
        this.codeLength = codeLength;
        logger.info("ShortCodeGenerator initialized with code length: {}", codeLength);
    }

    /**
     * Generates a random short code using Base62 encoding.
     *
     * Each character is randomly selected from the BASE62_CHARACTERS set,
     * resulting in a uniformly distributed random code.
     *
     * Thread-safety: This method is thread-safe. SecureRandom is designed
     * for concurrent use without external synchronization.
     *
     * @return a random Base62 string of configured length
     */
    public String generate() {
        StringBuilder code = new StringBuilder(codeLength);

        for (int i = 0; i < codeLength; i++) {
            int randomIndex = secureRandom.nextInt(BASE62_CHARACTERS.length());
            code.append(BASE62_CHARACTERS.charAt(randomIndex));
        }

        String generatedCode = code.toString();
        logger.debug("Generated short code: {}", generatedCode);

        return generatedCode;
    }

    /**
     * Gets the configured code length.
     *
     * @return the code length
     */
    public int getCodeLength() {
        return codeLength;
    }

    /**
     * Gets the size of the character set used (Base62 = 62 characters).
     *
     * @return the character set size
     */
    public int getCharacterSetSize() {
        return BASE62_CHARACTERS.length();
    }

    /**
     * Calculates the total number of possible combinations.
     *
     * Formula: characterSetSize ^ codeLength
     * Example: 62^6 = 56,800,235,584
     *
     * @return the total number of possible unique codes
     */
    public long getTotalCombinations() {
        return (long) Math.pow(getCharacterSetSize(), codeLength);
    }
}
