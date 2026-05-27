package santannaf.monitor.dataproviders.validator;

import org.junit.jupiter.api.Test;
import santannaf.monitor.entities.ArrayMode;
import santannaf.monitor.entities.CompareReference;
import santannaf.monitor.entities.ValidationOperator;
import santannaf.monitor.entities.ValidationOutcome;
import santannaf.monitor.entities.ValidationPlan;
import santannaf.monitor.entities.ValidationRule;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JsonPayloadValidatorDataProviderTest {

    private static final String DEFAULT_SOURCE = "primary";

    private final JsonPayloadValidatorDataProvider validator = new JsonPayloadValidatorDataProvider();

    @Test
    void equalsOnStringNodeMatches() {
        ValidationOutcome result = runSingle(
                rule("$.status", ValidationOperator.EQUALS, "OK", null, null),
                "{\"status\":\"OK\"}");

        assertThat(result.success()).isTrue();
    }

    @Test
    void equalsOnStringNodeFailsWhenDifferent() {
        ValidationOutcome result = runSingle(
                rule("$.status", ValidationOperator.EQUALS, "OK", null, null),
                "{\"status\":\"FAIL\"}");

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("expected");
    }

    @Test
    void equalsOnNumberNodeMatches() {
        ValidationOutcome result = runSingle(
                rule("$.count", ValidationOperator.EQUALS, "42", null, null),
                "{\"count\":42}");

        assertThat(result.success()).isTrue();
    }

    @Test
    void equalsOnBooleanNodeMatches() {
        ValidationOutcome result = runSingle(
                rule("$.active", ValidationOperator.EQUALS, "true", null, null),
                "{\"active\":true}");

        assertThat(result.success()).isTrue();
    }

    @Test
    void greaterThanOnNumberNodeSucceeds() {
        ValidationOutcome result = runSingle(
                rule("$.count", ValidationOperator.GREATER_THAN, "10", null, null),
                "{\"count\":42}");

        assertThat(result.success()).isTrue();
    }

    @Test
    void lessThanOnNumberNodeSucceeds() {
        ValidationOutcome result = runSingle(
                rule("$.count", ValidationOperator.LESS_THAN, "100", null, null),
                "{\"count\":42}");

        assertThat(result.success()).isTrue();
    }

    @Test
    void existsSucceedsWhenPathResolvesToValue() {
        ValidationOutcome result = runSingle(
                rule("$.status", ValidationOperator.EXISTS, null, null, null),
                "{\"status\":\"OK\"}");

        assertThat(result.success()).isTrue();
    }

    @Test
    void existsFailsWhenPathMissing() {
        ValidationOutcome result = runSingle(
                rule("$.missing", ValidationOperator.EXISTS, null, null, null),
                "{\"status\":\"OK\"}");

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("json path not found");
    }

    @Test
    void invalidJsonPayloadFails() {
        ValidationOutcome result = runSingle(
                rule("$.status", ValidationOperator.EQUALS, "OK", null, null),
                "not-a-json");

        assertThat(result.success()).isFalse();
    }

    @Test
    void arrayModeAllSucceedsWhenAllItemsMatch() {
        String body = "{\"content\":["
                + "{\"state\":\"ACTIVE\"},{\"state\":\"ACTIVE\"}]}";

        ValidationOutcome result = runSingle(
                rule("$.content[*].state", ValidationOperator.EQUALS, "ACTIVE", ArrayMode.ALL, null),
                body);

        assertThat(result.success()).isTrue();
    }

    @Test
    void arrayModeAllFailsWhenOneItemDiffers() {
        String body = "{\"content\":["
                + "{\"state\":\"ACTIVE\"},{\"state\":\"INACTIVE\"}]}";

        ValidationOutcome result = runSingle(
                rule("$.content[*].state", ValidationOperator.EQUALS, "ACTIVE", ArrayMode.ALL, null),
                body);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("item[1]");
    }

    @Test
    void arrayModeAnySucceedsWhenAtLeastOneMatches() {
        String body = "{\"content\":["
                + "{\"state\":\"INACTIVE\"},{\"state\":\"ACTIVE\"}]}";

        ValidationOutcome result = runSingle(
                rule("$.content[*].state", ValidationOperator.EQUALS, "ACTIVE", ArrayMode.ANY, null),
                body);

        assertThat(result.success()).isTrue();
    }

    @Test
    void arrayModeAnyFailsWhenNoneMatch() {
        String body = "{\"content\":["
                + "{\"state\":\"INACTIVE\"},{\"state\":\"INACTIVE\"}]}";

        ValidationOutcome result = runSingle(
                rule("$.content[*].state", ValidationOperator.EQUALS, "ACTIVE", ArrayMode.ANY, null),
                body);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("no item satisfied ANY");
    }

    @Test
    void arrayWithoutArrayModeFails() {
        String body = "{\"content\":["
                + "{\"state\":\"ACTIVE\"}]}";

        ValidationOutcome result = runSingle(
                rule("$.content[*].state", ValidationOperator.EQUALS, "ACTIVE", null, null),
                body);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("array-mode");
    }

    @Test
    void compareBetweenTwoResponsesSucceedsWhenEqual() {
        ValidationRule rule = new ValidationRule(
                "one", "$.ITEM_ONE", ValidationOperator.EQUALS, null, null,
                new CompareReference("two", "$.ITEM_TWO"));
        ValidationPlan plan = new ValidationPlan(200, List.of(rule));
        Map<String, String> bodies = Map.of(
                "one", "{\"ITEM_ONE\":\"OK\"}",
                "two", "{\"ITEM_TWO\":\"OK\"}");

        ValidationOutcome result = validator.validate(bodies, plan, "one");

        assertThat(result.success()).isTrue();
    }

    @Test
    void compareBetweenTwoResponsesFailsWhenDifferent() {
        ValidationRule rule = new ValidationRule(
                "one", "$.ITEM_ONE", ValidationOperator.EQUALS, null, null,
                new CompareReference("two", "$.ITEM_TWO"));
        ValidationPlan plan = new ValidationPlan(200, List.of(rule));
        Map<String, String> bodies = Map.of(
                "one", "{\"ITEM_ONE\":\"OK\"}",
                "two", "{\"ITEM_TWO\":\"FAIL\"}");

        ValidationOutcome result = validator.validate(bodies, plan, "one");

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("compare value 'FAIL'");
    }

    @Test
    void compareWithArrayModeIteratesLeftSide() {
        ValidationRule rule = new ValidationRule(
                "left", "$.values[*]", ValidationOperator.EQUALS, null, ArrayMode.ALL,
                new CompareReference("right", "$.expected"));
        ValidationPlan plan = new ValidationPlan(200, List.of(rule));
        Map<String, String> bodies = Map.of(
                "left", "{\"values\":[\"X\",\"X\"]}",
                "right", "{\"expected\":\"X\"}");

        ValidationOutcome result = validator.validate(bodies, plan, "left");

        assertThat(result.success()).isTrue();
    }

    @Test
    void explicitSourceIsUsed() {
        ValidationRule rule = new ValidationRule(
                "secondary", "$.value", ValidationOperator.EQUALS, "B", null, null);
        ValidationPlan plan = new ValidationPlan(200, List.of(rule));
        Map<String, String> bodies = Map.of(
                "primary", "{\"value\":\"A\"}",
                "secondary", "{\"value\":\"B\"}");

        ValidationOutcome result = validator.validate(bodies, plan, "primary");

        assertThat(result.success()).isTrue();
    }

    @Test
    void multipleRulesAllPassing() {
        ValidationPlan plan = new ValidationPlan(200, List.of(
                rule("$.ITEM_A", ValidationOperator.EQUALS, "OK", null, null),
                rule("$.ITEM_B", ValidationOperator.EQUALS, "OK", null, null)));
        Map<String, String> bodies = Map.of(DEFAULT_SOURCE, "{\"ITEM_A\":\"OK\",\"ITEM_B\":\"OK\"}");

        ValidationOutcome result = validator.validate(bodies, plan, DEFAULT_SOURCE);

        assertThat(result.success()).isTrue();
    }

    @Test
    void multipleRulesFailFastOnSecondRule() {
        ValidationPlan plan = new ValidationPlan(200, List.of(
                rule("$.ITEM_A", ValidationOperator.EQUALS, "OK", null, null),
                rule("$.ITEM_B", ValidationOperator.EQUALS, "OK", null, null)));
        Map<String, String> bodies = Map.of(DEFAULT_SOURCE, "{\"ITEM_A\":\"OK\",\"ITEM_B\":\"FAIL\"}");

        ValidationOutcome result = validator.validate(bodies, plan, DEFAULT_SOURCE);

        assertThat(result.success()).isFalse();
        assertThat(result.message()).contains("rule[1]");
    }

    private ValidationOutcome runSingle(ValidationRule rule, String body) {
        ValidationPlan plan = new ValidationPlan(200, List.of(rule));
        Map<String, String> bodies = Map.of(DEFAULT_SOURCE, body == null ? "" : body);
        return validator.validate(bodies, plan, DEFAULT_SOURCE);
    }

    private static ValidationRule rule(String jsonPath, ValidationOperator operator, String expectedValue,
                                       ArrayMode arrayMode, CompareReference compare) {
        return new ValidationRule(DEFAULT_SOURCE, jsonPath, operator, expectedValue, arrayMode, compare);
    }
}
