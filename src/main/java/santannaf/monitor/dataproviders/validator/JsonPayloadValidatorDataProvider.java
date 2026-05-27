package santannaf.monitor.dataproviders.validator;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.InvalidJsonException;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import org.springframework.stereotype.Component;
import santannaf.monitor.entities.ValidationOperator;
import santannaf.monitor.entities.ValidationOutcome;
import santannaf.monitor.entities.ValidationRule;
import santannaf.monitor.providers.ValidateJsonPayloadProvider;

import java.math.BigDecimal;

@Component
public class JsonPayloadValidatorDataProvider implements ValidateJsonPayloadProvider {

    @Override
    public ValidationOutcome validate(String body, ValidationRule rule) {
        if (rule == null || rule.operator() == null) {
            return ValidationOutcome.failure("missing validation rule");
        }
        if (body == null || body.isBlank()) {
            return ValidationOutcome.failure("invalid JSON payload");
        }
        DocumentContext document;
        try {
            document = JsonPath.parse(body);
        } catch (InvalidJsonException e) {
            return ValidationOutcome.failure("invalid JSON payload");
        } catch (RuntimeException e) {
            return ValidationOutcome.failure("unexpected error parsing payload");
        }
        try {
            return evaluate(document, rule);
        } catch (PathNotFoundException e) {
            return ValidationOutcome.failure("json path not found: " + rule.jsonPath());
        } catch (RuntimeException e) {
            return ValidationOutcome.failure("unexpected error validating payload");
        }
    }

    private ValidationOutcome evaluate(DocumentContext document, ValidationRule rule) {
        ValidationOperator operator = rule.operator();
        if (operator == ValidationOperator.EXISTS) {
            Object node = document.read(rule.jsonPath());
            return node == null
                    ? ValidationOutcome.failure("json path resolved to null: " + rule.jsonPath())
                    : ValidationOutcome.ok("path exists");
        }
        Object node = document.read(rule.jsonPath());
        if (node == null) {
            return ValidationOutcome.failure("json path resolved to null: " + rule.jsonPath());
        }
        return switch (operator) {
            case EQUALS -> equalityOutcome(node, rule.expectedValue(), true);
            case NOT_EQUALS -> equalityOutcome(node, rule.expectedValue(), false);
            case GREATER_THAN -> numericOutcome(node, rule.expectedValue(), 1);
            case LESS_THAN -> numericOutcome(node, rule.expectedValue(), -1);
            default -> throw new IllegalStateException("Unexpected value: " + operator);
        };
    }

    private ValidationOutcome equalityOutcome(Object node, String expectedValue, boolean expectMatch) {
        Boolean equal = compareForEquality(node, expectedValue);
        if (equal == null) {
            return ValidationOutcome.failure("unsupported node type for equality: " + node.getClass().getSimpleName());
        }
        if (equal == expectMatch) {
            return ValidationOutcome.ok(expectMatch ? "values match" : "values differ as expected");
        }
        String detail = expectMatch
                ? "expected '" + expectedValue + "' but found '" + node + "'"
                : "expected value to differ from '" + expectedValue + "'";
        return ValidationOutcome.failure(detail);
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

    private ValidationOutcome numericOutcome(Object node, String expectedValue, int expectedSign) {
        if (!(node instanceof Number numberNode)) {
            return ValidationOutcome.failure("expected numeric value at " + node.getClass().getSimpleName());
        }
        BigDecimal expected = parseBigDecimal(expectedValue);
        if (expected == null) {
            return ValidationOutcome.failure("expected value must be numeric: '" + expectedValue + "'");
        }
        int comparison = Integer.signum(toBigDecimal(numberNode).compareTo(expected));
        if (comparison == expectedSign) {
            return ValidationOutcome.ok("numeric comparison satisfied");
        }
        String operatorName = expectedSign == 1 ? "greater than" : "less than";
        return ValidationOutcome.failure("value " + numberNode + " is not " + operatorName + " " + expected);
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
