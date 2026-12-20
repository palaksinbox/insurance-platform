package com.palak.insurance.reporting.api;

import com.palak.insurance.reporting.application.ReportingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportingController {

    private final ReportingService service;

    public ReportingController(ReportingService service) {
        this.service = service;
    }

    @GetMapping("/dashboard")
    public ReportingService.Dashboard dashboard() {
        return service.dashboard();
    }

    @GetMapping("/loss-ratio")
    public List<ReportingService.MonthlyLossRatio> lossRatio(@RequestParam(defaultValue = "6") int months) {
        return service.lossRatioByMonth(Math.min(months, 24));
    }
}
