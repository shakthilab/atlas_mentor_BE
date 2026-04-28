package com.lab.atlasmentor.util;

import com.lab.atlasmentor.model.User;
import com.lab.atlasmentor.enums.UserRole;
import com.lab.atlasmentor.repository.UserRepository;
import com.lab.atlasmentor.service.RoleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

@Component
public class AdminInitializer implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RoleService roleService;

    @Override
    public void run(String... args) throws Exception {
        // Initialize default roles
        roleService.initializeDefaultRoles();
        
        // Check if admin user already exists
        if (!userRepository.existsByEmail("admin@atlasmentor.com")) {
            User admin = new User();
            admin.setName("System Administrator");
            admin.setEmail("admin@atlasmentor.com");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setIsVerified(true);
            
            User savedAdmin = userRepository.save(admin);
            
            // Assign ADMIN role to the user
            Set<String> roles = new HashSet<>();
            roles.add(UserRole.ADMIN.name());
            roleService.assignRolesToUser(savedAdmin.getId(), roles);
            
            System.out.println("=================================");
            System.out.println("ADMIN USER CREATED SUCCESSFULLY");
            System.out.println("Email: admin@atlasmentor.com");
            System.out.println("Password: admin123");
            System.out.println("Please change this password after first login!");
            System.out.println("=================================");
        }
    }
}
