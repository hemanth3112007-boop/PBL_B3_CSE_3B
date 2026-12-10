package com.skillloop.staffing;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.skillloop.skills.Skill;
import com.skillloop.skills.SkillEnums;
import jakarta.persistence.*;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "project_roles")
public class ProjectRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false, length = 150)
    private String title;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "project_role_required_skills",
            joinColumns = @JoinColumn(name = "project_role_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id")
    )
    private Set<Skill> requiredSkills = new HashSet<>();

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "project_role_preferred_skills",
            joinColumns = @JoinColumn(name = "project_role_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id")
    )
    private Set<Skill> preferredSkills = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SkillEnums.ProficiencyLevel proficiencyLevel = SkillEnums.ProficiencyLevel.INTERMEDIATE;

    private Integer minExperienceYears = 0;
    private Integer minAvailabilityPercent = 50;

    @Column(name = "role_constraints", length = 500)
    private String constraints;

    public ProjectRole() {}

    public Long getId() { return id; }
    public Project getProject() { return project; }
    public void setProject(Project project) { this.project = project; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Set<Skill> getRequiredSkills() { return requiredSkills; }
    public void setRequiredSkills(Set<Skill> requiredSkills) { this.requiredSkills = requiredSkills; }
    public Set<Skill> getPreferredSkills() { return preferredSkills; }
    public void setPreferredSkills(Set<Skill> preferredSkills) { this.preferredSkills = preferredSkills; }
    public SkillEnums.ProficiencyLevel getProficiencyLevel() { return proficiencyLevel; }
    public void setProficiencyLevel(SkillEnums.ProficiencyLevel proficiencyLevel) { this.proficiencyLevel = proficiencyLevel; }
    public Integer getMinExperienceYears() { return minExperienceYears; }
    public void setMinExperienceYears(Integer minExperienceYears) { this.minExperienceYears = minExperienceYears; }
    public Integer getMinAvailabilityPercent() { return minAvailabilityPercent; }
    public void setMinAvailabilityPercent(Integer minAvailabilityPercent) { this.minAvailabilityPercent = minAvailabilityPercent; }
    public String getConstraints() { return constraints; }
    public void setConstraints(String constraints) { this.constraints = constraints; }
}
