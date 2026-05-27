package santannaf.monitor.entrypoint.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.support.CronTrigger;
import org.springframework.stereotype.Component;
import santannaf.monitor.entities.MonitorDefinition;
import santannaf.monitor.providers.InitializeAwaitingMonitorStateProvider;
import santannaf.monitor.providers.ListMonitorDefinitionsProvider;
import santannaf.monitor.usecases.RunMonitorCheckUseCase;

@Component
public class MonitorTriggerScheduler {

    private static final Logger log = LoggerFactory.getLogger(MonitorTriggerScheduler.class);

    private final TaskScheduler taskScheduler;
    private final ListMonitorDefinitionsProvider definitionsProvider;
    private final InitializeAwaitingMonitorStateProvider awaitingInitializer;
    private final RunMonitorCheckUseCase runCheck;

    public MonitorTriggerScheduler(TaskScheduler taskScheduler,
                                   ListMonitorDefinitionsProvider definitionsProvider,
                                   InitializeAwaitingMonitorStateProvider awaitingInitializer,
                                   RunMonitorCheckUseCase runCheck) {
        this.taskScheduler = taskScheduler;
        this.definitionsProvider = definitionsProvider;
        this.awaitingInitializer = awaitingInitializer;
        this.runCheck = runCheck;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void scheduleEnabledMonitors() {
        for (MonitorDefinition definition : definitionsProvider.findAll()) {
            awaitingInitializer.initializeAwaiting(definition.id());
        }
        for (MonitorDefinition definition : definitionsProvider.findEnabled()) {
            CronTrigger trigger = new CronTrigger(
                    definition.schedule().cron(),
                    definition.schedule().timeZone());
            taskScheduler.schedule(() -> safelyRun(definition), trigger);
            log.info("Scheduled monitor {} with cron '{}' timezone {}",
                    definition.id(),
                    definition.schedule().cron(),
                    definition.schedule().timeZone());
        }
    }

    private void safelyRun(MonitorDefinition definition) {
        try {
            runCheck.execute(definition);
        } catch (Throwable t) {
            log.warn("Unexpected error while running monitor {}", definition.id(), t);
        }
    }
}
