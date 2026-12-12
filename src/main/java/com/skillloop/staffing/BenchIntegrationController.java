package com.skillloop.staffing;

import com.skillloop.auth.User;
import com.skillloop.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staffing/bench")
@PreAuthorize("hasAnyRole('EMPLOYER', 'MANAGER', 'ADMIN')")
@Tag(name = "Bench Integrations & Alerts", description = "External capacity sync (Runn/Jira/CSV/Webhook) and Slack/Teams hold-expiry & roll-off alerts")
public class BenchIntegrationController {

    private final BenchIntegrationService integrationService;

    public BenchIntegrationController(BenchIntegrationService integrationService) {
        this.integrationService = integrationService;
    }

    @PostMapping("/sync/csv")
    @Operation(summary = "Sync external planner allocations and roll-off horizons via CSV payload")
    public ResponseEntity<ApiResponse<BenchIntegrationDtos.CapacitySyncResultView>> syncCsv(
            Authentication auth, @Valid @RequestBody BenchIntegrationDtos.CsvSyncRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("External CSV capacity sync completed",
                integrationService.syncCapacityCsv((User) auth.getPrincipal(), request)));
    }

    @PostMapping("/sync/webhook")
    @Operation(summary = "Sync external planner allocations and roll-off horizons via structured JSON webhook")
    public ResponseEntity<ApiResponse<BenchIntegrationDtos.CapacitySyncResultView>> syncWebhook(
            Authentication auth, @Valid @RequestBody BenchIntegrationDtos.WebhookSyncRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("External webhook capacity sync completed",
                integrationService.syncCapacityRecords((User) auth.getPrincipal(), request)));
    }

    @PostMapping("/alerts/dispatch")
    @Operation(summary = "Preview (dry-run) or dispatch Slack/Teams alerts for expiring soft-locks and upcoming roll-offs")
    public ResponseEntity<ApiResponse<BenchIntegrationDtos.AlertDispatchResultView>> dispatchAlerts(
            Authentication auth, @RequestBody(required = false) BenchIntegrationDtos.AlertDispatchRequest request) {
        BenchIntegrationDtos.AlertDispatchRequest req = request != null ? request : new BenchIntegrationDtos.AlertDispatchRequest();
        return ResponseEntity.ok(ApiResponse.ok("Bench alerts processed",
                integrationService.dispatchAlerts((User) auth.getPrincipal(), req)));
    }
}