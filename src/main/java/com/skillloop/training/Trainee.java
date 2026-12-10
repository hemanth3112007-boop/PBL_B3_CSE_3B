package com.skillloop.training;

import com.skillloop.auth.User;
import com.skillloop.org.Organization;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "trainees")
public class Trainee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, unique = true, length = 50)
    private String traineeCode; // e.g. TRN-2026-001

    @Column(nullable = false, length = 60)
    private String firstName;

    @Column(nullable = false, length = 60)
    private String lastName;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(length = 80)
    private String district; // Bangalore Urban, Mysuru, etc.

    private LocalDate dateOfBirth;

    @Column(length = 20)
    private String gender;

    @Column(length = 80)
    private String educationLevel; // Higher Secondary, Diploma, Graduate, Post Graduate

    @Column(nullable = false)
    private boolean consentGiven = true; // Consent-based outcome tracking

    private LocalDateTime consentDate = LocalDateTime.now();

    @Column(nullable = false)
    private boolean active = true; // Soft deletion/deactivation flag

    // Employee profile fields (Company scope)
    @Column(length = 100)
    private String department;

    @Column(name = "job_role_title", length = 120)
    private String currentRole;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_user_id")
    private User manager;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    private Organization organization;

    @Column(length = 30)
    private String availabilityStatus = "AVAILABLE";

    private Integer availabilityPercent = 100;

    private LocalDate employmentStartDate;
    private LocalDate employmentEndDate;

    @Column
    private Boolean demoData = false;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Trainee() {}

    public Trainee(String traineeCode, String firstName, String lastName, String email, String phone, String district, String educationLevel) {
        this.traineeCode = traineeCode;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.district = district;
        this.educationLevel = educationLevel;
        this.consentGiven = true;
        this.consentDate = LocalDateTime.now();
        this.active = true;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getTraineeCode() {
        return traineeCode;
    }

    public void setTraineeCode(String traineeCode) {
        this.traineeCode = traineeCode;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getDistrict() {
        return district;
    }

    public void setDistrict(String district) {
        this.district = district;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getEducationLevel() {
        return educationLevel;
    }

    public void setEducationLevel(String educationLevel) {
        this.educationLevel = educationLevel;
    }

    public boolean isConsentGiven() {
        return consentGiven;
    }

    public void setConsentGiven(boolean consentGiven) {
        this.consentGiven = consentGiven;
    }

    public LocalDateTime getConsentDate() {
        return consentDate;
    }

    public void setConsentDate(LocalDateTime consentDate) {
        this.consentDate = consentDate;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getCurrentRole() { return currentRole; }
    public void setCurrentRole(String currentRole) { this.currentRole = currentRole; }

    public User getManager() { return manager; }
    public void setManager(User manager) { this.manager = manager; }

    public Organization getOrganization() { return organization; }
    public void setOrganization(Organization organization) { this.organization = organization; }

    public String getAvailabilityStatus() { return availabilityStatus; }
    public void setAvailabilityStatus(String availabilityStatus) { this.availabilityStatus = availabilityStatus; }

    public Integer getAvailabilityPercent() { return availabilityPercent; }
    public void setAvailabilityPercent(Integer availabilityPercent) { this.availabilityPercent = availabilityPercent; }

    public LocalDate getEmploymentStartDate() { return employmentStartDate; }
    public void setEmploymentStartDate(LocalDate employmentStartDate) { this.employmentStartDate = employmentStartDate; }

    public LocalDate getEmploymentEndDate() { return employmentEndDate; }
    public void setEmploymentEndDate(LocalDate employmentEndDate) { this.employmentEndDate = employmentEndDate; }

    public boolean isDemoData() { return Boolean.TRUE.equals(demoData); }
    public void setDemoData(boolean demoData) { this.demoData = demoData; }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
