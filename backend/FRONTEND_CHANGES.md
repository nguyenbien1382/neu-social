# Backend changes for the frontend

Everything the backend gained, written for building the frontend. All paths start with `/api`, and
responses use the usual `{ success, message, data }` wrapper.

**Jackson 3 (Spring Boot 4) rejects a missing primitive `boolean`**, so always send `anonymous` and
`multipleChoice` in request bodies.

---

## 1. Account

| Method & path | Body | Returns |
|---|---|---|
| `PUT /users/me/password` | `{ currentPassword, newPassword }` (new one is 8–72 chars) | – |
| `POST /users/me/delete` | `{ password }` | – (409 listing group names if the user owns groups that still have members) |

After a successful delete, clear the tokens and go to `/login`.

**Login error messages** now include:
- `"Tài khoản bị tạm khóa đến HH:mm dd/MM/yyyy"` for a temporary suspension (403).
- A deleted account fails like a wrong password (401).

**Register:**
- Only `@st.neu.edu.vn` and `@neu.edu.vn` emails are accepted. Set `REGISTRATION_EMAIL_DOMAINS` to empty to allow any email.
- `@st.neu.edu.vn` addresses need a `studentCode` equal to the part before the @ (8 digits).
- Any student code must be 8 digits.
- Show a hint on the register form. Errors come back as 400 with a Vietnamese message.

## 2. Courses

| Method & path | Notes |
|---|---|
| `GET /courses?q=&facultyId=&followed=true&page=&size=` | Page of `CourseResponse` |
| `GET /courses/followed` | `CourseResponse[]` |
| `GET /courses/{id}` | `CourseResponse` |
| `PUT /courses/{id}/follow`, `DELETE /courses/{id}/follow` | Return the updated `CourseResponse` |
| `GET /courses/{id}/posts?before=&size=` | Cursor page of `PostResponse` |
| `GET /courses/{id}/documents?q=&page=&size=` | Page of `DocumentSearchItem`, same shape as document search |

`CourseResponse` = `{ id, code, name, credits, faculty: {id, code, name}, followerCount, postCount, groupCount, followedByMe }`

- A course's groups: the existing `GET /groups?courseId=`.
- A course's questions: `GET /posts/questions?courseId=` (section 3).
- The main feed now also shows public posts about courses the user follows, including posts in public groups.

## 3. Posts

**`PostResponse` new fields:**
- `acceptedCommentId`: QUESTION posts only; null when there's no accepted answer or that comment is no longer visible.
- `pinned`: the post is pinned in its group.
- `canPin`: the viewer is the group's owner or a moderator.
- `poll`: null, or `{ id, multipleChoice, closesAt, closed, totalVoters, votedByMe, options: [{ id, text, votes, votedByMe }] }`.
- `canDelete` is now also true for group moderators, not only the owner.

**`PostRequest` gets an optional `poll`:**
- Shape: `{ options: string[2..10], multipleChoice: boolean, closesAt: ISO datetime | null }`.
- Only used when creating a post; ignored when editing.
- A post with a poll must have text content.
- `closesAt` must be between 5 minutes and 365 days from now.

**New endpoints:**

| Method & path | Notes |
|---|---|
| `GET /posts/questions?status=ALL\|UNANSWERED\|UNSOLVED\|SOLVED&courseId=&before=` | Cursor page |
| `PUT /posts/{id}/accepted-answer` | Body `{ commentId }`. Question author only, can't pick own comment. Returns `PostResponse` |
| `DELETE /posts/{id}/accepted-answer` | Returns `PostResponse` |
| `PUT /posts/{id}/poll/votes` | Body `{ optionIds: [] }`. Replaces the user's vote; `[]` takes it back. Returns `PostResponse` |
| `PUT /posts/{id}/pin`, `DELETE /posts/{id}/pin` | Group moderators; at most 3 pinned per group. Return `PostResponse` |
| `GET /hashtags/{tag}/posts?before=` | URL-encode the tag; with or without `#`, any case |
| `GET /hashtags/trending` | `[{ tag, count }]`, last 7 days, public posts only |

**Text format (posts, comments, share messages):**
- **Mentions:** store `@[Full Name](userId)` in the content. The backend notifies people mentioned for the
  first time, if they're allowed to see the post. Render the markup as a link. Suggestion: show plain
  `@Name` in the text box and convert to markup on submit.
- **Hashtags:** `#word` (letters including Vietnamese, digits, `_`; numbers-only tags are ignored). The
  backend indexes them; render them as links to `/hashtags/:tag`.

## 4. Comments

