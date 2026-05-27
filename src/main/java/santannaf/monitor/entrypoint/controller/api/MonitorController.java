package santannaf.monitor.entrypoint.controller.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import santannaf.monitor.entities.CompareReference;
import santannaf.monitor.entities.DashboardConfig;
import santannaf.monitor.entities.HttpRequestDefinition;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorView;
import santannaf.monitor.entities.ValidationPlan;
import santannaf.monitor.entities.ValidationRule;
import santannaf.monitor.entrypoint.controller.api.dto.DashboardConfigResponse;
import santannaf.monitor.entrypoint.controller.api.dto.MonitorCompareResponse;
import santannaf.monitor.entrypoint.controller.api.dto.MonitorDetailResponse;
import santannaf.monitor.entrypoint.controller.api.dto.MonitorRequestResponse;
import santannaf.monitor.entrypoint.controller.api.dto.MonitorRuleResponse;
import santannaf.monitor.entrypoint.controller.api.dto.MonitorSummaryResponse;
import santannaf.monitor.entrypoint.controller.api.dto.TeamSummaryResponse;
import santannaf.monitor.usecases.ExecuteMonitorUseCase;
import santannaf.monitor.usecases.GetDashboardConfigUseCase;
import santannaf.monitor.usecases.GetMonitorUseCase;
import santannaf.monitor.usecases.ListMonitorsUseCase;
import santannaf.monitor.usecases.ListTeamsUseCase;

import java.util.List;

@RestController
@RequestMapping("/api")
public class MonitorController {

    private final ListMonitorsUseCase listMonitors;
    private final GetMonitorUseCase getMonitor;
    private final ListTeamsUseCase listTeams;
    private final ExecuteMonitorUseCase executeMonitor;
    private final GetDashboardConfigUseCase getDashboardConfig;

    public MonitorController(ListMonitorsUseCase listMonitors,
                             GetMonitorUseCase getMonitor,
                             ListTeamsUseCase listTeams,
                             ExecuteMonitorUseCase executeMonitor,
                             GetDashboardConfigUseCase getDashboardConfig) {
        this.listMonitors = listMonitors;
        this.getMonitor = getMonitor;
        this.listTeams = listTeams;
        this.executeMonitor = executeMonitor;
        this.getDashboardConfig = getDashboardConfig;
    }

    @GetMapping("/monitors")
    public List<MonitorSummaryResponse> listMonitors(@RequestParam(name = "team", required = false) String team) {
        return listMonitors.execute(team).stream().map(MonitorController::toSummary).toList();
    }

    @GetMapping("/monitors/{monitorId}")
    public MonitorDetailResponse getMonitor(@PathVariable("monitorId") String monitorId) {
        return toDetail(getMonitor.execute(monitorId));
    }

    @GetMapping("/teams")
    public List<TeamSummaryResponse> listTeams() {
        return listTeams.execute().stream()
                .map(team -> new TeamSummaryResponse(team.name(), team.monitorCount()))
                .toList();
    }

    @PostMapping("/monitors/{monitorId}/execute")
    public MonitorDetailResponse executeMonitor(@PathVariable("monitorId") String monitorId) {
        return toDetail(executeMonitor.execute(monitorId));
    }

    @GetMapping("/config/dashboard")
    public DashboardConfigResponse dashboardConfig() {
        DashboardConfig config = getDashboardConfig.execute();
        return new DashboardConfigResponse(config.applicationName(), config.refreshIntervalSeconds());
    }

    private static MonitorSummaryResponse toSummary(MonitorView view) {
        MonitorDefinition definition = view.definition();
        MonitorCurrentState state = view.state();
        return new MonitorSummaryResponse(
                definition.id(),
                definition.team(),
                definition.name(),
                definition.severity(),
                state.status(),
                state.awaitingFirstExecution(),
                state.lastExecutionAt());
    }

    private static MonitorDetailResponse toDetail(MonitorView view) {
        MonitorDefinition definition = view.definition();
        MonitorCurrentState state = view.state();
        ValidationPlan plan = definition.validation();
        return new MonitorDetailResponse(
                definition.id(),
                definition.team(),
                definition.name(),
                definition.description(),
                definition.severity(),
                definition.enabled(),
                definition.schedule() != null ? definition.schedule().cron() : null,
                plan != null ? plan.expectedHttpStatus() : 0,
                toRequestResponses(definition.requests()),
                plan != null ? toRuleResponses(plan.rules()) : List.of(),
                state.status(),
                state.awaitingFirstExecution(),
                state.lastExecutionAt(),
                state.durationMillis(),
                state.message(),
                state.errorMessage());
    }

    private static List<MonitorRequestResponse> toRequestResponses(List<HttpRequestDefinition> requests) {
        if (requests == null) {
            return List.of();
        }
        return requests.stream()
                .map(request -> new MonitorRequestResponse(
                        request.id(),
                        request.method(),
                        request.url(),
                        request.connectTimeoutMillis(),
                        request.readTimeoutMillis()))
                .toList();
    }

    private static List<MonitorRuleResponse> toRuleResponses(List<ValidationRule> rules) {
        if (rules == null) {
            return List.of();
        }
        return rules.stream()
                .map(rule -> new MonitorRuleResponse(
                        rule.source(),
                        rule.jsonPath(),
                        rule.operator() != null ? rule.operator().name() : null,
                        rule.expectedValue(),
                        rule.arrayMode() != null ? rule.arrayMode().name() : null,
                        toCompareResponse(rule.compare())))
                .toList();
    }

    private static MonitorCompareResponse toCompareResponse(CompareReference compare) {
        if (compare == null) {
            return null;
        }
        return new MonitorCompareResponse(compare.source(), compare.jsonPath());
    }
}
