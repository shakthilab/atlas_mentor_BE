package com.lab.atlasmentor.dto;

import com.lab.atlasmentor.enums.ReferralType;
import com.lab.atlasmentor.enums.UserRole;
import com.lab.atlasmentor.enums.UserStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserResponse {
    
    private Long id;
    private String name;
    private String email;
    private String phone;
    private UserRole role;
    private UserStatus status;
    private Boolean isVerified;
    private BranchResponse branch;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private ReferralType referralType;
    private CompanyDetailsResponse companyDetails;
    
    public UserResponse(Long id, String name, String email, String phone, UserRole role, 
                       UserStatus status, Boolean isVerified, BranchResponse branch, 
                       LocalDateTime createdAt, LocalDateTime updatedAt, ReferralType referralType, 
                       CompanyDetailsResponse companyDetails) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.status = status;
        this.isVerified = isVerified;
        this.branch = branch;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.referralType = referralType;
        this.companyDetails = companyDetails;
    }
}
