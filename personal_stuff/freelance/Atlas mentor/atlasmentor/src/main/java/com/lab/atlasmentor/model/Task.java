package com.lab.atlasmentor.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.Data;
import com.lab.atlasmentor.enums.TaskStatus;

@Entity
@Table(name = "tasks")
@Data
public class Task extends BaseEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "title", nullable = false, length = 200)
    private String title;
    
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;
    
    @Column(name = "assigned_to")
    private Long assignedTo;
    
    @Column(name = "assigned_by")
    private Long assignedBy;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private TaskStatus status = TaskStatus.PENDING;
    
    @Column(name = "due_date")
    private LocalDate dueDate;
    
    @Column(name = "branch_id")
    private Long branchId;
    
    public Task() {}
    
    public Task(String title, Long assignedTo, Long assignedBy) {
        this.title = title;
        this.assignedTo = assignedTo;
        this.assignedBy = assignedBy;
    }
    
}
