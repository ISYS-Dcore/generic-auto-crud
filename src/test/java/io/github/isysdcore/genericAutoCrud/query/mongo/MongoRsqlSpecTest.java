package io.github.isysdcore.genericAutoCrud.query.mongo;

import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for RSQL wildcard-to-regex conversion in {@link MongoRsqlSpec}.
 */
class MongoRsqlSpecTest {

    @Test
    void wildcardActsAsMatchAll() {
        Pattern pattern = Pattern.compile(MongoRsqlSpec.wildcardToRegex("a*b"), Pattern.CASE_INSENSITIVE);

        assertTrue(pattern.matcher("ab").matches());
        assertTrue(pattern.matcher("aXYZb").matches());
        assertFalse(pattern.matcher("ba").matches());
    }

    @Test
    void regexMetacharactersAreTreatedLiterally() {
        Pattern dot = Pattern.compile(MongoRsqlSpec.wildcardToRegex("a.b"));
        assertTrue(dot.matcher("a.b").matches());
        assertFalse(dot.matcher("aXb").matches());

        Pattern paren = Pattern.compile(MongoRsqlSpec.wildcardToRegex("a(b"));
        assertTrue(paren.matcher("a(b").matches());
        assertFalse(paren.matcher("ab").matches());
        assertFalse(paren.matcher("aXb").matches());
    }

    @Test
    void multipleWildcardsAreSupported() {
        Pattern pattern = Pattern.compile(MongoRsqlSpec.wildcardToRegex("*hello*"), Pattern.CASE_INSENSITIVE);

        assertTrue(pattern.matcher("hello").matches());
        assertTrue(pattern.matcher("say hello world").matches());
        assertFalse(pattern.matcher("world").matches());
    }
}
