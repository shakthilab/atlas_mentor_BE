-- Migration script: Move from user_roles join table to direct role enum in users table
-- This script migrates from the ManyToMany relationship to a direct role field

-- Step 1: Add the new role column to users table
ALTER TABLE users ADD COLUMN IF NOT EXISTS role VARCHAR(50) NOT NULL DEFAULT 'STUDENT';

-- Step 2: Migrate data from user_roles join table to the new role column
-- This maps each user to their primary role (assuming one role per user)
-- If users have multiple roles, this will take the first one found

UPDATE users u 
SET role = (
    SELECT r.name 
    FROM user_roles ur 
    JOIN roles r ON ur.role_id = r.id 
    WHERE ur.user_id = u.id 
    LIMIT 1
)
WHERE EXISTS (
    SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id
);

-- Step 3: Set default role for users who don't have any role assigned
UPDATE users SET role = 'STUDENT' WHERE role IS NULL OR role = '';

-- Step 4: Add constraint to ensure role is valid
ALTER TABLE users ADD CONSTRAINT chk_user_role 
CHECK (role IN ('ADMIN', 'MANAGER', 'REFERRAL', 'COMPANY', 'STUDENT', 'JUNIOR_COUNSELLOR', 'SENIOR_COUNSELLOR', 'VIDEO_EDITOR'));

-- Step 5: (Optional) Drop the old join table and roles table after confirming migration worked
-- Uncomment these lines only after you've verified the migration is successful

-- DROP TABLE IF EXISTS user_roles;
-- DROP TABLE IF EXISTS roles;

-- Step 6: Create index for better performance
CREATE INDEX IF NOT EXISTS idx_users_role ON users(role);

-- Verification queries (run these to verify the migration worked correctly)

-- Check role distribution
SELECT role, COUNT(*) as user_count 
FROM users 
GROUP BY role 
ORDER BY user_count DESC;

-- Check for any users without roles (should be 0)
SELECT COUNT(*) as users_without_role 
FROM users 
WHERE role IS NULL OR role = '';

-- Check sample data
SELECT id, name, email, role 
FROM users 
ORDER by id 
LIMIT 10;
