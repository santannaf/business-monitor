package santannaf.monitor.entrypoint.controller.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import santannaf.monitor.entities.DashboardConfig;
import santannaf.monitor.entities.HttpRequestDefinition;
import santannaf.monitor.entities.MonitorCurrentState;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.MonitorSchedule;
import santannaf.monitor.entities.MonitorSeverity;
import santannaf.monitor.entities.MonitorStatus;
import santannaf.monitor.entities.MonitorView;
import santannaf.monitor.entities.TeamSummary;
import santannaf.monitor.entities.ValidationOperator;
import santannaf.monitor.entities.ValidationPlan;
import santannaf.monitor.entities.ValidationRule;
import santannaf.monitor.exceptions.MonitorNotFoundException;
import santannaf.monitor.usecases.ExecuteMonitorUseCase;
import santannaf.monitor.usecases.GetDashboardConfigUseCase;
import santannaf.monitor.usecases.GetMonitorUseCase;
import santannaf.monitor.usecases.ListMonitorsUseCase;
import santannaf.monitor.usecases.ListTeamsUseCase;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MonitorController.class)
class MonitorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListMonitorsUseCase listMonitors;

    @MockitoBean
    private GetMonitorUseCase getMonitor;

    @MockitoBean
    private ListTeamsUseCase listTeams;

    @MockitoBean
    private ExecuteMonitorUseCase executeMonitor;

    @MockitoBean
    private GetDashboardConfigUseCase getDashboardConfig;

    @Test
    void listMonitorsReturnsAllSummaries() throws Exception {
        MonitorView m1 = new MonitorView(
                definition("m1", "Saldo", "Saldo", "Saldo diario", MonitorSeverity.URGENT, true),
                stateOk("m1", Instant.parse("2026-05-01T10:00:00Z")));
        MonitorView m2 = new MonitorView(
                definition("m2", "Ordens", "Ordens", "Ordens", MonitorSeverity.ALERT, true),
                MonitorCurrentState.awaiting("m2"));
        when(listMonitors.execute(isNull())).thenReturn(List.of(m1, m2));

        mockMvc.perform(get("/api/monitors"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value("m1"))
                .andExpect(jsonPath("$[0].status").value("OK"))
                .andExpect(jsonPath("$[1].awaitingFirstExecution").value(true));
    }

    @Test
    void listMonitorsFiltersByTeam() throws Exception {
        MonitorView view = new MonitorView(
                definition("m1", "Saldo", "Saldo", "Saldo", MonitorSeverity.URGENT, true),
                stateOk("m1", Instant.parse("2026-05-01T10:00:00Z")));
        when(listMonitors.execute("Saldo")).thenReturn(List.of(view));

        mockMvc.perform(get("/api/monitors").param("team", "Saldo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].team").value("Saldo"));
    }

    @Test
    void getMonitorReturnsDetailWhenFound() throws Exception {
        MonitorView view = new MonitorView(
                definition("m1", "Saldo", "Saldo", "Saldo diario", MonitorSeverity.URGENT, true),
                new MonitorCurrentState("m1", MonitorStatus.OK,
                        Instant.parse("2026-05-01T10:00:00Z"), 12L, "values match", null, false));
        when(getMonitor.execute("m1")).thenReturn(view);

        mockMvc.perform(get("/api/monitors/m1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("m1"))
                .andExpect(jsonPath("$.cron").value("0 * * * * *"))
                .andExpect(jsonPath("$.expectedHttpStatus").value(200))
                .andExpect(jsonPath("$.requests.length()").value(1))
                .andExpect(jsonPath("$.requests[0].id").value("primary"))
                .andExpect(jsonPath("$.requests[0].url").value("http://service.local/api/health"))
                .andExpect(jsonPath("$.rules.length()").value(1))
                .andExpect(jsonPath("$.rules[0].source").value("primary"))
                .andExpect(jsonPath("$.rules[0].jsonPath").value("$.status"))
                .andExpect(jsonPath("$.rules[0].operator").value("EQUALS"))
                .andExpect(jsonPath("$.rules[0].expectedValue").value("OK"))
                .andExpect(jsonPath("$.method").doesNotExist())
                .andExpect(jsonPath("$.url").doesNotExist())
                .andExpect(jsonPath("$.jsonPath").doesNotExist());
    }

    @Test
    void getMonitorReturns404WhenUnknown() throws Exception {
        when(getMonitor.execute("missing")).thenThrow(new MonitorNotFoundException("missing"));

        mockMvc.perform(get("/api/monitors/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MONITOR_NOT_FOUND"));
    }

    @Test
    void listTeamsReturnsAllTeams() throws Exception {
        when(listTeams.execute()).thenReturn(List.of(
                new TeamSummary("Saldo", 1),
                new TeamSummary("Ordens", 2)
        ));

        mockMvc.perform(get("/api/teams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Saldo"))
                .andExpect(jsonPath("$[0].monitorCount").value(1));
    }

    @Test
    void executeMonitorReturnsUpdatedDetail() throws Exception {
        MonitorView view = new MonitorView(
                definition("m1", "Saldo", "Saldo", "Saldo", MonitorSeverity.URGENT, true),
                new MonitorCurrentState("m1", MonitorStatus.OK,
                        Instant.parse("2026-05-01T10:01:00Z"), 5L, "values match", null, false));
        when(executeMonitor.execute(eq("m1"))).thenReturn(view);

        mockMvc.perform(post("/api/monitors/m1/execute"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("m1"))
                .andExpect(jsonPath("$.status").value("OK"));
    }

    @Test
    void executeMonitorReturns404WhenUnknown() throws Exception {
        when(executeMonitor.execute("missing")).thenThrow(new MonitorNotFoundException("missing"));

        mockMvc.perform(post("/api/monitors/missing/execute"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MONITOR_NOT_FOUND"));
    }

    @Test
    void dashboardConfigReturnsApplicationNameAndRefreshInterval() throws Exception {
        when(getDashboardConfig.execute()).thenReturn(new DashboardConfig("Business Monitor", 60));

        mockMvc.perform(get("/api/config/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationName").value("Business Monitor"))
                .andExpect(jsonPath("$.refreshIntervalSeconds").value(60));
    }

    private static MonitorDefinition definition(String id,
                                                String team,
                                                String name,
                                                String description,
                                                MonitorSeverity severity,
                                                boolean enabled) {
        return new MonitorDefinition(
                id,
                team,
                name,
                description,
                enabled,
                severity,
                new MonitorSchedule("0 * * * * *", ZoneId.of("UTC")),
                List.of(new HttpRequestDefinition("primary", "GET", "http://service.local/api/health", 1000, 2000)),
                new ValidationPlan(200, List.of(new ValidationRule("primary", "$.status", ValidationOperator.EQUALS, "OK", null, null)))
        );
    }

    private static MonitorCurrentState stateOk(String id, Instant at) {
        return new MonitorCurrentState(id, MonitorStatus.OK, at, 12L, "values match", null, false);
    }
}
