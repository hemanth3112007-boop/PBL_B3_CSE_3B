package com.skillloop.auth;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.skillloop.org.Membership;
import com.skillloop.org.OrganizationType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public class AuthDtos {

    public static class LoginRequest {
        @JsonAlias({"username", "email"})
        @NotBlank(message = "Username or email is required")
        private String usernameOrEmail;

        @NotBlank(message = "Password is required")
        private String password;

        public LoginRequest() {}

        public LoginRequest(String usernameOrEmail, String password) {
            this.usernameOrEmail = usernameOrEmail;
            this.password = password;
        }

        public String getUsernameOrEmail() {
            return usernameOrEmail;
        }

        public void setUsernameOrEmail(String usernameOrEmail) {
            this.usernameOrEmail = usernameOrEmail;
        }

        public void setUsername(String username) {
            if (this.usernameOrEmail == null || this.usernameOrEmail.isBlank()) {
                this.usernameOrEmail = username;
            }
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }

    public static class RegisterRequest {
        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
        private String username;

        @NotBlank(message = "Email is required")
        @Email(message = "Email should be valid")
        private String email;

        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password must have at least 6 characters")
        private String password;

        @NotBlank(message = "Full name is required")
        private String fullName;

        private Role role; // Optional for public self-registration (which defaults to TRAINEE)

        public RegisterRequest() {}

        public RegisterRequest(String username, String email, String password, String fullName, Role role) {
            this.username = username;
            this.email = email;
            this.password = password;
            this.fullName = fullName;
            this.role = role;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getFullName() {
            return fullName;
        }

        public void setFullName(String fullName) {
            this.fullName = fullName;
        }

        public Role getRole() {
            return role;
        }

        public void setRole(Role role) {
            this.role = role;
        }
    }

    public static class MembershipInfo {
        private Long id;
        private Long organizationId;
        private String organizationCode;
        private String organizationName;
        private OrganizationType organizationType;
        private Role role;
        private LocalDate startDate;
        private LocalDate endDate;
        private boolean active;

        public MembershipInfo() {}

        public MembershipInfo(Membership m) {
            this.id = m.getId();
            this.organizationId = m.getOrganization().getId();
            this.organizationCode = m.getOrganization().getCode();
            this.organizationName = m.getOrganization().getName();
            this.organizationType = m.getOrganization().getType();
            this.role = m.getRole();
            this.startDate = m.getStartDate();
            this.endDate = m.getEndDate();
            this.active = m.isActive();
        }

        public Long getId() { return id; }
        public Long getOrganizationId() { return organizationId; }
        public String getOrganizationCode() { return organizationCode; }
        public String getOrganizationName() { return organizationName; }
        public OrganizationType getOrganizationType() { return organizationType; }
        public Role getRole() { return role; }
        public LocalDate getStartDate() { return startDate; }
        public LocalDate getEndDate() { return endDate; }
        public boolean isActive() { return active; }
    }

    public static class AuthResponse {
        private String token;
        private String tokenType = "Bearer";
        private Long id;
        private String username;
        private String email;
        private String fullName;
        private Role role;
        private boolean demoData;
        private List<MembershipInfo> memberships = List.of();

        public AuthResponse() {}

        public AuthResponse(String token, Long id, String username, String email, String fullName, Role role) {
            this.token = token;
            this.id = id;
            this.username = username;
            this.email = email;
            this.fullName = fullName;
            this.role = role;
        }

        public AuthResponse(String token, Long id, String username, String email, String fullName, Role role, boolean demoData, List<MembershipInfo> memberships) {
            this(token, id, username, email, fullName, role);
            this.demoData = demoData;
            this.memberships = memberships != null ? memberships : List.of();
        }

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }

        public String getTokenType() {
            return tokenType;
        }

        public void setTokenType(String tokenType) {
            this.tokenType = tokenType;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getFullName() {
            return fullName;
        }

        public void setFullName(String fullName) {
            this.fullName = fullName;
        }

        public Role getRole() {
            return role;
        }

        public void setRole(Role role) {
            this.role = role;
        }

        public boolean isDemoData() { return demoData; }
        public void setDemoData(boolean demoData) { this.demoData = demoData; }

        public List<MembershipInfo> getMemberships() { return memberships; }
        public void setMemberships(List<MembershipInfo> memberships) { this.memberships = memberships; }
    }

    public static class UserSummary {
        private Long id;
        private String username;
        private String email;
        private String fullName;
        private Role role;
        private boolean active;
        private boolean demoData;
        private List<MembershipInfo> memberships = List.of();

        public UserSummary() {}

        public UserSummary(User user) {
            this.id = user.getId();
            this.username = user.getUsername();
            this.email = user.getEmail();
            this.fullName = user.getFullName();
            this.role = user.getRole();
            this.active = user.isActive();
            this.demoData = user.isDemoData();
        }

        public UserSummary(User user, List<MembershipInfo> memberships) {
            this(user);
            this.memberships = memberships != null ? memberships : List.of();
        }

        public Long getId() {
            return id;
        }

        public String getUsername() {
            return username;
        }

        public String getEmail() {
            return email;
        }

        public String getFullName() {
            return fullName;
        }

        public Role getRole() {
            return role;
        }

        public boolean isActive() {
            return active;
        }

        public boolean isDemoData() { return demoData; }

        public List<MembershipInfo> getMemberships() { return memberships; }
    }
}

