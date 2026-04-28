package com.lab.atlasmentor.model;

import jakarta.persistence.*;
import lombok.Data;
import com.lab.atlasmentor.enums.StudentStatus;

import java.time.LocalDateTime;

@Entity
@Table(name = "students")
@Data
public class Student extends BaseEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "name", nullable = false, length = 150)
    private String name;
    
    @Column(name = "phone", length = 20)
    private String phone;
    
    @Column(name = "email", length = 150)
    private String email;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private StudentStatus status = StudentStatus.LEAD;
    
    @Column(name = "branch_id", nullable = false)
    private Long branchId;
//
//    @Column(name = "assigned_counsellor_id")
//    private Long assignedCounsellorId;
//
//    @Column(name = "referral_id")
//    private Long referralId;
//

    @Column(name = "assignedBy_id")
    private Long assignedBy;


    @Column(name = "company_id")
    private Long companyId;
    
    public Student() {}
    
    public Student(String name, Long branchId, User createdBy) {
        this.name = name;
        this.branchId = branchId;
        setCreatedBy(createdBy);
    }
    
        
    
    
}
