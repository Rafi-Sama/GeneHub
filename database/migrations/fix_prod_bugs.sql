-- Idempotent migration fixing production bugs on Neon Postgres:
-- 1. Add dna_files.file_content so uploaded text sequences persist on read-only serverless hosts (Vercel)
-- 2. Align hypothesis_messages columns with /api/collaboration/hypotheses/[id] (author, text, is_ai)

ALTER TABLE dna_files
  ADD COLUMN IF NOT EXISTS file_content TEXT;

ALTER TABLE hypothesis_messages
  ADD COLUMN IF NOT EXISTS author TEXT,
  ADD COLUMN IF NOT EXISTS text TEXT,
  ADD COLUMN IF NOT EXISTS is_ai BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE hypothesis_messages
  ALTER COLUMN user_id DROP NOT NULL,
  ALTER COLUMN content DROP NOT NULL;

UPDATE hypothesis_messages
SET text = content
WHERE text IS NULL AND content IS NOT NULL;
