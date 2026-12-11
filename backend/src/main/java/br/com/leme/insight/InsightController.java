package br.com.leme.insight;

import br.com.leme.web.CurrentUserId;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
class InsightController {

    private final InsightService insightService;

    InsightController(InsightService insightService) {
        this.insightService = insightService;
    }

    @GetMapping("/subscriptions")
    List<Subscription> subscriptions(@CurrentUserId Integer userId) {
        return insightService.subscriptions(userId);
    }

    @GetMapping("/alerts")
    List<AlertResponse> alerts(
            @CurrentUserId Integer userId,
            @RequestParam(defaultValue = "30")
            @Min(value = 1, message = "O limite mínimo é 1.")
            @Max(value = 100, message = "O limite máximo é 100.") int limit) {
        return insightService.latestAlerts(userId, limit).stream().map(AlertResponse::from).toList();
    }

    @GetMapping("/alerts/unread-count")
    UnreadCountResponse unreadCount(@CurrentUserId Integer userId) {
        return new UnreadCountResponse(insightService.unreadAlerts(userId));
    }

    @PostMapping("/alerts/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markAllRead(@CurrentUserId Integer userId) {
        insightService.markAllAlertsRead(userId);
    }
}
