package com.company.autoplatform.settings;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.company.autoplatform.common.BadRequestException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Request matching, template rendering and JSON helpers for {@link MockDomainService}.
 */
@Component
public class MockRequestMatcher {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper().findAndRegisterModules();
    private static final Pattern TEMPLATE_VARIABLE = Pattern.compile("\\{\\{\\s*([\\w.-]+)\\s*}}|\\$\\{\\s*([\\w.-]+)\\s*}");

boolean matchScenario(String matchJson, HttpServletRequest request, String body) {
    Map<String, String> rules = readStringMap(matchJson);
    String queryContains = rules.get("queryContains");
    if (queryContains != null && !Optional.ofNullable(request.getQueryString()).orElse("").contains(queryContains)) {
        return false;
    }
    String bodyContains = rules.get("bodyContains");
    if (bodyContains != null && !Optional.ofNullable(body).orElse("").contains(bodyContains)) {
        return false;
    }
    String headerName = rules.get("headerName");
    String headerValue = rules.get("headerValue");
    if (headerName != null && headerValue != null && !headerValue.equals(request.getHeader(headerName))) {
        return false;
    }
    if (!matchKeyValueRules(matchJson, "query", readQueryParams(request))) {
        return false;
    }
    if (!matchKeyValueRules(matchJson, "headers", readHeaders(request))) {
        return false;
    }
    if (!matchJsonPathRule(matchJson, body)) {
        return false;
    }
    return true;
}

boolean matchKeyValueRules(String matchJson, String fieldName, Map<String, String> actualValues) {
    JsonNode node = readJsonNode(matchJson);
    JsonNode expected = node == null ? null : node.get(fieldName);
    if (expected == null || expected.isNull() || expected.isMissingNode()) {
        return true;
    }
    if (!expected.isObject()) {
        return true;
    }
    var fields = expected.fields();
    while (fields.hasNext()) {
        Map.Entry<String, JsonNode> entry = fields.next();
        String actual = actualValues.get(entry.getKey());
        String expectedValue = entry.getValue().isTextual() ? entry.getValue().asText() : entry.getValue().toString();
        if (!expectedValue.equals(actual)) {
            return false;
        }
    }
    return true;
}

boolean matchJsonPathRule(String matchJson, String body) {
    JsonNode ruleRoot = readJsonNode(matchJson);
    if (ruleRoot == null) {
        return true;
    }
    String expression = textValue(ruleRoot, "bodyJsonPath");
    String expectedValue = textValue(ruleRoot, "bodyJsonValue");
    JsonNode jsonPathRules = ruleRoot.get("jsonPath");
    if (jsonPathRules != null && jsonPathRules.isObject()) {
        expression = textValue(jsonPathRules, "path");
        expectedValue = textValue(jsonPathRules, "value");
    }
    if (expression == null || expression.isBlank()) {
        return true;
    }
    JsonNode bodyRoot = readJsonNode(body);
    if (bodyRoot == null) {
        return false;
    }
    JsonNode actualNode = resolveSimpleJsonPath(bodyRoot, expression);
    if (actualNode == null || actualNode.isMissingNode() || actualNode.isNull()) {
        return false;
    }
    if (expectedValue == null) {
        return true;
    }
    String actualValue = actualNode.isTextual() ? actualNode.asText() : actualNode.toString();
    return expectedValue.equals(actualValue);
}

JsonNode resolveSimpleJsonPath(JsonNode root, String expression) {
    String normalized = expression.trim();
    if (normalized.startsWith("$.")) {
        normalized = normalized.substring(2);
    } else if (normalized.startsWith("$")) {
        normalized = normalized.substring(1);
    }
    if (normalized.startsWith(".")) {
        normalized = normalized.substring(1);
    }
    JsonNode current = root;
    for (String segment : normalized.split("\\.")) {
        if (segment.isBlank()) {
            continue;
        }
        current = current == null ? null : current.get(segment);
    }
    return current;
}

Map<String, String> buildTemplateVariables(MockScenarioEntity scenario, HttpServletRequest request, String body) {
    LinkedHashMap<String, String> variables = new LinkedHashMap<>();
    variables.putAll(readStringMap(scenario.getVariablesJson()));
    variables.putAll(readQueryParams(request));
    JsonNode bodyRoot = readJsonNode(body);
    if (bodyRoot != null && bodyRoot.isObject()) {
        bodyRoot.fields().forEachRemaining(entry -> {
            JsonNode value = entry.getValue();
            variables.putIfAbsent(entry.getKey(), value.isTextual() ? value.asText() : value.toString());
        });
    }
    return variables;
}

String renderTemplate(String template, Map<String, String> variables) {
    if (template == null || template.isBlank() || variables == null || variables.isEmpty()) {
        return Optional.ofNullable(template).orElse("");
    }
    Matcher matcher = TEMPLATE_VARIABLE.matcher(template);
    StringBuffer buffer = new StringBuffer();
    while (matcher.find()) {
        String key = matcher.group(1) == null ? matcher.group(2) : matcher.group(1);
        matcher.appendReplacement(buffer, Matcher.quoteReplacement(Optional.ofNullable(variables.get(key)).orElse("")));
    }
    matcher.appendTail(buffer);
    return buffer.toString();
}

Map<String, String> readQueryParams(HttpServletRequest request) {
    LinkedHashMap<String, String> params = new LinkedHashMap<>();
    String queryString = request.getQueryString();
    if (queryString == null || queryString.isBlank()) {
        return params;
    }
    for (String part : queryString.split("&")) {
        if (part.isBlank()) {
            continue;
        }
        String[] pair = part.split("=", 2);
        String key = URLDecoder.decode(pair[0], StandardCharsets.UTF_8);
        String value = pair.length > 1 ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8) : "";
        params.put(key, value);
    }
    return params;
}

