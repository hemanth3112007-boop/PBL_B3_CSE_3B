package com.skillloop.auth;

import com.skillloop.config.JwtTokenProvider;
import com.skillloop.org.MembershipRepository;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final TraineeRepository traineeRepository;
    private final MembershipRepository membershipRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    public AuthService(
            UserRepository userRepository,
            TraineeRepository traineeRepository,
            MembershipRepository membershipRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider) {
        this.userRepository = userRepository;
        this.traineeRepository = traineeRepository;
        this.membershipRepository = membershipRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
    }

    /**
     * Public self-registration. Unconditionally assigns Role.TRAINEE to prevent privilege escalation.
     */
    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        String cleanUsername = request.getUsername().trim();
        String cleanEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByUsernameIgnoreCase(cleanUsername)) {
            throw new IllegalArgumentException("Username is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new IllegalArgumentException("Email is already in use");
        }

        // Public registration assigns TRAINEE unconditionally
        User user = new User(
                cleanUsername,
                cleanEmail,
                passwordEncoder.encode(request.getPassword()),
                request.getFullName().trim(),
                Role.TRAINEE
        );

        User saved = userRepository.save(user);

        // Link to an unlinked pre-imported trainee with same email, or create a fresh blank profile
        traineeRepository.findByEmail(saved.getEmail()).ifPresentOrElse(existing -> {
            if (existing.getUser() == null) {
                existing.setUser(saved);
                traineeRepository.save(existing);
            }
        }, () -> {
            String fullName = saved.getFullName() != null ? saved.getFullName().trim() : saved.getUsername();
            String[] parts = fullName.split("\\s+", 2);
            String firstName = parts[0];
            String lastName = parts.length > 1 ? parts[1] : "";
            String code = "EMP-2026-" + (1000 + saved.getId());
            Trainee trainee = new Trainee(code, firstName, lastName, saved.getEmail(), "", null, null);
            trainee.setUser(saved);
            trainee.setDemoData(false);
            traineeRepository.save(trainee);
        });

        String token = tokenProvider.generateToken(saved);
        return buildAuthResponse(token, saved);
    }

    /**
     * Administrative provisioning for staff, admin, or employer accounts. Restricted to authorized admins.
     */
    @Transactional
    public AuthDtos.AuthResponse provisionUserByAdmin(AuthDtos.RegisterRequest request, Role assignedRole) {
        String cleanUsername = request.getUsername().trim();
        String cleanEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByUsernameIgnoreCase(cleanUsername)) {
            throw new IllegalArgumentException("Username is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
            throw new IllegalArgumentException("Email is already in use");
        }

        Role role = (assignedRole != null) ? assignedRole : (request.getRole() != null ? request.getRole() : Role.INSTITUTE_STAFF);

        User user = new User(
                cleanUsername,
                cleanEmail,
                passwordEncoder.encode(request.getPassword()),
                request.getFullName().trim(),
                role
        );

        User saved = userRepository.save(user);

        // Only create a Trainee record when provisioning a TRAINEE account (avoid polluting trainee counts with staff/admins/employers)
        if (role == Role.TRAINEE) {
            traineeRepository.findByEmail(saved.getEmail()).ifPresentOrElse(existing -> {
                if (existing.getUser() == null) {
                    existing.setUser(saved);
                    traineeRepository.save(existing);
                }
            }, () -> {
                String fullName = saved.getFullName() != null ? saved.getFullName().trim() : saved.getUsername();
                String[] parts = fullName.split("\\s+", 2);
                String firstName = parts[0];
                String lastName = parts.length > 1 ? parts[1] : "";
                String code = "EMP-2026-" + (1000 + saved.getId());
                Trainee trainee = new Trainee(code, firstName, lastName, saved.getEmail(), "", null, null);
                trainee.setUser(saved);
                trainee.setDemoData(false);
                traineeRepository.save(trainee);
            });
        }

        String token = tokenProvider.generateToken(saved);
        return buildAuthResponse(token, saved);
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        String identifier = request.getUsernameOrEmail() != null ? request.getUsernameOrEmail().trim() : "";
        User user = userRepository.findByUsernameIgnoreCase(identifier)
                .or(() -> userRepository.findByEmailIgnoreCase(identifier))
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        if (!user.isActive()) {
            throw new IllegalArgumentException("Account is disabled. Please contact administrator.");
        }

        String token = tokenProvider.generateToken(user);
        return buildAuthResponse(token, user);
    }

    public AuthDtos.UserSummary getCurrentUser(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username));
        return new AuthDtos.UserSummary(user, getMembershipInfos(user.getId()));
    }

    private AuthDtos.AuthResponse buildAuthResponse(String token, User user) {
        return new AuthDtos.AuthResponse(
                token,
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.isDemoData(),
                getMembershipInfos(user.getId())
        );
    }

    private List<AuthDtos.MembershipInfo> getMembershipInfos(Long userId) {
        return membershipRepository.findByUserIdAndActiveTrue(userId)
                .stream()
                .map(AuthDtos.MembershipInfo::new)
                .toList();
    }
}
