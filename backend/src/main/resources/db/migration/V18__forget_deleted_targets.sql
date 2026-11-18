-- Deleting a post or a group now calls NotificationService.forgetTargets: likes, comments, requests...
-- about it are deleted, and warnings / report results lose their link (so clicking them opens nothing
-- instead of a "not found" page). Do the same for posts and groups deleted before that.
-- A post counts as gone when it is DELETED or sits in a DELETED group.

DELETE FROM notifications n
WHERE n.target_type = 'POST'
  AND n.type NOT IN ('WARNING', 'REPORT_RESULT')
  AND EXISTS (SELECT 1 FROM posts p LEFT JOIN study_groups g ON g.id = p.group_id
              WHERE p.id = n.target_id AND (p.status = 'DELETED' OR g.status = 'DELETED'));

UPDATE notifications n
SET target_type = NULL, target_id = NULL
WHERE n.target_type = 'POST'
  AND n.type IN ('WARNING', 'REPORT_RESULT')
  AND EXISTS (SELECT 1 FROM posts p LEFT JOIN study_groups g ON g.id = p.group_id
              WHERE p.id = n.target_id AND (p.status = 'DELETED' OR g.status = 'DELETED'));

DELETE FROM notifications n
WHERE n.target_type = 'GROUP'
  AND n.type NOT IN ('WARNING', 'REPORT_RESULT')
  AND EXISTS (SELECT 1 FROM study_groups g WHERE g.id = n.target_id AND g.status = 'DELETED');

UPDATE notifications n
SET target_type = NULL, target_id = NULL
WHERE n.target_type = 'GROUP'
  AND n.type IN ('WARNING', 'REPORT_RESULT')
  AND EXISTS (SELECT 1 FROM study_groups g WHERE g.id = n.target_id AND g.status = 'DELETED');
