-- V2: a flexible "profile" for each user: about text, education, skills, links, highlights.
-- JSONB (not separate tables) because every profession has a different shape of profile,
-- and we always read/write the whole profile at once.
ALTER TABLE users ADD COLUMN profile JSONB NOT NULL DEFAULT '{}'::jsonb;
