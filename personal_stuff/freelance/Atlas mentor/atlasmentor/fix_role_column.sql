-- Fix role column for existing users
-- First, update all existing users to have a default role
UPDATE users 
SET role = 'STUDENT' 
WHERE role IS NULL;

-- Now we can safely add the NOT NULL constraint
ALTER TABLE users 
ALTER COLUMN role SET NOT NULL;

-- Add the check constraint for valid enum values
ALTER TABLE users 
ADD CONSTRAINT users_role_check 
CHECK (role IN ('ADMIN','MANAGER','REFERRAL','COMPANY','STUDENT','JUNIOR_COUNSELLOR','SENIOR_COUNSELLOR','VIDEO_EDITOR'));
