package com.skillloop.auth;

import com.skillloop.config.JwtTokenProvider;
import com.skillloop.training.Trainee;
import com.skillloop.training.TraineeRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final TraineeRepository traineeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    public AuthService(
            UserRepository userRepository,
            TraineeRepository traineeRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider tokenProvider) {
        this.userRepository = userRepository;
        this.traineeRepository = traineeRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
    }

    /**
     * Public self-registration. Unconditionally assigns Role.TRAINEE to prevent privilege escalation.
     */
    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new IllegalArgumentException("Username is already taken");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email is already in use");
        }

        // Public registration assigns TRAINEE unconditionally
        User user = new User(
                request.getUsername(),
                request.getEmail(),
                passwordEncoder.encode(request.getPassword()),
                request.getFullName(),
                Role.TRAINEE
        );

        User saved = userRepository.save(user);

        // Automatically create a fresh linked Trainee profile for self-registered users
        if (traineeRepository.findByEmail(saved.getEmail()).isEmpty()) {
            String fullName = saved.getFullName() != null ? saved.getFullName().trim() : saved.getUsername();
            String[] parts = fullName.split("\\s+", 2);
            String firstName = parts[0];
            String lastName = parts.length > 1 ? parts[1] : "";
            String code = "TRN-2026-" + (1000 + saved.getId());
            Trainee trainee = new Trainee(code, firstName, lastName, saved.getEmail(), "", "Bangalore Urban", "");
            trainee.setUser(saved);
            traineeRepository.save(trainee);
        }

        String token = tokenProvider.generateToken(saved);

        return new AuthDtos.AuthResponse(
                token,
                saved.getId(),
                saved.getUsername(),
                saved.getEmail(),
                saved.getFullName(),
                saved.getRole()
        );
    }

    /**
     * Administrative provisioning for staff, admin, or employer accounts. Restricted to authorized admins.
     */
    @Transactional
    public AuthDtos.AuthResponse provisionUserByAdmin(AuthDtos.RegisterRequest request, Role assignedRole) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new IllegalArgumentException("Username is already taken");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email is already in use");
        }

        Role role = (assignedRole != null) ? assignedRole : (request.getRole() != null ? request.getRole() : Role.INSTITUTE_STAFF);

        User user = new User(
                request.getUsername(),
                request.getEmail(),
                passwordEncoder.encode(request.getPassword()),
                request.getFullName(),
                role
        );

        User saved = userRepository.save(user);

        // Automatically create a fresh linked Trainee profile for self-registered users
        if (traineeRepository.findByEmail(saved.getEmail()).isEmpty()) {
            String fullName = saved.getFullName() != null ? saved.getFullName().trim() : saved.getUsername();
            String[] parts = fullName.split("\\s+", 2);
            String firstName = parts[0];
            String lastName = parts.length > 1 ? parts[1] : "";
            String code = "TRN-2026-" + (1000 + saved.getId());
            Trainee trainee = new Trainee(code, firstName, lastName, saved.getEmail(), "", "Bangalore Urban", "");
            trainee.setUser(saved);
            traineeRepository.save(trainee);
        }

        String token = tokenProvider.generateToken(saved);

        return new AuthDtos.AuthResponse(
                token,
                saved.getId(),
                saved.getUsername(),
                saved.getEmail(),
                saved.getFullName(),
                saved.getRole()
        );
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsernameOrEmail())
                .or(() -> userRepository.findByEmail(request.getUsernameOrEmail()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        if (!user.isActive()) {
            throw new IllegalArgumentException("Account is disabled. Please contact administrator.");
        }

        String token = tokenProvider.generateToken(user);
        return new AuthDtos.AuthResponse(
                token,
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getRole()
        );
    }

    public AuthDtos.UserSummary getCurrentUser(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username));
        return new AuthDtos.UserSummary(user);
    }
}
