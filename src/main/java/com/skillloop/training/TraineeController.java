package com.skillloop.training;

import com.skillloop.common.ApiResponse;
import com.skillloop.config.OwnershipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/trainees")
@Tag(name = "Trainee Management", description = "Trainee records, demographics, consent-based tracking, and deactivation")
@SecurityRequirement(name = "bearerAuth")
public class TraineeController {

    private final TraineeService traineeService;
    private final OwnershipService ownershipService;

    public TraineeController(TraineeService traineeService, OwnershipService ownershipService) {
        this.traineeService = traineeService;
        this.ownershipService = ownershipService;
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<Trainee>> getMyProfile(Authentication authentication) {
        Long traineeId = ownershipService.resolveAuthenticatedTraineeId(authentication);
        return ResponseEntity.ok(ApiResponse.ok(traineeService.getTraineeById(traineeId, authentication)));
    }

    @GetMapping
    @Operation(summary = "Get list of registered trainees (STAFF or ADMIN only)")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    public ResponseEntity<ApiResponse<List<Trainee>>> getAllTrainees(
            @RequestParam(required = false, defaultValue = "false") boolean includeInactive) {
        return ResponseEntity.ok(ApiResponse.ok(traineeService.getAllTrainees(includeInactive)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get trainee profile by ID (STAFF/ADMIN or Owner Trainee)")
    public ResponseEntity<ApiResponse<Trainee>> getTraineeById(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.ok(traineeService.getTraineeById(id, authentication)));
    }

    @GetMapping("/district/{district}")
    @Operation(summary = "Get trainees filtered by district (STAFF or ADMIN only)")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    public ResponseEntity<ApiResponse<List<Trainee>>> getTraineesByDistrict(@PathVariable String district) {
        return ResponseEntity.ok(ApiResponse.ok(traineeService.getTraineesByDistrict(district)));
    }

    @PostMapping
    @Operation(summary = "Register a new trainee with consent record (STAFF or ADMIN only)")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    public ResponseEntity<ApiResponse<Trainee>> registerTrainee(@Valid @RequestBody TrainingDtos.CreateTraineeRequest request) {
        Trainee registered = traineeService.registerTrainee(request);
        return ResponseEntity.ok(ApiResponse.ok("Trainee registered successfully", registered));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update trainee profile (STAFF/ADMIN or Owner Trainee)")
    public ResponseEntity<ApiResponse<Trainee>> updateTrainee(
            @PathVariable Long id,
            @RequestBody TrainingDtos.UpdateTraineeRequest request,
            Authentication authentication) {
        Trainee updated = traineeService.updateTrainee(id, request, authentication);
        return ResponseEntity.ok(ApiResponse.ok("Trainee profile updated successfully", updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft deactivation of trainee record (STAFF or ADMIN only)")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    public ResponseEntity<ApiResponse<String>> deactivateTrainee(@PathVariable Long id) {
        traineeService.deactivateTrainee(id);
        return ResponseEntity.ok(ApiResponse.ok("Trainee deactivated successfully", "Trainee ID " + id + " marked as inactive."));
    }

    @PostMapping(value = "/import-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Bulk import trainee records from a CSV file (STAFF or ADMIN only)")
    @PreAuthorize("hasAnyRole('ADMIN', 'INSTITUTE_STAFF')")
    public ResponseEntity<ApiResponse<List<Trainee>>> importTraineesCsv(@RequestParam("file") MultipartFile file) {
        List<TrainingDtos.CreateTraineeRequest> requests = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int row = 0;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                row++;
                if (row == 1 && line.startsWith("\uFEFF")) {
                    line = line.substring(1);
                }
                if (requests.size() >= 500) {
                    throw new IllegalArgumentException("CSV import is limited to 500 trainees per upload");
                }
                List<String> cols = parseCsvRow(line);
                if (row == 1 && cols.get(0).equalsIgnoreCase("firstName")) {
                    continue;
                }
                if (cols.size() != 7 || !List.of("true", "false").contains(cols.get(6).toLowerCase())) {
                    throw new IllegalArgumentException("Row " + row + " needs firstName,lastName,email,phone,district,educationLevel,consentGiven (true/false)");
                }
                if (cols.get(0).isBlank() || cols.get(1).isBlank() || cols.get(2).isBlank() || cols.get(3).isBlank()) {
                    throw new IllegalArgumentException("Row " + row + " is missing a required name, email, or phone");
                }
                if (!cols.get(2).matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                    throw new IllegalArgumentException("Row " + row + " has an invalid email address: " + cols.get(2));
                }

                TrainingDtos.CreateTraineeRequest req = new TrainingDtos.CreateTraineeRequest();
                req.setTraineeCode("TRN-CSV-" + java.util.UUID.randomUUID().toString().substring(0, 12));
                req.setFirstName(cols.get(0));
                req.setLastName(cols.get(1));
                req.setEmail(cols.get(2));
                req.setPhone(cols.get(3));
                req.setDistrict(cols.get(4));
                req.setEducationLevel(cols.get(5));
                req.setConsentGiven(Boolean.parseBoolean(cols.get(6)));
                requests.add(req);
            }
            List<Trainee> imported = traineeService.importTrainees(requests);
            return ResponseEntity.ok(ApiResponse.ok("Imported " + imported.size() + " trainees", imported));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error("CSV import failed: " + e.getMessage()));
        }
    }

    private static List<String> parseCsvRow(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (ch == ',' && !quoted) {
                values.add(cell.toString().trim());
                cell.setLength(0);
            } else {
                cell.append(ch);
            }
        }
        if (quoted) throw new IllegalArgumentException("Unclosed quoted CSV field");
        values.add(cell.toString().trim());
        return values;
    }
}
