-- 1. Notification text no longer starts with the actor's name: the client puts the actor's current
--    name in front of it (NotificationService). Strip the name that older rows have baked in.
--    a) The usual case: the text starts with the actor's current name.
UPDATE notifications n
SET content = substr(n.content, length(p.full_name) + 2)
FROM profiles p
WHERE n.actor_id = p.account_id
  AND left(n.content, length(p.full_name) + 1) = p.full_name || ' ';

--    b) The actor was renamed since: cut everything before the action. Every action written with
--       an actor starts with "đã ..." or "muốn tham gia ...".
UPDATE notifications
SET content = regexp_replace(content, '^.*? (đã|muốn) ', '\1 ')
WHERE actor_id IS NOT NULL
  AND content !~ '^(đã|muốn) '
  AND content ~ ' (đã|muốn) ';

-- 2. Replies used to be stored as COMMENT; they have their own type now.
UPDATE notifications
SET type = 'REPLY'
WHERE type = 'COMMENT'
  AND content LIKE '%đã trả lời bình luận của bạn%';

-- 3. Blocking now deletes pending friend requests in either direction. Clean up requests left
--    from before, and their notifications.
DELETE FROM notifications n
USING friendships f
WHERE n.type = 'FRIEND_REQUEST'
  AND n.recipient_id = f.receiver_id AND n.actor_id = f.sender_id
  AND f.status = 'PENDING'
  AND EXISTS (SELECT 1 FROM blocks b
              WHERE (b.blocker_id = f.sender_id AND b.blocked_id = f.receiver_id)
                 OR (b.blocker_id = f.receiver_id AND b.blocked_id = f.sender_id));

DELETE FROM friendships f
WHERE f.status = 'PENDING'
  AND EXISTS (SELECT 1 FROM blocks b
              WHERE (b.blocker_id = f.sender_id AND b.blocked_id = f.receiver_id)
                 OR (b.blocker_id = f.receiver_id AND b.blocked_id = f.sender_id));

-- 4. Comment subtrees hidden by an admin: replies below a hidden comment used to stay VISIBLE
--    (still counted, never reachable). Hide them like ModerationService now does.
--    Two passes cover the two levels below any comment (depth is capped at 3).
UPDATE comments c SET status = 'HIDDEN'
FROM comments parent
WHERE c.parent_id = parent.id AND parent.status = 'HIDDEN' AND c.status = 'VISIBLE';

UPDATE comments c SET status = 'HIDDEN'
FROM comments parent
WHERE c.parent_id = parent.id AND parent.status = 'HIDDEN' AND c.status = 'VISIBLE';
