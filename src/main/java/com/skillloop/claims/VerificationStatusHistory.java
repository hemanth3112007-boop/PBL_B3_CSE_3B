package com.skillloop.claims;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "verification_status_history")
public class VerificationStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "verification_request_id", nullable = false)
    private VerificationRequest verificationRequest;

    @Enumerated(EnumType.STRING)
    @Column(length = 40)
    private ClaimEnums.VerificationStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ClaimEnums.VerificationStatus toStatus;

    @Column(length = 80)
    private String changedBy;

    @Column(length = 500)
    private String reason;

    @Column(nullable = false, updatable = false)
    private LocalDateTime changedAt = LocalDateTime.now();

    public VerificationStatusHistory() {}

    public VerificationStatusHistory(VerificationRequest verificationRequest,
                                     ClaimEnums.VerificationStatus fromStatus,
                                     ClaimEnums.VerificationStatus toStatus,
                                     String changedBy,
                                     String reason) {
        this.verificationRequest = verificationRequest;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
        this.reason = reason;
        this.changedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public ClaimEnums.VerificationStatus getFromStatus() { return fromStatus; }
    public ClaimEnums.VerificationStatus getToStatus() { return toStatus; }
    public String getChangedBy() { return changedBy; }
    public String getReason() { return reason; }
    public LocalDateTime getChangedAt() { return changedAt; }
}
