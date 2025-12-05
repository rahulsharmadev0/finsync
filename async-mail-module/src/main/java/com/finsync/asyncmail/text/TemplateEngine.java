package com.finsync.asyncmail.text;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A lightweight, framework-free template engine.
 * Parses templates once into static and dynamic tokens to avoid repetitive
 * regex scanning.
 * Supported syntax: {{variableName}}
 */
public class TemplateEngine {

    // Cache compiled templates to avoid re-parsing
    private static final Map<String, List<Token>> TEMPLATE_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Pattern TOKEN_PATTERN = Pattern.compile("\\{\\{\\s*(\\w+)\\s*}}");

    sealed interface Token permits StaticToken, VariableToken {
    }

    record StaticToken(String text) implements Token {
    }

    record VariableToken(String name) implements Token {
    }

    /**
     * Renders a template with the given context.
     * 
     * @param templateName Name of the template resource (classpath relative to
     *                     templates/)
     * @param context      Map of variable names to values
     * @return Rendered string
     */
    public String render(String templateName, Map<String, Object> context) {
        List<Token> tokens = TEMPLATE_CACHE.computeIfAbsent(templateName, this::parseTemplate);
        StringBuilder sb = new StringBuilder();
        for (Token token : tokens) {
            if (token instanceof StaticToken st) {
                sb.append(st.text());
            } else if (token instanceof VariableToken vt) {
                Object value = context.get(vt.name());
                sb.append(value != null ? value.toString() : "");
            }
        }
        return sb.toString();
    }

    private List<Token> parseTemplate(String templateName) {
        String content = loadResource(templateName);
        List<Token> tokens = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(content);
        int lastIndex = 0;

        while (matcher.find()) {
            // Add static text before the token
            if (matcher.start() > lastIndex) {
                tokens.add(new StaticToken(content.substring(lastIndex, matcher.start())));
            }
            // Add the variable token
            tokens.add(new VariableToken(matcher.group(1)));
            lastIndex = matcher.end();
        }
        // Add remaining static text
        if (lastIndex < content.length()) {
            tokens.add(new StaticToken(content.substring(lastIndex)));
        }
        return tokens;
    }

    private String loadResource(String templateName) {
        String path = "/templates/" + templateName;
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalArgumentException("Template not found: " + path);
            }
            return new String(is.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            throw new RuntimeException("Failed to load template: " + templateName, e);
        }
    }
}