**`CommentResponse` new fields:** `likeCount`, `likedByMe`, `accepted` (the chosen answer), `canAccept`
(viewer asked the question and didn't write this comment).

| Method & path | Returns |
|---|---|
| `PUT /comments/{id}/like`, `DELETE /comments/{id}/like` | `{ liked, likeCount }` |

Group moderators can now delete comments in their group (`canDelete` reflects this).

## 5. Files

- `GET /files/{id}/download?inline=true` sends PDFs with `inline` disposition, for a preview. Fetch it as a
  blob with the auth header, wrap it in `new Blob([...], { type: 'application/pdf' })`, and show the
  object URL in an `<iframe>`.
- Other file types are always sent as attachments.

## 6. People

| Method & path | Notes |
|---|---|
| `GET /users/{id}/friends?page=` | Page of `UserListItem`; 403 if the profile is restricted |
| `GET /users/{id}/followers?page=` | Same |
| `GET /users/{id}/following?page=` | Same |
| `GET /users/{id}/mutual-friends?page=` | Same |
| `GET /users/{id}/photos?page=&size=` | "Ảnh" tab. Returns a page of `{ image: { id, url, originalName, fileType, size }, postId, postedAt }`, newest post first. Only includes images from the user's profile posts that the viewer may see (not group posts or anonymous posts). Default size 24, max 60; 404 if the user is blocked or not active |
| `GET /users/suggestions?size=` | `[{ user, mutualFriends, reason }]`; `reason` is text such as "3 bạn chung", "Cùng lớp", "Cùng chuyên ngành", "Cùng khóa", "Thành viên mới" |

`RelationshipResponse` gains `mutualFriendCount`.

## 7. Notifications

**`NotificationResponse` new fields:**
- `actorCount`: when it's above 1, show "**{actor}** và {actorCount-1} người khác {content}".
- `postId`: filled for POST and COMMENT targets; use it to open the post.

**Grouping:** unread LIKE, COMMENT, SHARE and FOLLOW notifications on the same target merge into one row,
which moves to the top.

**New types:**
- `MENTION`: links to the post.
- `ANSWER_ACCEPTED`: links to the post.

**New `targetType` values:**
- `COMMENT` (a liked comment): open `postId`.
- `CONVERSATION` (warning about a hidden message): open `/messages/{targetId}`.

**Notification settings:**
- `GET /notifications/settings` returns `[{ type, enabled }]` for FRIEND_REQUEST, FRIEND_ACCEPTED, FOLLOW,
  LIKE, COMMENT, REPLY, SHARE, MENTION, ANSWER_ACCEPTED and GROUP.
- `PUT /notifications/settings` takes a list of changes `[{ type, enabled }]` and returns the full list.

## 8. Chat

**Message requests:**
- A direct chat opened by someone who isn't a friend lands in the recipient's "Tin nhắn chờ" (pending requests).
- `GET /conversations?requests=true&page=` lists them; the normal list (`requests=false`, the default) leaves them out.
- `GET /conversations/requests/count` returns a number. Requests don't count toward the unread badge.
- `POST /conversations/{id}/accept` returns `ConversationResponse`.
- `DELETE /conversations/{id}/request` declines by deleting the conversation for both people.
- Replying also accepts the request, and becoming friends clears it automatically.

**`ConversationResponse`** gains `requestPending` and `requestedByMe`.
- `requestPending` is true only for the person who received the request. When it's true, show an accept/decline banner in the chat window.
- `requestedByMe` is true only for the sender, while the other person hasn't accepted yet. Use it to show "Đang chờ người nhận chấp nhận"; there is no need to guess from who sent the messages.

**Read receipts:**
- `GET /conversations/{id}/reads` returns `[{ user, lastReadAt }]` for the other members.
- A message counts as seen by someone if its `createdAt` ≤ their `lastReadAt`.

**Typing:** `POST /conversations/{id}/typing`. Send it at most every ~3 s while the user types.

**Search:** `GET /conversations/{id}/messages/search?q=&before=` returns a cursor page of `MessageResponse`.
It needs at least 2 characters and matches text only, ignoring accents.

**Edit:** `PUT /messages/{id}` with `{ content }`. Sender only, TEXT messages only, not once recalled or
hidden. Returns `MessageResponse`.

**`MessageResponse` new fields:**
- `edited`: show "đã chỉnh sửa".
- `hiddenByAdmin`: content, file, post and reactions are empty; show "Tin nhắn đã bị quản trị viên ẩn".
- `replyTo.recalled` is now true for hidden messages too, so display `replyTo.text` (which already says
  "thu hồi" or "ẩn") instead of hardcoding "thu hồi".

**Realtime events** on `/user/queue/events` now carry `{ type, conversationId, accountId, name }`. Two new types:
- `TYPING`: show "{name} đang nhập..." for about 4 s. Don't refetch anything for this event (today every
  non-NOTIFICATION event invalidates `['conversations']`).
- `READ`: refetch that conversation's read receipts.

## 9. Groups

