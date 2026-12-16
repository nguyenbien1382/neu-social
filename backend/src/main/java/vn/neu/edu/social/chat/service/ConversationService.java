package vn.neu.edu.social.chat.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.auth.repository.AccountRepository;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.chat.dto.AddMembersRequest;
import vn.neu.edu.social.chat.dto.ChatAvatarRequest;
import vn.neu.edu.social.chat.dto.ChatMemberItem;
import vn.neu.edu.social.chat.dto.ConversationResponse;
import vn.neu.edu.social.chat.dto.CreateGroupChatRequest;
import vn.neu.edu.social.chat.dto.ReadReceipt;
import vn.neu.edu.social.chat.dto.RenameChatRequest;
import vn.neu.edu.social.chat.entity.Conversation;
import vn.neu.edu.social.chat.entity.ConversationMember;
import vn.neu.edu.social.chat.entity.ConversationRole;
import vn.neu.edu.social.chat.entity.ConversationType;
import vn.neu.edu.social.chat.repository.ConversationMemberRepository;
import vn.neu.edu.social.chat.repository.ConversationRepository;
import vn.neu.edu.social.chat.repository.MessageRepository;
import vn.neu.edu.social.common.AppException;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.file.service.FileStorageService;
import vn.neu.edu.social.common.realtime.RealtimeEvent;
import vn.neu.edu.social.common.realtime.RealtimePublisher;
import vn.neu.edu.social.notification.service.NotificationService;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.repository.FriendshipRepository;
import vn.neu.edu.social.social.service.BlockService;
import vn.neu.edu.social.social.service.SocialGuard;
import vn.neu.edu.social.social.service.UserCardMapper;