Map<String, String> readHeaders(HttpServletRequest request) {
    LinkedHashMap<String, String> headers = new LinkedHashMap<>();
    Enumeration<String> names = request.getHeaderNames();
    while (names != null && names.hasMoreElements()) {
        String name = names.nextElement();
        headers.put(name, request.getHeader(name));
    }
    return headers;
}

Map<String, String> redactSensitiveHeaders(Map<String, String> headers) {
    LinkedHashMap<String, String> sanitized = new LinkedHashMap<>();
    headers.forEach((name, value) -> {
        String normalizedName = name.toLowerCase(Locale.ROOT);
        boolean sensitive = normalizedName.contains("authorization")
                || normalizedName.contains("cookie")
                || normalizedName.contains("token")
                || normalizedName.contains("secret")
                || normalizedName.contains("password")
                || normalizedName.contains("api-key")
                || normalizedName.contains("api_key");
        sanitized.put(name, sensitive ? "[REDACTED]" : value);
    });
    return sanitized;
}

boolean methodMatches(String configured, String method) {
    String normalized = normalizeMethod(configured);
    return "ANY".equals(normalized) || normalized.equals(method);
}

boolean pathMatches(String pattern, String path) {
    String normalizedPattern = normalizePath(pattern);
    String normalizedPath = normalizePath(path);
    if (normalizedPattern.endsWith("/**")) {
        return normalizedPath.startsWith(normalizedPattern.substring(0, normalizedPattern.length() - 3));
    }
    return normalizedPattern.equals(normalizedPath);
}

Map<String, String> readStringMap(String json) {
    if (json == null || json.isBlank()) {
        return Map.of();
    }
    try {
        return OBJECT_MAPPER.readValue(json, new TypeReference<>() {
        });
    } catch (JsonProcessingException exception) {
        return Map.of();
    }
}

JsonNode readJsonNode(String json) {
    if (json == null || json.isBlank()) {
        return null;
    }
    try {
        return OBJECT_MAPPER.readTree(json);
    } catch (JsonProcessingException exception) {
        return null;
    }
}

String textValue(JsonNode node, String fieldName) {
    JsonNode value = node == null ? null : node.get(fieldName);
    if (value == null || value.isNull()) {
        return null;
    }
    return value.isTextual() ? value.asText() : value.toString();
}

String toJson(Object value) {
    try {
        return OBJECT_MAPPER.writeValueAsString(value);
    } catch (JsonProcessingException exception) {
        return "{}";
    }
}

String blankToDefaultJson(String value, String fallback) {
    String text = blankToNull(value);
    return text == null ? fallback : text;
}

String normalizeMethod(String value) {
    String method = Optional.ofNullable(value).orElse("ANY").trim().toUpperCase(Locale.ROOT);
    if (!List.of("ANY", "GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS").contains(method)) {
        throw new BadRequestException("不支持的请求方法: " + method);
    }
    return method;
}

String normalizePath(String value) {
    String path = Optional.ofNullable(value).orElse("").trim();
    if (path.isEmpty()) {
        return "/";
    }
    return path.startsWith("/") ? path : "/" + path;
}

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
