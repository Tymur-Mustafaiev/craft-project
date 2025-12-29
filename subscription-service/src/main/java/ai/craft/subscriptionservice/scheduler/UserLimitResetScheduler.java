package ai.craft.subscriptionservice.scheduler;

import ai.craft.subscriptionservice.service.UserLimitService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserLimitResetScheduler {

    private final UserLimitService userLimitService;

    /** Ежедневный вызов сброса лимитов в 03:00 */
    @Scheduled(cron = "0 0 3 * * *")
    public void resetLimitsTask() {
        log.info("Scheduled task: resetting expired user limits...");
        userLimitService.resetExpiredLimits();
    }
}
