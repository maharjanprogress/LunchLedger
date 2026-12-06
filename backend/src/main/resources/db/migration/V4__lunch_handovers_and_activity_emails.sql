-- ---------------------------------------------------------------------------
-- Handovers made while recording a lunch: part of one person's share on that lunch is taken over by
-- others (e.g. Kapil's Rs 200 dish, Babita takes Rs 90). Such a handover belongs to the lunch: it is
-- dated the lunch date, its credit pays off the giver's share of that lunch (not their oldest charge),
-- and it is edited and deleted together with the lunch. One per giver per lunch.
-- ---------------------------------------------------------------------------
ALTER TABLE handovers ADD COLUMN lunch_id BIGINT REFERENCES lunches (id) ON DELETE CASCADE;

CREATE UNIQUE INDEX ux_handovers_lunch_giver ON handovers (lunch_id, from_colleague_id) WHERE lunch_id IS NOT NULL;

-- Emails to a linked user when a friend records a lunch, payment or handover for them. On by default.
ALTER TABLE users ADD COLUMN activity_emails BOOLEAN NOT NULL DEFAULT TRUE;