import java.time.LocalDateTime;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ConversationService {

    private static final int MAX_MEMBERS = 50;

    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository memberRepository;
    private final MessageRepository messageRepository;
    private final ChatAccess chatAccess;
    private final ChatAssembler assembler;
    private final BlockService blockService;
    private final SocialGuard socialGuard;
    private final UserCardMapper userCards;
    private final RealtimePublisher publisher;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final FriendshipRepository friendshipRepository;
    private final AccountRepository accountRepository;

    // ---------- reading ----------

    /** requests = true lists the message requests waiting for me instead of my inbox. */
    @Transactional(readOnly = true)
    public PageResponse<ConversationResponse> list(AuthUser me, boolean requests, int page, int size) {
        Page<Conversation> mine = conversationRepository.findMine(
                me.id(), ConversationType.GROUP, requests, PageRequest.of(page, size));
        return PageResponse.of(mine, assembler.toResponses(mine.getContent(), me.id()));
    }

    @Transactional(readOnly = true)
    public long unreadCount(AuthUser me) {
        return messageRepository.countUnreadConversations(me.id(), ConversationType.GROUP);
    }

    @Transactional(readOnly = true)
    public long requestCount(AuthUser me) {
        return messageRepository.countRequests(me.id());
    }

    // ---------- message requests ----------

    @Transactional
    public ConversationResponse acceptRequest(AuthUser me, Long id) {
        ConversationMember mine = chatAccess.requireMember(id, me.id());
        chatAccess.requireNotBlockedInDirect(id, me.id());
        chatAccess.requireDirectPeerActive(id, me.id());
        if (mine.isRequestPending()) {
            mine.setRequestPending(false);
            notifyMembers(id);
        }
        return assembler.toResponse(load(id), me.id());
    }

    /** Declining a request deletes the conversation for both people (the sender may write again later). */
    @Transactional
    public void declineRequest(AuthUser me, Long id) {
        Conversation c = conversationRepository.findByIdForUpdate(id).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"));
        ConversationMember mine = chatAccess.requireMember(id, me.id());
        if (!mine.isRequestPending()) throw bad("Cuộc trò chuyện này không phải tin nhắn chờ");
        List<Long> everyone = memberRepository.findAccountIds(id);
        deleteConversation(c, everyone);
    }

    // ---------- read receipts and typing ----------

    /** How far each other member has read, for the "Đã xem" marks under the messages. */
    @Transactional(readOnly = true)
    public List<ReadReceipt> readReceipts(AuthUser me, Long id) {
        chatAccess.requireMember(id, me.id());
        if (chatAccess.isBlockedInDirect(id, me.id())) {
            return List.of();
        }
        List<ConversationMember> others = memberRepository.findByIdConversationIdOrderByJoinedAtAsc(id).stream()
                .filter(m -> !m.getId().getAccountId().equals(me.id())
                        && !m.isRequestPending()
                        && m.getLastReadAt() != null)
                .toList();
        Map<Long, UserCard> cards = userCards.load(others.stream().map(m -> m.getId().getAccountId()).toList());
        return others.stream()
                .filter(m -> cards.containsKey(m.getId().getAccountId()))
                .map(m -> new ReadReceipt(cards.get(m.getId().getAccountId()), m.getLastReadAt()))
                .toList();
    }

    /** "An đang nhập...": pushed to the other members, nothing is stored. The client sends it every few seconds. */
    @Transactional(readOnly = true)
    public void typing(AuthUser me, Long id) {
        ConversationMember mine = chatAccess.requireMember(id, me.id());
        chatAccess.requireRequestAccepted(mine);
        chatAccess.requireNotBlockedInDirect(id, me.id());
        chatAccess.requireDirectPeerActive(id, me.id());
        String name = userCards.load(List.of(me.id())).getOrDefault(me.id(), new UserCard(me.id(), "Ai đó", null)).fullName();
        List<Long> others = memberRepository.findAccountIds(id).stream().filter(a -> !a.equals(me.id())).toList();
        publisher.publish(others, RealtimeEvent.typing(id, me.id(), name));
    }

    @Transactional(readOnly = true)
    public ConversationResponse get(AuthUser me, Long id) {
        chatAccess.requireMember(id, me.id());
        return assembler.toResponse(load(id), me.id());
    }

    @Transactional(readOnly = true)
    public List<ChatMemberItem> members(AuthUser me, Long id) {
        chatAccess.requireMember(id, me.id());
        List<ConversationMember> list = memberRepository.findByIdConversationIdOrderByJoinedAtAsc(id);
        Map<Long, UserCard> cards = userCards.load(
                list.stream().map(m -> m.getId().getAccountId()).collect(Collectors.toSet()));
        return list.stream()
                .map(m -> {
                    Long accountId = m.getId().getAccountId();
                    UserCard card = cards.getOrDefault(accountId, new UserCard(accountId, "Người dùng", null));
                    return new ChatMemberItem(card, m.getRole().name());
                })
                .toList();
    }

    // ---------- UC05: open a direct chat ----------

    @Transactional
    public ConversationResponse openDirect(AuthUser me, Long otherId) {
        socialGuard.requireActive(me.id());
        socialGuard.requireReachable(me.id(), otherId);

        String key = Math.min(me.id(), otherId) + "_" + Math.max(me.id(), otherId);
        conversationRepository.lockDirectKey(key);
        boolean friends = socialGuard.areFriends(me.id(), otherId);
        Conversation c = conversationRepository.findByDirectKey(key).orElseGet(() -> {
            Conversation n = new Conversation();
            n.setType(ConversationType.DIRECT);
            n.setDirectKey(key);
            conversationRepository.save(n);
            memberRepository.save(new ConversationMember(n.getId(), me.id(), ConversationRole.MEMBER));
            // requestPending is set on the actual recipient only when the first message is sent
            memberRepository.save(new ConversationMember(n.getId(), otherId, ConversationRole.MEMBER));
            return n;
        });
        if (friends) memberRepository.clearRequests(key);
        return assembler.toResponse(c, me.id());
    }

    // ---------- group chats ----------

    @Transactional
    public ConversationResponse createGroup(AuthUser me, CreateGroupChatRequest req) {
        socialGuard.requireActive(me.id());
        Set<Long> others = new LinkedHashSet<>(req.memberIds());
        others.remove(me.id());
        if (others.size() < 2) throw bad("Nhóm chat cần ít nhất 3 thành viên");
        if (others.size() + 1 > MAX_MEMBERS) throw bad("Nhóm chat tối đa " + MAX_MEMBERS + " thành viên");
        requireFriends(me.id(), others);

        Conversation c = new Conversation();
        c.setType(ConversationType.GROUP);
        c.setName(req.name().trim());
        conversationRepository.save(c);
        memberRepository.save(new ConversationMember(c.getId(), me.id(), ConversationRole.ADMIN));
        others.forEach(id ->
                memberRepository.save(new ConversationMember(c.getId(), id, ConversationRole.MEMBER)));

        publisher.publish(others, RealtimeEvent.conversation(c.getId()));
        return assembler.toResponse(c, me.id());
    }

    @Transactional
    public ConversationResponse rename(AuthUser me, Long id, RenameChatRequest req) {
        chatAccess.requireAdmin(id, me.id());
        Conversation c = requireGroup(id);
        c.setName(req.name().trim());
        notifyMembers(id);
        return assembler.toResponse(c, me.id());
    }

    @Transactional
    public ConversationResponse changeAvatar(AuthUser me, Long id, ChatAvatarRequest req) {
        chatAccess.requireAdmin(id, me.id());
        Conversation c = requireGroup(id);
        String oldAvatar = c.getAvatarUrl();
        String nextAvatar = req.avatarFileId() == null ? null
                : fileStorageService.publishAvatar(req.avatarFileId(), me.id());
        c.setAvatarUrl(nextAvatar);
        if (oldAvatar != null && !oldAvatar.equals(nextAvatar)) {
            fileStorageService.unpublishAvatar(oldAvatar);
        }
        notifyMembers(id);
        return assembler.toResponse(c, me.id());
    }

    @Transactional
    public void addMembers(AuthUser me, Long id, AddMembersRequest req) {
        Conversation c = conversationRepository.findByIdForUpdate(id).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"));
        chatAccess.requireAdmin(id, me.id());
        if (c.getType() != ConversationType.GROUP) throw bad("Thao tác chỉ áp dụng cho nhóm chat");

        Set<Long> current = new HashSet<>(memberRepository.findAccountIds(id));
        Set<Long> added = new LinkedHashSet<>(req.memberIds());
        added.removeAll(current);
        if (added.isEmpty()) return;
        if (current.size() + added.size() > MAX_MEMBERS) {
            throw bad("Nhóm chat tối đa " + MAX_MEMBERS + " thành viên");
        }
        requireFriends(me.id(), added);
        added.forEach(a -> memberRepository.save(new ConversationMember(id, a, ConversationRole.MEMBER)));
        notifyMembers(id);
    }

    @Transactional
    public void removeMember(AuthUser me, Long id, Long accountId) {
        Conversation c = conversationRepository.findByIdForUpdate(id).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"));
        chatAccess.requireAdmin(id, me.id());
        if (c.getType() != ConversationType.GROUP) throw bad("Thao tác chỉ áp dụng cho nhóm chat");
        if (accountId.equals(me.id())) throw bad("Hãy dùng chức năng rời nhóm");
        ConversationMember target = chatAccess.requireMember(id, accountId);

        List<Long> everyone = memberRepository.findAccountIds(id);   // includes the removed member
        memberRepository.delete(target);
        publisher.publish(everyone, RealtimeEvent.conversation(id));
    }

    @Transactional
    public void deleteGroup(AuthUser me, Long id) {
        Conversation c = conversationRepository.findByIdForUpdate(id).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"));
        chatAccess.requireAdmin(id, me.id());
        if (c.getType() != ConversationType.GROUP) throw bad("Thao tác chỉ áp dụng cho nhóm chat");
        List<Long> everyone = memberRepository.findAccountIds(id);
        deleteConversation(c, everyone);
    }

    @Transactional
    public void leave(AuthUser me, Long id) {
        Conversation c = conversationRepository.findByIdForUpdate(id).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"));
        ConversationMember mine = chatAccess.requireMember(id, me.id());
        if (c.getType() != ConversationType.GROUP) throw bad("Thao tác chỉ áp dụng cho nhóm chat");
        memberRepository.delete(mine);
        memberRepository.flush();

        List<ConversationMember> rest = memberRepository.findByIdConversationIdOrderByJoinedAtAsc(id);
        if (rest.isEmpty()) {
            deleteConversation(c, List.of(me.id()));
            return;
        }
        if (rest.stream().noneMatch(m -> m.getRole() == ConversationRole.ADMIN)) {
            Set<Long> active = new HashSet<>(accountRepository.findIdsByIdInAndStatus(
                    rest.stream().map(m -> m.getId().getAccountId()).toList(), AccountStatus.ACTIVE));
            ConversationMember nextAdmin = rest.stream()
                    .filter(m -> active.contains(m.getId().getAccountId()))
                    .findFirst()
                    .orElse(rest.get(0));
            nextAdmin.setRole(ConversationRole.ADMIN);
        }
        List<Long> toNotify = new java.util.ArrayList<>(memberRepository.findAccountIds(id));
        toNotify.add(me.id());
        publisher.publish(toNotify, RealtimeEvent.conversation(id));
    }

    // ---------- per-member settings ----------

    @Transactional
    public void mute(AuthUser me, Long id, boolean muted) {
        chatAccess.requireMember(id, me.id()).setMuted(muted);
        publisher.publish(List.of(me.id()), RealtimeEvent.conversation(id));
    }

    /** Clears a DIRECT conversation for me only: hides the chat and all current messages on my side. */
    @Transactional
    public void clearDirect(AuthUser me, Long id) {
        Conversation c = load(id);
        ConversationMember mine = chatAccess.requireMember(id, me.id());
        if (c.getType() != ConversationType.DIRECT) {
            throw bad("Thao tác chỉ áp dụng cho cuộc trò chuyện 1-1");
        }
        LocalDateTime now = LocalDateTime.now();
        mine.setClearedAt(now);
        messageRepository.findFirstByConversationIdOrderByIdDesc(id).ifPresent(last -> {
            mine.setClearedMessageId(last.getId());
            if (mine.getLastReadMessageId() == null || last.getId() > mine.getLastReadMessageId()) {
                mine.setLastReadMessageId(last.getId());
                mine.setLastReadAt(last.getCreatedAt());
            }
        });
        publisher.publish(List.of(me.id()), RealtimeEvent.conversation(id));
    }

    /** Blocks direct messages only with the peer of a DIRECT conversation (profile/posts stay unaffected). */
    @Transactional
    public void blockDirectMessages(AuthUser me, Long id) {
        Long otherId = requireDirectPeerId(me.id(), id);
        blockService.blockMessages(me.id(), otherId);
        notifyMembers(id);
    }

    /** Unblocks direct messages with the peer of a DIRECT conversation. */
    @Transactional
    public void unblockDirectMessages(AuthUser me, Long id) {
        Long otherId = requireDirectPeerId(me.id(), id);
        blockService.unblockMessages(me.id(), otherId);
        notifyMembers(id);
    }

    @Transactional
    public void markRead(AuthUser me, Long id) {
        ConversationMember mine = chatAccess.requireMember(id, me.id());
        messageRepository.findFirstByConversationIdOrderByIdDesc(id)
                .filter(last -> chatAccess.canSee(mine, last))
                .ifPresent(last -> {
                    boolean advanced = mine.getLastReadMessageId() == null
                            ? (mine.getLastReadAt() == null || last.getCreatedAt().isAfter(mine.getLastReadAt()))
                            : last.getId() > mine.getLastReadMessageId();
                    if (advanced) {
                        mine.setLastReadAt(last.getCreatedAt());                 // decision 6
                        mine.setLastReadMessageId(last.getId());
                        publisher.publish(List.of(me.id()), RealtimeEvent.conversation(id));  // other tabs
                        // The others' "Đã xem" marks move (suppressed for unaccepted message requests and blocked direct chats)
                        if (!mine.isRequestPending() && !chatAccess.isBlockedInDirect(id, me.id())) {
                            publisher.publish(memberRepository.findAccountIds(id).stream()
                                    .filter(a -> !a.equals(me.id())).toList(), RealtimeEvent.read(id));
                        }
                    }
                });
    }

    // ---------- helpers ----------

    private Conversation load(Long id) {
        return conversationRepository.findById(id).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"));
    }

    private Conversation requireGroup(Long id) {
        Conversation c = load(id);
        if (c.getType() != ConversationType.GROUP) throw bad("Thao tác chỉ áp dụng cho nhóm chat");
        return c;
    }

    private Long requireDirectPeerId(Long me, Long id) {
        Conversation c = load(id);
        chatAccess.requireMember(id, me);
        if (c.getType() != ConversationType.DIRECT) {
            throw bad("Thao tác chỉ áp dụng cho cuộc trò chuyện 1-1");
        }
        return memberRepository.findAccountIds(id).stream()
                .filter(accountId -> !accountId.equals(me))
                .findFirst()
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
    }

    private Conversation requireGroupForUpdate(Long id) {
        Conversation c = conversationRepository.findByIdForUpdate(id).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "Không tìm thấy cuộc trò chuyện"));
        if (c.getType() != ConversationType.GROUP) throw bad("Thao tác chỉ áp dụng cho nhóm chat");
        return c;
    }

    private void requireFriends(Long me, Collection<Long> ids) {
        if (ids.isEmpty()) return;
        Set<Long> valid = new HashSet<>(friendshipRepository.findActiveFriendIdsIn(me, ids));
        if (!valid.containsAll(ids)) {
            throw bad("Chỉ có thể thêm bạn bè vào nhóm chat");
        }
    }

    private void deleteConversation(Conversation c, Collection<Long> recipients) {
        Long id = c.getId();
        String oldAvatar = c.getAvatarUrl();
        c.setAvatarUrl(null);
        notificationService.forgetTargets("CONVERSATION", List.of(id));
        conversationRepository.delete(c);          // members and messages go with it (ON DELETE CASCADE)
        if (oldAvatar != null) {
            fileStorageService.unpublishAvatar(oldAvatar);
        }
        publisher.publish(recipients, RealtimeEvent.conversation(id));
    }

    private void notifyMembers(Long id) {
        publisher.publish(memberRepository.findAccountIds(id), RealtimeEvent.conversation(id));
    }

    private AppException bad(String message) {
        return new AppException(HttpStatus.BAD_REQUEST, message);
    }
}
