package com.lab.atlasmentor.service;

import com.lab.atlasmentor.model.Role;
import com.lab.atlasmentor.model.User;
import com.lab.atlasmentor.model.UserRole;
import com.lab.atlasmentor.repository.RoleRepository;
import com.lab.atlasmentor.repository.UserRepository;
import com.lab.atlasmentor.repository.UserRoleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class RoleService {

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    public Role findOrCreateRole(String roleName) {
        return roleRepository.findByName(roleName)
                .orElseGet(() -> {
                    Role newRole = new Role(roleName);
                    return roleRepository.save(newRole);
                });
    }

    public Role findRole(String roleName) {
        return roleRepository.findByName(roleName)
                .orElseThrow(() -> new RuntimeException("Role not found: " + roleName));
    }

    public Role findRoleById(Long roleId) {
        return roleRepository.findById(roleId)
                .orElseThrow(() -> new RuntimeException("Role not found with ID: " + roleId));
    }

    @Transactional
    public void assignRoleToUser(Long userId, String roleName) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Role role = findRole(roleName);

        UserRole userRole = new UserRole(user, role);
        userRoleRepository.save(userRole);
    }

    @Transactional
    public void assignRolesToUser(Long userId, Set<String> roleNames) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Remove existing roles
        userRoleRepository.deleteByUserId(userId);

        // Assign new roles
        for (String roleName : roleNames) {
            Role role = findRole(roleName);
            UserRole userRole = new UserRole(user, role);
            userRoleRepository.save(userRole);
        }
    }

    @Transactional
    public void assignRoleToUserById(Long userId, Long roleId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Role role = findRoleById(roleId);

        UserRole userRole = new UserRole(user, role);
        userRoleRepository.save(userRole);
    }

    @Transactional
    public void removeRoleFromUser(Long userId, String roleName) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Role role = findRole(roleName);
        userRoleRepository.deleteByUserIdAndRoleId(userId, role.getId());
    }

    public Set<String> getUserRoles(Long userId) {
        List<UserRole> userRoles = userRoleRepository.findByUserId(userId);
        return userRoles.stream()
                .map(ur -> ur.getRole().getName())
                .collect(Collectors.toSet());
    }

    public boolean hasRole(Long userId, String roleName) {
        return userRoleRepository.existsByUserIdAndRoleName(userId, roleName);
    }

    public List<Role> getAllRoles() {
        return roleRepository.findAll();
    }

    public void initializeDefaultRoles() {
        String[] defaultRoles = { "ADMIN", "MANAGER", "VIDEO_EDITOR", "COUNSELLOR", "REFERRAL", "COMPANY", "STUDENT" };
        for (String roleName : defaultRoles) {
            findOrCreateRole(roleName);
        }
    }
}
