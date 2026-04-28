package com.lab.atlasmentor.service;

import com.lab.atlasmentor.dto.*;
import com.lab.atlasmentor.exception.EmailAlreadyExistsException;
import com.lab.atlasmentor.exception.UserNotFoundException;
import com.lab.atlasmentor.model.*;
import com.lab.atlasmentor.repository.UserRepository;
import com.lab.atlasmentor.repository.ReferralDetailsRepository;
import com.lab.atlasmentor.repository.UserRoleRepository;
import com.lab.atlasmentor.repository.BranchRepository;
import com.lab.atlasmentor.repository.CompanyDetailsRepository;
import com.lab.atlasmentor.repository.ManagerEmployeeHierarchyRepository;
import com.lab.atlasmentor.util.PasswordGenerator;
import com.lab.atlasmentor.util.SecurityUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.lab.atlasmentor.enums.UserRole.*;

@Service
public class AdminService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RoleService roleService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private ReferralDetailsRepository referralDetailsRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private BranchRepository branchRepository;

    @Autowired
    private SecurityUtil securityUtil;

    @Autowired
    private CompanyDetailsRepository companyDetailsRepository;

    @Autowired
    private ManagerEmployeeHierarchyRepository managerEmployeeHierarchyRepository;

    public UserResponse createUser(CreateUserRequest request, com.lab.atlasmentor.enums.UserRole createdByRole) {
        // Validate role creation permissions
        validateRoleCreation(request.getRole(), createdByRole);

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already exists");
        }

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone());
        user.setBranchId(request.getBranchId());
        user.setIsVerified(true); // Admin-created users are pre-verified

        User savedUser = userRepository.save(user);
        
        // Assign role to user
        Set<String> roles = new HashSet<>();
        roles.add(request.getRole().name());
        roleService.assignRolesToUser(savedUser.getId(), roles);
        
        return convertToUserResponse(savedUser);
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::convertToUserResponse)
                .collect(Collectors.toList());
    }

    public List<UserResponse> getUsersByRole(com.lab.atlasmentor.enums.UserRole role) {
        return userRepository.findAll().stream()
                .filter(user -> roleService.hasRole(user.getId(), role.name()))
                .map(this::convertToUserResponse)
                .collect(Collectors.toList());
    }

    public List<ManagerResponse> getAllManagers() {
        return userRepository.findAll().stream()
                .filter(user -> roleService.hasRole(user.getId(), com.lab.atlasmentor.enums.UserRole.MANAGER.name()))
                .filter(user -> user.getStatus() == com.lab.atlasmentor.enums.UserStatus.ACTIVE)
                .map(this::convertToManagerResponse)
                .collect(Collectors.toList());
    }

    public List<SeniorCounsellorResponse> getAllActiveSeniorCounsellors() {
        return userRepository.findAll().stream()
                .filter(user -> roleService.hasRole(user.getId(), SENIOR_COUNSELLOR.name()))
                .filter(user -> user.getStatus() == com.lab.atlasmentor.enums.UserStatus.ACTIVE)
                .map(this::convertToSeniorCounsellorResponse)
                .collect(Collectors.toList());
    }

    public List<UnassignedEmployeeResponse> getUnassignedEmployees() {
        // Get all employee IDs that are assigned to managers
        List<Long> assignedEmployeeIds = managerEmployeeHierarchyRepository.findAll().stream()
                .map(ManagerEmployeeHierarchy::getEmployeeId)
                .collect(Collectors.toList());
        
        // Get all users with employee roles (excluding managers)
        List<com.lab.atlasmentor.enums.UserRole> employeeRoles = List.of(
            JUNIOR_COUNSELLOR,
            SENIOR_COUNSELLOR,
            VIDEO_EDITOR
        );
        
        return userRepository.findAll().stream()
                .filter(user -> user.getStatus() == com.lab.atlasmentor.enums.UserStatus.ACTIVE)
                .filter(user -> !assignedEmployeeIds.contains(user.getId()))
                .filter(user -> {
                    Set<String> userRoles = roleService.getUserRoles(user.getId());
                    return userRoles.stream()
                            .anyMatch(role -> employeeRoles.stream()
                                    .anyMatch(empRole -> empRole.name().equals(role)));
                })
                .map(this::convertToUnassignedEmployeeResponse)
                .collect(Collectors.toList());
    }

    public UserResponse updateUser(Long userId, CreateUserRequest request, com.lab.atlasmentor.enums.UserRole createdByRole) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Validate role update permissions
        validateRoleCreation(request.getRole(), createdByRole);

        // Check if email is being changed and if new email already exists
        if (!user.getEmail().equals(request.getEmail()) && 
            userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already exists");
        }

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setBranchId(request.getBranchId());

        if (request.getPassword() != null && !request.getPassword().trim().isEmpty()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        User updatedUser = userRepository.save(user);
        
        // Update role
        Set<String> roles = new HashSet<>();
        roles.add(request.getRole().name());
        roleService.assignRolesToUser(updatedUser.getId(), roles);
        
        return convertToUserResponse(updatedUser);
    }

    public void deleteUser(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new RuntimeException("User not found");
        }
        userRepository.deleteById(userId);
    }

    private void validateRoleCreation(com.lab.atlasmentor.enums.UserRole roleToCreate, com.lab.atlasmentor.enums.UserRole createdByRole) {
        // Admin can create all roles except another admin
        if (createdByRole == com.lab.atlasmentor.enums.UserRole.ADMIN && roleToCreate == com.lab.atlasmentor.enums.UserRole.ADMIN) {
            throw new RuntimeException("Admin cannot create another admin user");
        }

        if (createdByRole == com.lab.atlasmentor.enums.UserRole.ADMIN) {
            // Admin can create: MANAGER
            if (roleToCreate == com.lab.atlasmentor.enums.UserRole.STUDENT) {
                throw new RuntimeException("Students must register themselves");
            }
        } else if (createdByRole == com.lab.atlasmentor.enums.UserRole.MANAGER) {
            // Manager can create: JUNIOR_COUNSELLOR, COUNSELLOR, VIDEO_EDITOR
            if (!List.of(JUNIOR_COUNSELLOR, SENIOR_COUNSELLOR, com.lab.atlasmentor.enums.UserRole.VIDEO_EDITOR).contains(roleToCreate)) {
                throw new RuntimeException("Manager can only create JUNIOR_COUNSELLOR, COUNSELLOR, or VIDEO_EDITOR users");
            }
        } else {
            throw new RuntimeException("Only ADMIN and MANAGER can create users");
        }
    }

    @Transactional
    public User createReferral(ReferralRequest referralRequest, HttpServletRequest request) {
        System.out.println("Creating referral with data:");
        System.out.println("Name: " + referralRequest.getName());
        System.out.println("Email: " + referralRequest.getEmail());
        System.out.println("Phone: " + referralRequest.getPhone());
        System.out.println("ReferralType: " + referralRequest.getReferralType());
        System.out.println("BranchId: " + referralRequest.getBranchId());
        
        if (userRepository.existsByEmail(referralRequest.getEmail())) {
            throw new EmailAlreadyExistsException("Email already exists");
        }

        // Generate random password
        String generatedPassword = PasswordGenerator.generateRandomPassword();

        User user = new User();
        user.setName(referralRequest.getName());
        user.setEmail(referralRequest.getEmail());
        user.setPassword(passwordEncoder.encode(generatedPassword));
        user.setPhone(referralRequest.getPhone());
        user.setBranchId(referralRequest.getBranchId());
        user.setIsVerified(true); // Referrals are pre-verified
        
        // Set createdBy from current admin/manager user
        String token = request.getHeader("Authorization");
        User currentUser = null;
        if (token != null && token.startsWith("Bearer ")) {
            currentUser = securityUtil.extractUserFromToken(token);
            user.setCreatedBy(currentUser);
            user.setUpdatedBy(currentUser);
        }
        
        User savedUser = userRepository.save(user);
        
        // Assign REFERRAL role
        Set<String> roles = new HashSet<>();
        roles.add(com.lab.atlasmentor.enums.UserRole.REFERRAL.name());
        roleService.assignRolesToUser(savedUser.getId(), roles);
        
        // Create referral details
        try {
            System.out.println("Step 1: Creating ReferralDetails object");
            ReferralDetails referralDetails = new ReferralDetails(savedUser, referralRequest.getReferralType());
            
            // Set createdBy and updatedBy for ReferralDetails using existing currentUser
            if (currentUser != null) {
                referralDetails.setCreatedBy(currentUser);
                referralDetails.setUpdatedBy(currentUser);
            }
            
            System.out.println("Step 2: ReferralDetails created - userId: " + referralDetails.getUserId() + ", type: " + referralDetails.getReferralType());
            System.out.println("Step 3: About to save ReferralDetails");
            ReferralDetails savedReferralDetails = referralDetailsRepository.save(referralDetails);
            System.out.println("Step 4: ReferralDetails saved successfully with ID: " + savedReferralDetails.getId());
            System.out.println("Step 5: ReferralDetails saved - userId: " + savedReferralDetails.getUserId() + ", type: " + savedReferralDetails.getReferralType());
        } catch (Exception e) {
            System.err.println("ERROR in ReferralDetails save process:");
            System.err.println("Error message: " + e.getMessage());
            System.err.println("Error class: " + e.getClass().getSimpleName());
            e.printStackTrace();
            throw new RuntimeException("Failed to save referral details: " + e.getMessage());
        }
        
        // Send credentials email
        emailService.sendEmployeeCredentialsEmail(
            savedUser.getEmail(), 
            savedUser.getName(), 
            generatedPassword
        );
        
        return savedUser;
    }

    public User createCompany(CompanyRequest companyRequest, HttpServletRequest request) {
        if (userRepository.existsByEmail(companyRequest.getEmail())) {
            throw new RuntimeException("Email already exists");
        }

        // Generate random password
        String generatedPassword = PasswordGenerator.generateRandomPassword();

        User user = new User();
        user.setName(companyRequest.getName());
        user.setEmail(companyRequest.getEmail());
        user.setPassword(passwordEncoder.encode(generatedPassword));
        user.setPhone(companyRequest.getPhone());
        user.setBranchId(companyRequest.getBranchId());
        user.setIsVerified(true); // Companies are pre-verified
        
        // Set createdBy from current admin/manager user
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            User currentUser = securityUtil.extractUserFromToken(token);
            user.setCreatedBy(currentUser);
            user.setUpdatedBy(currentUser);
        }
        
        User savedUser = userRepository.save(user);
        
        // Assign COMPANY role
        Set<String> roles = new HashSet<>();
        roles.add(com.lab.atlasmentor.enums.UserRole.COMPANY.name());
        roleService.assignRolesToUser(savedUser.getId(), roles);
        
        // Create CompanyDetails entry
        CompanyDetails companyDetails = new CompanyDetails();
        companyDetails.setUser(savedUser);
        companyDetails.setCompanyName(companyRequest.getName());
        companyDetails.setContactPerson(companyRequest.getContactPerson());
        companyDetails.setAddress(companyRequest.getAddress());
        companyDetails.setWebsite(companyRequest.getWebsite());
        companyDetails.setIndustry(companyRequest.getIndustry());
        
        // Set assignedTo User if provided
        if (companyRequest.getAssignedTo() != null) {
            User assignedUser = userRepository.findById(companyRequest.getAssignedTo())
                .orElseThrow(() -> new RuntimeException("Assigned user not found"));
            companyDetails.setAssignedTo(assignedUser);
        }
        
        // Set createdBy and updatedBy for CompanyDetails
        if (token != null && token.startsWith("Bearer ")) {
            User currentUser = securityUtil.extractUserFromToken(token);
            companyDetails.setCreatedBy(currentUser);
            companyDetails.setUpdatedBy(currentUser);
        }
        
        companyDetailsRepository.save(companyDetails);
        
        // Send credentials email
        emailService.sendEmployeeCredentialsEmail(
            savedUser.getEmail(), 
            savedUser.getName(), 
            generatedPassword
        );
        
        return savedUser;
    }

    public Page<UserResponse> getReferrals(int page, int size, String search, String referralType, Long branchId) {
        Pageable pageable = PageRequest.of(page, size);
        
        // Get user IDs filtered by referral type if provided
        List<Long> filteredUserIds = null;
        if (referralType != null && !referralType.isEmpty()) {
            try {
                com.lab.atlasmentor.enums.ReferralType type = com.lab.atlasmentor.enums.ReferralType.valueOf(referralType.toUpperCase());
                filteredUserIds = referralDetailsRepository.findUserIdsByReferralType(type);
            } catch (IllegalArgumentException e) {
                return new org.springframework.data.domain.PageImpl<>(List.of(), pageable, 0);
            }
        }
        
        // Create effectively final copy for lambda expression
        final List<Long> finalFilteredUserIds = filteredUserIds;
        
        // Get users with REFERRAL role
        Page<User> referrals = userRepository.findAll().stream()
                .filter(user -> roleService.hasRole(user.getId(), com.lab.atlasmentor.enums.UserRole.REFERRAL.name()))
                .filter(user -> finalFilteredUserIds == null || finalFilteredUserIds.contains(user.getId()))
                .filter(user -> branchId == null || user.getBranchId() != null && user.getBranchId().equals(branchId))
                .filter(user -> search == null || search.isEmpty() || 
                        user.getName().toLowerCase().contains(search.toLowerCase()) ||
                        user.getEmail().toLowerCase().contains(search.toLowerCase()))
                .collect(Collectors.collectingAndThen(
                        Collectors.toList(),
                        list -> {
                            int start = page * size;
                            int end = Math.min(start + size, list.size());
                            if (start >= list.size()) {
                                return new org.springframework.data.domain.PageImpl<>(List.of(), pageable, list.size());
                            }
                            return new org.springframework.data.domain.PageImpl<>(list.subList(start, end), pageable, list.size());
                        }
                ));
        
        return referrals.map(this::convertToUserResponse);
    }

    public Page<UserResponse> getCompanies(int page, int size, String search, Long branchId) {
        Pageable pageable = PageRequest.of(page, size);
        
        // Get users with COMPANY role
        Page<User> companies = userRepository.findAll().stream()
                .filter(user -> roleService.hasRole(user.getId(), com.lab.atlasmentor.enums.UserRole.COMPANY.name()))
                .filter(user -> branchId == null || user.getBranchId() != null && user.getBranchId().equals(branchId))
                .filter(user -> search == null || search.isEmpty() || 
                        user.getName().toLowerCase().contains(search.toLowerCase()) ||
                        user.getEmail().toLowerCase().contains(search.toLowerCase()))
                .collect(Collectors.collectingAndThen(
                        Collectors.toList(),
                        list -> {
                            int start = page * size;
                            int end = Math.min(start + size, list.size());
                            if (start >= list.size()) {
                                return new org.springframework.data.domain.PageImpl<>(List.of(), pageable, list.size());
                            }
                            return new org.springframework.data.domain.PageImpl<>(list.subList(start, end), pageable, list.size());
                        }
                ));
        
        return companies.map(this::convertToUserResponse);
    }

    public User getCompanyById(Long companyId) {
        // Check if user exists and has COMPANY role
        User company = userRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Company not found"));
        
        if (!roleService.hasRole(companyId, com.lab.atlasmentor.enums.UserRole.COMPANY.name())) {
            throw new RuntimeException("User is not a company");
        }
        
        return company;
    }

    public UserResponse convertToUserResponse(User user) {
        Set<String> userRoles = roleService.getUserRoles(user.getId());
        String primaryRole = userRoles.isEmpty() ? null : userRoles.iterator().next();
        
        // Get referral type for users with REFERRAL role
        com.lab.atlasmentor.enums.ReferralType referralType = null;
        if (primaryRole != null && com.lab.atlasmentor.enums.UserRole.valueOf(primaryRole) == com.lab.atlasmentor.enums.UserRole.REFERRAL) {
            referralType = referralDetailsRepository.findByUserId(user.getId())
                    .map(ReferralDetails::getReferralType)
                    .orElse(null);
        }
        
        // Get company details for users with COMPANY role
        CompanyDetailsResponse companyDetails = null;
        if (primaryRole != null && com.lab.atlasmentor.enums.UserRole.valueOf(primaryRole) == com.lab.atlasmentor.enums.UserRole.COMPANY) {
            companyDetails = companyDetailsRepository.findByUserId(user.getId())
                    .map(cd -> new CompanyDetailsResponse(
                            cd.getId(),
                            cd.getUser().getId(),
                            cd.getCompanyName(),
                            cd.getContactPerson(),
                            cd.getAddress(),
                            cd.getWebsite(),
                            cd.getIndustry(),
                            cd.getAssignedTo() != null ? cd.getAssignedTo().getId() : null,
                            cd.getCreatedAt(),
                            cd.getUpdatedAt()
                    ))
                    .orElse(null);
        }
        
        // Get branch object
        BranchResponse branch = null;
        if (user.getBranchId() != null) {
            branch = branchRepository.findById(user.getBranchId())
                    .map(b -> new BranchResponse(b.getId(), b.getName(), b.getLocation(), b.getStatus(), b.getCreatedAt()))
                    .orElse(null);
        }
        
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                primaryRole != null ? com.lab.atlasmentor.enums.UserRole.valueOf(primaryRole) : null,
                user.getStatus(),
                user.getIsVerified(),
                branch,
                user.getCreatedAt(),
                user.getUpdatedAt(),
                referralType,
                companyDetails
        );
    }

    private ManagerResponse convertToManagerResponse(User user) {
        // Get branch object
        BranchResponse branch = null;
        if (user.getBranchId() != null) {
            branch = branchRepository.findById(user.getBranchId())
                    .map(b -> new BranchResponse(b.getId(), b.getName(), b.getLocation(), b.getStatus(), b.getCreatedAt()))
                    .orElse(null);
        }
        
        return new ManagerResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getStatus(),
                branch,
                user.getCreatedAt()
        );
    }

    private SeniorCounsellorResponse convertToSeniorCounsellorResponse(User user) {
        Set<String> userRoles = roleService.getUserRoles(user.getId());
        String primaryRole = userRoles.isEmpty() ? null : userRoles.iterator().next();
        
        return new SeniorCounsellorResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getBranchId(),
                user.getStatus().toString(),
                user.getIsVerified(),
                primaryRole
        );
    }

    private UnassignedEmployeeResponse convertToUnassignedEmployeeResponse(User user) {
        Set<String> userRoles = roleService.getUserRoles(user.getId());
        String primaryRole = userRoles.isEmpty() ? null : userRoles.iterator().next();
        
        // Get branch object
        BranchResponse branch = null;
        if (user.getBranchId() != null) {
            branch = branchRepository.findById(user.getBranchId())
                    .map(b -> new BranchResponse(b.getId(), b.getName(), b.getLocation(), b.getStatus(), b.getCreatedAt()))
                    .orElse(null);
        }
        
        return new UnassignedEmployeeResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getStatus(),
                primaryRole,
                branch,
                user.getCreatedAt()
        );
    }

    @Transactional
    public void deleteReferral(Long referralId) {
        // Check if user exists and has REFERRAL role
        User referral = userRepository.findById(referralId)
                .orElseThrow(() -> new RuntimeException("Referral not found"));
        
        if (!roleService.hasRole(referralId, com.lab.atlasmentor.enums.UserRole.REFERRAL.name())) {
            throw new RuntimeException("User is not a referral");
        }
        
        // Delete referral details first (if exists)
        referralDetailsRepository.findByUserId(referralId)
                .ifPresent(referralDetails -> referralDetailsRepository.delete(referralDetails));
        
        // Delete user roles first to avoid transient reference issues
        // Use JPQL delete to avoid loading entities into session and row count checks
        userRoleRepository.deleteByUserId(referralId);
        
        // Delete user
        userRepository.delete(referral);
    }

    public User updateReferral(Long referralId, ReferralRequest request) {
        // Check if user exists and has REFERRAL role
        User referral = userRepository.findById(referralId)
                .orElseThrow(() -> new RuntimeException("Referral not found"));
        
        if (!roleService.hasRole(referralId, com.lab.atlasmentor.enums.UserRole.REFERRAL.name())) {
            throw new RuntimeException("User is not a referral");
        }
        
        // Update user details
        referral.setName(request.getName());
        referral.setEmail(request.getEmail());
        referral.setPhone(request.getPhone());
        referral.setBranchId(request.getBranchId());
        
        // Update referral details if referral type is provided
        if (request.getReferralType() != null) {
            ReferralDetails referralDetails = referralDetailsRepository.findByUserId(referralId)
                    .orElse(new ReferralDetails());
            
            // Set the user entity
            if (referralDetails.getUser() == null) {
                User user = new User();
                user.setId(referralId);
                referralDetails.setUser(user);
            }
            referralDetails.setReferralType(request.getReferralType());
            referralDetailsRepository.save(referralDetails);
        }
        
        return userRepository.save(referral);
    }

    public User updateReferralStatus(Long referralId, com.lab.atlasmentor.enums.UserStatus status) {
        // Check if user exists and has REFERRAL role
        User referral = userRepository.findById(referralId)
                .orElseThrow(() -> new RuntimeException("Referral not found"));
        
        if (!roleService.hasRole(referralId, com.lab.atlasmentor.enums.UserRole.REFERRAL.name())) {
            throw new RuntimeException("User is not a referral");
        }
        
        // Set status to the provided status
        referral.setStatus(status);
        
        return userRepository.save(referral);
    }

    public User deactivateReferral(Long referralId) {
        return updateReferralStatus(referralId, com.lab.atlasmentor.enums.UserStatus.INACTIVE);
    }

    public User updateCompany(Long companyId, CompanyEditRequest editRequest) {
        // Check if user exists and has COMPANY role
        User company = userRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Company not found"));
        
        if (!roleService.hasRole(companyId, com.lab.atlasmentor.enums.UserRole.COMPANY.name())) {
            throw new RuntimeException("User is not a company");
        }
        
        // Check if email is being changed and if new email already exists
        if (!company.getEmail().equals(editRequest.getEmail()) && 
            userRepository.existsByEmail(editRequest.getEmail())) {
            throw new RuntimeException("Email already exists");
        }
        
        // Update company details
        company.setName(editRequest.getName());
        company.setEmail(editRequest.getEmail());
        company.setPhone(editRequest.getPhone());
        
        // Update CompanyDetails if exists
        CompanyDetails companyDetails = companyDetailsRepository.findByUserId(companyId)
                .orElse(new CompanyDetails());
        
        companyDetails.setUser(company);
        companyDetails.setCompanyName(editRequest.getName());
        companyDetails.setContactPerson(editRequest.getContactPerson());
        companyDetails.setAddress(editRequest.getAddress());
        companyDetails.setWebsite(editRequest.getWebsite());
        companyDetails.setIndustry(editRequest.getIndustry());

        // Set assignedTo User if provided
        if (editRequest.getAssignedTo() != null) {
            User assignedUser = userRepository.findById(editRequest.getAssignedTo())
                .orElseThrow(() -> new RuntimeException("Assigned user not found"));
            companyDetails.setAssignedTo(assignedUser);
        }
        
        companyDetailsRepository.save(companyDetails);
        
        return userRepository.save(company);
    }

    public User toggleCompanyStatus(Long companyId) {
        // Check if user exists and has COMPANY role
        User company = userRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Company not found"));
        
        if (!roleService.hasRole(companyId, com.lab.atlasmentor.enums.UserRole.COMPANY.name())) {
            throw new RuntimeException("User is not a company");
        }
        
        // Toggle status between ACTIVE and INACTIVE
        if (company.getStatus() == com.lab.atlasmentor.enums.UserStatus.INACTIVE) {
            company.setStatus(com.lab.atlasmentor.enums.UserStatus.ACTIVE);
        } else {
            company.setStatus(com.lab.atlasmentor.enums.UserStatus.INACTIVE);
        }
        
        return userRepository.save(company);
    }

    public User deactivateCompany(Long companyId) {
        // Check if user exists and has COMPANY role
        User company = userRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Company not found"));
        
        if (!roleService.hasRole(companyId, com.lab.atlasmentor.enums.UserRole.COMPANY.name())) {
            throw new RuntimeException("User is not a company");
        }
        
        // Set status to INACTIVE
        company.setStatus(com.lab.atlasmentor.enums.UserStatus.INACTIVE);
        
        return userRepository.save(company);
    }

    @Transactional
    public void deleteCompany(Long companyId) {
        // Check if user exists and has COMPANY role
        User company = userRepository.findById(companyId)
                .orElseThrow(() -> new RuntimeException("Company not found"));
        
        if (!roleService.hasRole(companyId, com.lab.atlasmentor.enums.UserRole.COMPANY.name())) {
            throw new RuntimeException("User is not a company");
        }
        
        // Delete company details if exists
        companyDetailsRepository.findByUserId(companyId)
                .ifPresent(cd -> companyDetailsRepository.delete(cd));
        
        // Delete user roles first to avoid transient reference issues
        // Use JPQL delete to avoid loading entities into session and row count checks
        userRoleRepository.deleteByUserId(companyId);
        
        // Delete user
        userRepository.delete(company);
    }
}
