-- Migration script to populate roles table with UserRole enum values
-- This script should be run after removing the UserRole enum dependency

-- Insert roles based on the UserRole enum values
INSERT INTO roles (name, description, is_employee, created_at, updated_at) VALUES
('ADMIN', 'System administrator with full access', true, NOW(), NOW()),
('MANAGER', 'Manager role with employee management permissions', true, NOW(), NOW()),
('REFERRAL', 'Referral agent role', true, NOW(), NOW()),
('COMPANY', 'Company representative role', false, NOW(), NOW()),
('STUDENT', 'Student role', false, NOW(), NOW()),
('JUNIOR_COUNSELLOR', 'Junior counselor role', true, NOW(), NOW()),
('SENIOR_COUNSELLOR', 'Senior counselor role with advanced permissions', true, NOW(), NOW()),
('VIDEO_EDITOR', 'Video editor role', true, NOW(), NOW())
ON CONFLICT (name) DO NOTHING;
