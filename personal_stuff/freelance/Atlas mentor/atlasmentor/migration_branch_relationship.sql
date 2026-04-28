-- Migration: Update User-Branch relationship from Long branchId to Branch entity
-- This script ensures proper foreign key constraint from users to branches

-- Step 1: Check if foreign key constraint already exists
DO $$ 
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints 
        WHERE constraint_name = 'fk_users_branch_id'
        AND table_name = 'users'
    ) THEN
        -- Add foreign key constraint if it doesn't exist
        ALTER TABLE users 
        ADD CONSTRAINT fk_users_branch_id 
        FOREIGN KEY (branch_id) REFERENCES branches(id) ON DELETE SET NULL;
    END IF;
END $$;

-- Step 2: Verify the relationship
-- SELECT u.id, u.email, b.name as branch_name 
-- FROM users u 
-- LEFT JOIN branches b ON u.branch_id = b.id 
-- LIMIT 5;
