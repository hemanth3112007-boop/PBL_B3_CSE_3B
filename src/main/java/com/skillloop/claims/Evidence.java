package com.skillloop.claims;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.training.Trainee;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "evidences")
public class Evidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trainee_id", nullable = false)
    private Trainee employee;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "skill_claim_id")
    private SkillClaim skillClaim;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ClaimEnums.EvidenceType evidenceType = ClaimEnums.EvidenceType.OTHER;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 500)
    private String urlOrReference;

    @Column(length = 128)
    private String documentHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ClaimEnums.VisibilityState visibility = ClaimEnums.VisibilityState.PRIVATE;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Evidence() {}

    public Evidence(Trainee employee, SkillClaim skillClaim, ClaimEnums.EvidenceType evidenceType,
                    String title, String urlOrReference, ClaimEnums.VisibilityState visibility) {
        this.employee = employee;
        this.skillClaim = skillClaim;
        this.evidenceType = evidenceType;
        this.title = title;
        this.urlOrReference = urlOrReference;
        this.visibility = visibility != null ? visibility : ClaimEnums.VisibilityState.PRIVATE;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Trainee getEmployee() { return employee; }
    public void setEmployee(Trainee employee) { this.employee = employee; }
    public SkillClaim getSkillClaim() { return skillClaim; }
    public void setSkillClaim(SkillClaim skillClaim) { this.skillClaim = skillClaim; }
    public ClaimEnums.EvidenceType getEvidenceType() { return evidenceType; }
    public void setEvidenceType(ClaimEnums.EvidenceType evidenceType) { this.evidenceType = evidenceType; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getUrlOrReference() { return urlOrReference; }
    public void setUrlOrReference(String urlOrReference) { this.urlOrReference = urlOrReference; }
    public String getDocumentHash() { return documentHash; }
    public void setDocumentHash(String documentHash) { this.documentHash = documentHash; }
    public ClaimEnums.VisibilityState getVisibility() { return visibility; }
    public void setVisibility(ClaimEnums.VisibilityState visibility) { this.visibility = visibility; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
