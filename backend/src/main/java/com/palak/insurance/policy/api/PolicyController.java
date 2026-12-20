package com.palak.insurance.policy.api;

import com.palak.insurance.policy.api.dto.PolicyRequests;
import com.palak.insurance.policy.api.dto.PolicyResponse;
import com.palak.insurance.policy.api.dto.SubmitPolicyRequest;
import com.palak.insurance.policy.application.PolicyService;
import com.palak.insurance.policy.application.SubmitPolicyCommand;
import com.palak.insurance.policy.domain.ProductType;
import com.palak.insurance.policy.domain.RiskProfile;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** HTTP only: translate requests to service calls and entities to DTOs. No business rules here. */
@RestController
@RequestMapping("/api/v1/policies")
public class PolicyController {

    private final PolicyService service;

    public PolicyController(PolicyService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PolicyResponse submit(@Valid @RequestBody SubmitPolicyRequest r) {
        var command = new SubmitPolicyCommand(
                r.holderName(),
                r.product() == null ? ProductType.AUTO : r.product(),
                new RiskProfile(r.driverAge(), r.vehicleYear(), r.accidentsLast3Years()),
                PolicyMapper.money(r.coverageLimit()),
                r.paymentPlan());
        return PolicyMapper.toResponse(service.submit(command));
    }

    @GetMapping
    public List<PolicyResponse.Summary> recent() {
        return service.recent().stream().map(PolicyMapper::toSummary).toList();
    }

    @GetMapping("/{id}")
    public PolicyResponse get(@PathVariable Long id) {
        return PolicyMapper.toResponse(service.get(id));
    }

    @PostMapping("/{id}/quote")
    public PolicyResponse quote(@PathVariable Long id) {
        return PolicyMapper.toResponse(service.quote(id));
    }

    @PostMapping("/{id}/bind")
    public PolicyResponse bind(@PathVariable Long id) {
        return PolicyMapper.toResponse(service.bind(id));
    }

    @PostMapping("/{id}/issue")
    public PolicyResponse issue(@PathVariable Long id, @Valid @RequestBody PolicyRequests.Issue r) {
        return PolicyMapper.toResponse(service.issue(id, r.effectiveDate()));
    }

    @PostMapping("/{id}/cancel")
    public PolicyResponse cancel(@PathVariable Long id, @Valid @RequestBody PolicyRequests.Cancel r) {
        return PolicyMapper.toResponse(service.cancel(id, r.cancellationDate()));
    }

    @PatchMapping("/{id}/holder")
    public PolicyResponse rename(@PathVariable Long id, @Valid @RequestBody PolicyRequests.Rename r) {
        return PolicyMapper.toResponse(service.rename(id, r.holderName(), r.version()));
    }
}
