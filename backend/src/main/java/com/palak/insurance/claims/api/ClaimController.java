package com.palak.insurance.claims.api;

import com.palak.insurance.claims.application.ClaimService;
import com.palak.insurance.claims.domain.Claim;
import com.palak.insurance.claims.domain.ClaimRiskAssessor;
import com.palak.insurance.shared.money.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ClaimController {

    private final ClaimService service;

    public ClaimController(ClaimService service) {
        this.service = service;
    }

    public record ReportRequest(@NotNull Long policyId,
                                @NotNull LocalDate lossDate,
                                @NotBlank @Size(max = 500) String description,
                                @NotNull @Positive BigDecimal claimedAmount) {
    }

    public record ApproveRequest(@NotNull @Positive BigDecimal amount) {
    }

    public record RiskResponse(int score, String level, List<Reason> reasons, boolean fastTrackEligible) {
        public record Reason(String label, int points) {
        }

        static RiskResponse from(ClaimRiskAssessor.Assessment a) {
            return new RiskResponse(a.score(), a.level().name(),
                    a.factors().stream().map(f -> new Reason(f.label(), f.points())).toList(),
                    a.fastTrackEligible());
        }
    }

    public record ClaimResponse(Long id, String claimNumber, Long policyId, String policyNumber,
                                LocalDate lossDate, LocalDate reportedOn, String description,
                                BigDecimal claimedAmount, BigDecimal approvedAmount,
                                String status, RiskResponse risk, List<String> allowedActions) {

        static ClaimResponse from(Claim c) {
            return new ClaimResponse(c.getId(), c.claimNumber(), c.policyId(), c.policyNumber(),
                    c.lossDate(), c.reportedOn(), c.description(),
                    c.claimedAmount().amount(),
                    c.approvedAmount().map(Money::amount).orElse(null),
                    c.status().name(),
                    c.riskAssessment().map(RiskResponse::from).orElse(null),
                    c.allowedNext().stream().map(s -> switch (s) {
                        case APPROVED -> "APPROVE";
                        case DENIED -> "DENY";
                        case PAID -> "PAY";
                        case CLOSED -> "CLOSE";
                        default -> s.name();
                    }).toList());
        }
    }

    @PostMapping("/claims")
    @ResponseStatus(HttpStatus.CREATED)
    public ClaimResponse report(@Valid @RequestBody ReportRequest r) {
        var cmd = new ClaimService.ReportClaimCommand(r.policyId(), r.lossDate(), r.description(),
                new Money(r.claimedAmount()));
        return ClaimResponse.from(service.report(cmd));
    }

    @GetMapping("/claims")
    public List<ClaimResponse> recent() {
        return service.recent().stream().map(ClaimResponse::from).toList();
    }

    @GetMapping("/claims/awaiting-decision")
    public List<ClaimResponse> awaitingDecision() {
        return service.awaitingDecision().stream().map(ClaimResponse::from).toList();
    }

    @GetMapping("/claims/{id}")
    public ClaimResponse get(@PathVariable Long id) {
        return ClaimResponse.from(service.get(id));
    }

    @GetMapping("/policies/{policyId}/claims")
    public List<ClaimResponse> forPolicy(@PathVariable Long policyId) {
        return service.forPolicy(policyId).stream().map(ClaimResponse::from).toList();
    }

    @PostMapping("/claims/{id}/approve")
    public ClaimResponse approve(@PathVariable Long id, @Valid @RequestBody ApproveRequest r) {
        return ClaimResponse.from(service.approve(id, new Money(r.amount())));
    }

    @PostMapping("/claims/{id}/deny")
    public ClaimResponse deny(@PathVariable Long id) {
        return ClaimResponse.from(service.deny(id));
    }

    @PostMapping("/claims/{id}/pay")
    public ClaimResponse pay(@PathVariable Long id) {
        return ClaimResponse.from(service.pay(id));
    }

    @PostMapping("/claims/{id}/close")
    public ClaimResponse close(@PathVariable Long id) {
        return ClaimResponse.from(service.close(id));
    }
}
