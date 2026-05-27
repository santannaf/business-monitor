package santannaf.monitor.dataproviders.validator;

import org.junit.jupiter.api.Test;
import santannaf.monitor.entities.ValidationOperator;
import santannaf.monitor.entities.ValidationOutcome;
import santannaf.monitor.entities.ValidationRule;

import static org.assertj.core.api.Assertions.assertThat;

class JsonPayloadValidatorDataProviderTest {

    private final JsonPayloadValidatorDataProvider validator = new JsonPayloadValidatorDataProvider();

    @Test
    void equalsOnStringNodeMatches() {
        ValidationRule rule = new ValidationRule(200, "$.status", ValidationOperator.EQUALS, "OK");

        ValidationOutcome result = validator.validate("{\"status\":\"OK\"}", rule);

        assertThat(result.success()).isTrue();
    }

    @Test
    void equalsOnStringNodeFailsWhenDifferent() {
        ValidationRule rule = new ValidationRule(200, "$.status", ValidationOperator.EQUALS, "OK");

        ValidationOutcome result = validator.validate("{\"status\":\"FAIL\"}", rule);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("expected");
    }

    @Test
    void equalsOnNumberNodeMatches() {
        ValidationRule rule = new ValidationRule(200, "$.count", ValidationOperator.EQUALS, "42");

        ValidationOutcome result = validator.validate("{\"count\":42}", rule);

        assertThat(result.success()).isTrue();
    }

    @Test
    void equalsOnNumberNodeMatchesIgnoringTrailingZeros() {
        ValidationRule rule = new ValidationRule(200, "$.count", ValidationOperator.EQUALS, "42");

        ValidationOutcome result = validator.validate("{\"count\":42.0}", rule);

        assertThat(result.success()).isTrue();
    }

    @Test
    void equalsOnBooleanNodeMatches() {
        ValidationRule rule = new ValidationRule(200, "$.active", ValidationOperator.EQUALS, "true");

        ValidationOutcome result = validator.validate("{\"active\":true}", rule);

        assertThat(result.success()).isTrue();
    }

    @Test
    void notEqualsOnStringNodeSucceedsWhenDifferent() {
        ValidationRule rule = new ValidationRule(200, "$.status", ValidationOperator.NOT_EQUALS, "FAIL");

        ValidationOutcome result = validator.validate("{\"status\":\"OK\"}", rule);

        assertThat(result.success()).isTrue();
    }

    @Test
    void notEqualsOnStringNodeFailsWhenEqual() {
        ValidationRule rule = new ValidationRule(200, "$.status", ValidationOperator.NOT_EQUALS, "OK");

        ValidationOutcome result = validator.validate("{\"status\":\"OK\"}", rule);

        assertThat(result.success()).isFalse();
    }

    @Test
    void greaterThanOnNumberNodeSucceeds() {
        ValidationRule rule = new ValidationRule(200, "$.count", ValidationOperator.GREATER_THAN, "10");

        ValidationOutcome result = validator.validate("{\"count\":42}", rule);

        assertThat(result.success()).isTrue();
    }

    @Test
    void greaterThanOnNumberNodeFailsWhenEqual() {
        ValidationRule rule = new ValidationRule(200, "$.count", ValidationOperator.GREATER_THAN, "42");

        ValidationOutcome result = validator.validate("{\"count\":42}", rule);

        assertThat(result.success()).isFalse();
    }

    @Test
    void greaterThanOnNonNumericNodeFails() {
        ValidationRule rule = new ValidationRule(200, "$.status", ValidationOperator.GREATER_THAN, "10");

        ValidationOutcome result = validator.validate("{\"status\":\"OK\"}", rule);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("numeric");
    }

    @Test
    void greaterThanWithNonNumericExpectedValueFails() {
        ValidationRule rule = new ValidationRule(200, "$.count", ValidationOperator.GREATER_THAN, "abc");

        ValidationOutcome result = validator.validate("{\"count\":42}", rule);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("numeric");
    }

    @Test
    void lessThanOnNumberNodeSucceeds() {
        ValidationRule rule = new ValidationRule(200, "$.count", ValidationOperator.LESS_THAN, "100");

        ValidationOutcome result = validator.validate("{\"count\":42}", rule);

        assertThat(result.success()).isTrue();
    }

    @Test
    void lessThanOnNumberNodeFailsWhenEqual() {
        ValidationRule rule = new ValidationRule(200, "$.count", ValidationOperator.LESS_THAN, "42");

        ValidationOutcome result = validator.validate("{\"count\":42}", rule);

        assertThat(result.success()).isFalse();
    }

    @Test
    void existsSucceedsWhenPathResolvesToValue() {
        ValidationRule rule = new ValidationRule(200, "$.status", ValidationOperator.EXISTS, null);

        ValidationOutcome result = validator.validate("{\"status\":\"OK\"}", rule);

        assertThat(result.success()).isTrue();
    }

    @Test
    void existsFailsWhenPathMissing() {
        ValidationRule rule = new ValidationRule(200, "$.missing", ValidationOperator.EXISTS, null);

        ValidationOutcome result = validator.validate("{\"status\":\"OK\"}", rule);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("json path not found");
    }

    @Test
    void jsonPathMissingFailsForValueOperator() {
        ValidationRule rule = new ValidationRule(200, "$.missing", ValidationOperator.EQUALS, "OK");

        ValidationOutcome result = validator.validate("{\"status\":\"OK\"}", rule);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("json path not found");
    }

    @Test
    void invalidJsonPayloadFails() {
        ValidationRule rule = new ValidationRule(200, "$.status", ValidationOperator.EQUALS, "OK");

        ValidationOutcome result = validator.validate("not-a-json", rule);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("invalid JSON payload");
    }

    @Test
    void blankBodyFails() {
        ValidationRule rule = new ValidationRule(200, "$.status", ValidationOperator.EQUALS, "OK");

        ValidationOutcome result = validator.validate("", rule);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("invalid JSON payload");
    }

    @Test
    void nullBodyFails() {
        ValidationRule rule = new ValidationRule(200, "$.status", ValidationOperator.EQUALS, "OK");

        ValidationOutcome result = validator.validate(null, rule);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("invalid JSON payload");
    }
}