**Roles:**
- `MODERATOR` is a new role. `myRole` can be OWNER, MODERATOR or MEMBER.
- `GroupResponse` gains `canModerate` (owner or moderator) and `invitedBy` (a UserCard).
- `myStatus` can now be `INVITED`.
- `pendingCount` is filled for moderators too.

**What moderators can do:** approve and reject requests, remove members (only the owner can remove
moderators), ban, pin, manage deadlines, and delete posts and comments. Editing or deleting the group,
changing roles and transferring ownership stay owner-only.

| Method & path | Notes |
|---|---|
| `PUT /groups/{id}/members/{accountId}/role` | `{ role: "MODERATOR" \| "MEMBER" }`, owner only |
| `DELETE /groups/{id}/members/{accountId}?ban=true&reason=` | `ban` and `reason` are optional |
| `GET /groups/{id}/bans?page=` | Page of `UserListItem` |
| `POST /groups/{id}/bans/{accountId}?reason=` | Bans anyone, removing them if they're a member |
| `DELETE /groups/{id}/bans/{accountId}` | Unban |
| `GET /groups/{id}/invite-candidates` | `[{ user, status }]`, status = CAN_INVITE, MEMBER, PENDING, INVITED, BANNED or NOT_FRIEND |
| `POST /groups/{id}/invites` | `{ accountIds: [] }`, returns how many were invited |
| `POST /groups/{id}/invites/accept` | Returns `GroupResponse`; joins directly if a moderator invited, otherwise sends a request |
| `DELETE /groups/{id}/invites` | Decline |
| `GET /groups/invites?page=` | `[{ group: GroupResponse, invitedAt }]` |
| `GET /groups/suggested?size=` | `GroupResponse[]` |
| `GET /groups/{id}/pinned` | `PostResponse[]`, shown above the group's posts |
| `GET /groups/{id}/deadlines?past=false\|true` | `DeadlineResponse[]` |
| `POST /groups/{id}/deadlines` | `{ title, description?, dueAt }`, `dueAt` must be in the future; notifies every member |
| `DELETE /groups/{id}/deadlines/{deadlineId}` | |
| `GET /groups/deadlines/upcoming` | The user's deadlines across all their groups, next 30 days |

`DeadlineResponse` = `{ id, groupId, group (only in /upcoming), title, description, dueAt, createdBy, canDelete }`

**Behavior changes:**
- Removing a member and rejecting a request now notify the person.
- Transferring ownership makes the old owner a moderator. The confirm text "Bạn sẽ là thành viên thường"
  in GroupMembersTab is now wrong.
- Banned users get 403 when they try to join.

## 10. Admin

| Method & path | Notes |
|---|---|
| `POST /admin/accounts/{id}/suspend` | `{ note, days: 1..365 }`, unlocks automatically afterwards |
| `POST /admin/messages/{id}/hide`, `POST /admin/messages/{id}/unhide` | `{ note }` |
| `POST/PUT/DELETE /admin/catalog/{faculties\|majors\|courses\|tags}/{id?}` | Bodies below; reads stay on `GET /catalog/...` |

**Catalog bodies:**
- faculty: `{ code, name }`
- major: `{ code, name, facultyId }`
- course: `{ code, name, facultyId, credits }`
- tag: `{ name }`

Codes are stored upper-case. A delete returns 409 while the item is still in use.

**Admin data changes:**
- `AdminAccountItem` gains `lockedUntil` (suspended when status is LOCKED and this is set).
- Account status can be `DELETED`. The accounts list hides deleted accounts unless `status=DELETED` is passed.
- `HandleReportRequest` gains `suspendDays`. There's a new measure `SUSPEND_ACCOUNT`, which can't be
  combined with `LOCK_ACCOUNT`.
- `HIDE_CONTENT` now also works on MESSAGE targets.
- Violation statistics `byMeasure` has a new `SUSPEND_ACCOUNT` key.
- New log actions for the label maps: `SUSPEND_ACCOUNT`, `HIDE_MESSAGE`, `UNHIDE_MESSAGE`,
  `CREATE_CATALOG`, `UPDATE_CATALOG`, `DELETE_CATALOG`.
- New log target types: `MESSAGE`, `FACULTY`, `MAJOR`, `COURSE`, `TAG`.
- A reported message can now have state `HIDDEN`.
- Undo options in AdminLogsPage: `HIDE_MESSAGE` → `messages/unhide`, and `SUSPEND_ACCOUNT` → `accounts/unlock`.

---

## Backend files to review

- **Migrations:** `V19`–`V24` in `src/main/resources/db/migration`.
- **Config:** a new `app.registration.*` block in `application.yml`.
- **New package:** `course`.
- **Tests:** a new `RegistrationPolicyTest`, plus mock updates in `CommentServiceTest` and `FriendshipServiceTest`.
