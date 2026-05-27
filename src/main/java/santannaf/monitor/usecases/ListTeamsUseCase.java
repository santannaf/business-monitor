package santannaf.monitor.usecases;

import jakarta.inject.Named;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.entities.TeamSummary;
import santannaf.monitor.providers.ListMonitorDefinitionsProvider;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Named
public class ListTeamsUseCase {

    private final ListMonitorDefinitionsProvider definitionsProvider;

    public ListTeamsUseCase(ListMonitorDefinitionsProvider definitionsProvider) {
        this.definitionsProvider = definitionsProvider;
    }

    public List<TeamSummary> execute() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (MonitorDefinition definition : definitionsProvider.findAll()) {
            counts.merge(definition.team(), 1, Integer::sum);
        }
        return counts.entrySet().stream()
                .sorted(Comparator.comparing(Map.Entry::getKey, String.CASE_INSENSITIVE_ORDER))
                .map(entry -> new TeamSummary(entry.getKey(), entry.getValue()))
                .toList();
    }
}
