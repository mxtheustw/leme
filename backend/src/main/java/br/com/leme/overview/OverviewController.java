package br.com.leme.overview;

import br.com.leme.web.CurrentUserId;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

@RestController
@RequestMapping("/api/overview")
class OverviewController {

    private final OverviewService overviewService;

    OverviewController(OverviewService overviewService) {
        this.overviewService = overviewService;
    }

    /** Ex.: GET /api/overview?month=2026-11. Sem month, o mês corrente. */
    @GetMapping
    OverviewResponse overview(@CurrentUserId Integer userId, @RequestParam(required = false) YearMonth month) {
        return overviewService.overview(userId, month);
    }
}
