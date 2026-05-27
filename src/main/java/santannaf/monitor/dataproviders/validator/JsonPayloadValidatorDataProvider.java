package santannaf.monitor.dataproviders.validator;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.InvalidJsonException;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import org.springframework.stereotype.Component;
import santannaf.monitor.entities.ArrayMode;
import santannaf.monitor.entities.CompareReference;
import santannaf.monitor.entities.ValidationOperator;
import santannaf.monitor.entities.ValidationOutcome;
import santannaf.monitor.entities.ValidationPlan;
import santannaf.monitor.entities.ValidationRule;
import santannaf.monitor.providers.ValidateJsonPayloadProvider;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class JsonPayloadValidatorDataProvider implements ValidateJsonPayloadProvider {

    @Override
    public ValidationOutcome validate(Map<String, String> bodiesById, ValidationPlan plan, String defaultSourceId) {
        if (plan == null) {
            return ValidationOutcome.failure("missing validation plan");
        }
        List<ValidationRule> rules = plan.rules();
        if (rules == null || rules.isEmpty()) {
            return ValidationOutcome.failure("validation plan has no rules");
        }
        if (bodiesById == null || bodiesById.isEmpty()) {
            return ValidationOutcome.failure("no response bodies available");
        }
        Map<String, DocumentContext> documents = new HashMap<>();
        for (int index = 0; index < rules.size(); index++) {
            ValidationRule rule = rules.get(index);
            String source = rule.source() != null ? rule.source() : defaultSourceId;
            String prefix = rulePrefix(index, source, rule.jsonPath());
            ValidationOutcome outcome = evaluateRule(rule, source, prefix, bodiesById, documents, defaultSourceId);
            if (!outcome.success()) {
                return outcome;
            }
        }
        return ValidationOutcome.ok("all rules passed");
    }

    private ValidationOutcome evaluateRule(ValidationRule rule, String source, String prefix,
                                           Map<String, String> bodiesById,
                                           Map<String, DocumentContext> documents,
                                           String defaultSourceId) {
        if (rule.operator() == null) {
            return ValidationOutcome.failure(prefix + ": missing operator");
        }
        if (source == null || source.isBlank()) {
            return ValidationOutcome.failure(prefix + ": missing source");
        }
        DocumentContext document = documentFor(source, bodiesById, documents);
        if (document == null) {
            return ValidationOutcome.failure(prefix + ": source '" + source + "' has no response body");
        }
        Object leftValue;
        try {
            leftValue = document.read(rule.jsonPath());
        } catch (PathNotFoundException e) {
            return ValidationOutcome.failure(prefix + ": json path not found");
        } catch (RuntimeException e) {
            return ValidationOutcome.failure(prefix + ": error reading json path");
        }
        if (rule.operator() == ValidationOperator.EXISTS) {
            return leftValue == null
                    ? ValidationOutcome.failure(prefix + ": json path resolved to null")
                    : ValidationOutcome.ok(prefix + ": path exists");
        }
        Object rightValue;
        boolean compareMode = rule.compare() != null;
        if (compareMode) {
            CompareReference compare = rule.compare();
            String rightSource = compare.source() != null ? compare.source() : defaultSourceId;
            DocumentContext rightDocument = documentFor(rightSource, bodiesById, documents);
            if (rightDocument == null) {
                return ValidationOutcome.failure(prefix + ": compare source '" + rightSource + "' has no response body");
            }
            try {
                rightValue = rightDocument.read(compare.jsonPath());
            } catch (PathNotFoundException e) {
                return ValidationOutcome.failure(prefix + ": compare json path not found: " + compare.jsonPath());
            } catch (RuntimeException e) {
                return ValidationOutcome.failure(prefix + ": error reading compare json path");
            }
            if (rightValue == null) {
                return ValidationOutcome.failure(prefix + ": compare json path resolved to null: " + compare.jsonPath());
            }
        } else {
            rightValue = rule.expectedValue();
            if (rightValue == null) {
                return ValidationOutcome.failure(prefix + ": missing expected-value");
            }
        }

        if (leftValue == null) {
            return ValidationOutcome.failure(prefix + ": json path resolved to null");
        }
        if (leftValue instanceof List<?> list) {
            return evaluateArray(rule, prefix, list, rightValue, compareMode);
        }
        return applyOperator(rule.operator(), leftValue, rightValue, compareMode, prefix, null);
    }

    private ValidationOutcome evaluateArray(ValidationRule rule, String prefix, List<?> items,
                                            Object rightValue, boolean compareMode) {
        ArrayMode mode = rule.arrayMode();
        if (mode == null) {
            return ValidationOutcome.failure(prefix + ": json path resolves to array; declare array-mode (ALL or ANY)");
        }
        if (items.isEmpty()) {
            return mode == ArrayMode.ALL
                    ? ValidationOutcome.ok(prefix + ": empty array satisfies ALL")
                    : ValidationOutcome.failure(prefix + ": empty array fails ANY");
        }
        if (mode == ArrayMode.ALL) {
            for (int i = 0; i < items.size(); i++) {
                ValidationOutcome outcome = applyOperator(rule.operator(), items.get(i), rightValue, compareMode,
                        prefix, i);
                if (!outcome.success()) {
                    return outcome;
                }
            }
            return ValidationOutcome.ok(prefix + ": all items match");
        }
        ValidationOutcome lastFailure = null;
        for (int i = 0; i < items.size(); i++) {
            ValidationOutcome outcome = applyOperator(rule.operator(), items.get(i), rightValue, compareMode,
                    prefix, i);
            if (outcome.success()) {
                return ValidationOutcome.ok(prefix + ": at least one item matches");
            }
            lastFailure = outcome;
        }
        return lastFailure != null
                ? ValidationOutcome.failure(prefix + ": no item satisfied ANY")
                : ValidationOutcome.failure(prefix + ": no item satisfied ANY");
    }

    private ValidationOutcome applyOperator(ValidationOperator operator, Object leftValue, Object rightValue,
                                            boolean compareMode, String prefix, Integer itemIndex) {
        String location = itemIndex == null ? prefix : prefix + " item[" + itemIndex + "]";
        String rightAsString = rightValue == null ? null : rightValue.toString();
        return switch (operator) {
            case EQUALS -> equalityOutcome(leftValue, rightAsString, true, location, compareMode);
            case NOT_EQUALS -> equalityOutcome(leftValue, rightAsString, false, location, compareMode);
            case GREATER_THAN -> numericOutcome(leftValue, rightAsString, 1, location);
            case LESS_THAN -> numericOutcome(leftValue, rightAsString, -1, location);
            case EXISTS -> leftValue == null
                    ? ValidationOutcome.failure(location + ": value is null")
                    : ValidationOutcome.ok(location + ": exists");
        };
    }

    private ValidationOutcome equalityOutcome(Object node, String expectedValue, boolean expectMatch,
                                              String location, boolean compareMode) {
        Boolean equal = compareForEquality(node, expectedValue);
        if (equal == null) {
            return ValidationOutcome.failure(location + ": unsupported node type for equality: "
                    + node.getClass().getSimpleName());
        }
        if (equal == expectMatch) {
            return ValidationOutcome.ok(location + (expectMatch ? ": values match" : ": values differ as expected"));
        }
        String quoted = compareMode ? "compare value '" + expectedValue + "'" : "expected '" + expectedValue + "'";
        String detail = expectMatch
                ? quoted + " but found '" + node + "'"
                : "expected value to differ from '" + expectedValue + "'";
        return ValidationOutcome.failure(location + ": " + detail);
    }

    private Boolean compareForEquality(Object node, String expectedValue) {
        if (node instanceof String text) {
            return text.equals(expectedValue);
        }
        if (node instanceof Boolean booleanNode) {
            if (!"true".equalsIgnoreCase(expectedValue) && !"false".equalsIgnoreCase(expectedValue)) {
                return false;
            }
            return booleanNode.equals(Boolean.parseBoolean(expectedValue));
        }
        if (node instanceof Number numberNode) {
            BigDecimal expected = parseBigDecimal(expectedValue);
            if (expected == null) {
                return false;
            }
            return toBigDecimal(numberNode).compareTo(expected) == 0;
        }
        return null;
    }

    private ValidationOutcome numericOutcome(Object node, String expectedValue, int expectedSign, String location) {
        if (!(node instanceof Number numberNode)) {
            return ValidationOutcome.failure(location + ": expected numeric value at "
                    + node.getClass().getSimpleName());
        }
        BigDecimal expected = parseBigDecimal(expectedValue);
        if (expected == null) {
            return ValidationOutcome.failure(location + ": expected value must be numeric: '" + expectedValue + "'");
        }
        int comparison = Integer.signum(toBigDecimal(numberNode).compareTo(expected));
        if (comparison == expectedSign) {
            return ValidationOutcome.ok(location + ": numeric comparison satisfied");
        }
        String operatorName = expectedSign == 1 ? "greater than" : "less than";
        return ValidationOutcome.failure(location + ": value " + numberNode + " is not " + operatorName
                + " " + expected);
    }

    private DocumentContext documentFor(String source, Map<String, String> bodiesById,
                                        Map<String, DocumentContext> cache) {
        if (source == null) {
            return null;
        }
        DocumentContext cached = cache.get(source);
        if (cached != null) {
            return cached;
        }
        String body = bodiesById.get(source);
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            DocumentContext parsed = JsonPath.parse(body);
            cache.put(source, parsed);
            return parsed;
        } catch (InvalidJsonException e) {
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String rulePrefix(int index, String source, String jsonPath) {
        String safeSource = source == null ? "?" : source;
        String safePath = jsonPath == null ? "?" : jsonPath;
        return "rule[" + index + "] (" + safeSource + ":" + safePath + ")";
    }

    private static BigDecimal parseBigDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static BigDecimal toBigDecimal(Number number) {
        if (number instanceof BigDecimal big) {
            return big;
        }
        return new BigDecimal(number.toString());
    }
}
