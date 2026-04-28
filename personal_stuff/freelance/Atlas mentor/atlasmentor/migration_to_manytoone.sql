-- Migration: Convert User-Role relationship from ManyToMany to ManyToOne
-- This script migrates from user_roles join table to direct role_id column

-- Step 1: Add role_id column to users table
ALTER TABLE users ADD COLUMN IF NOT EXISTS role_id BIGINT;

-- Step 2: Migrate existing data from user_roles to users table
-- Take the first role for each user (if user has multiple roles)
UPDATE users 
SET role_id = (
    SELECT role_id 
    FROM user_roles 
    WHERE user_id = users.id 
    LIMIT 1
)
WHERE EXISTS (
    SELECT 1 FROM user_roles WHERE user_id = users.id
);

-- Step 3: Make role_id NOT NULL after data migration
ALTER TABLE users ALTER COLUMN role_id SET NOT NULL;

-- Step 4: Add foreign key constraint
ALTER TABLE users 
ADD CONSTRAINT fk_users_role_id 
FOREIGN KEY (role_id) REFERENCES roles(id);

-- Step 5: Drop the user_roles join table
DROP TABLE IF EXISTS user_roles;

-- Verification queries:
-- SELECT COUNT(*) FROM users WHERE role_id IS NULL;  -- Should be 0
-- SELECT u.id, u.email, r.name as role_name 
-- FROM users u 
-- LEFT JOIN roles r ON u.role_id = r.id;
