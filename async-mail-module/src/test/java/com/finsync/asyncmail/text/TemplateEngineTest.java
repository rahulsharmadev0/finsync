package com.finsync.asyncmail.text;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TemplateEngineTest {

    private TemplateEngine engine;

    @BeforeEach
    void setUp() {
        engine = new TemplateEngine();
    }

    @Test
    void testSimpleSubstitution() {
        Map<String, Object> context = Map.of("name", "Rahul");
        String result = engine.render("test-simple.txt", context);
        assertEquals("Hello Rahul!", result);
    }

    @Test
    void testMultipleVariables() {
        Map<String, Object> context = Map.of(
                "username", "rsharma",
                "role", "ADMIN",
                "code", "1234");
        String result = engine.render("test-multiple.txt", context);
        assertEquals("User: rsharma, Role: ADMIN. Verification: 1234", result);
    }

    @Test
    void testMissingVariableDefaultsToEmpty() {
        // "Value is: [{{missing_val}}]"
        Map<String, Object> context = Collections.emptyMap();
        String result = engine.render("test-missing.txt", context);
        assertEquals("Value is: []", result);
    }

    @Test
    void testAdjacentTokens() {
        // "{{a}}{{b}}{{c}}"
        Map<String, Object> context = Map.of(
                "a", "1",
                "b", "2",
                "c", "3");
        String result = engine.render("test-edge.txt", context);
        assertEquals("123", result);
    }

    @Test
    void testRepeatedVariables() {
        // Reuse simple template but call render multiple times or if template had
        // repeated vars
        Map<String, Object> context = Map.of("name", "World");
        String result = engine.render("test-simple.txt", context);
        assertEquals("Hello World!", result);

        // Render again with different context to ensure cache doesn't lock values
        Map<String, Object> context2 = Map.of("name", "Java");
        String result2 = engine.render("test-simple.txt", context2);
        assertEquals("Hello Java!", result2);
    }

    @Test
    void testTemplateNotFound() {
        assertThrows(RuntimeException.class, () -> {
            engine.render("non-existent-template.txt", Collections.emptyMap());
        });
    }

    @Test
    void testNullContextValue() {
        // Context has key but value is null
        Map<String, Object> context = new HashMap<>();
        context.put("name", null);
        String result = engine.render("test-simple.txt", context);
        // Expect empty string for null value: "Hello !"
        assertEquals("Hello !", result);
    }
}
