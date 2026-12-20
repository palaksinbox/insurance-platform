-- Removes the synthetic demo rows (POL-1xxxxxxxx / CLM-1xxxxxxxx) and anything attached to those policies.
-- Data created through the app on its own policies is kept.

DELETE FROM claim
 WHERE claim_number ~ '^CLM-1[0-9]{8}$'
    OR policy_id IN (SELECT id FROM policy WHERE policy_number ~ '^POL-1[0-9]{8}$');
DELETE FROM invoice
 WHERE policy_id IN (SELECT id FROM policy WHERE policy_number ~ '^POL-1[0-9]{8}$');
DELETE FROM policy
 WHERE policy_number ~ '^POL-1[0-9]{8}$';
