package vn.neu.edu.social.social.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;
import vn.neu.edu.social.auth.entity.AccountStatus;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.profile.entity.Profile;
import vn.neu.edu.social.profile.repository.ProfileRepository;
import vn.neu.edu.social.social.dto.UserCard;
import vn.neu.edu.social.social.dto.UserListItem;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class UserCardMapper {

    private final ProfileRepository profileRepository;

    public Map<Long, UserCard> load(Collection<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return profileRepository.findByIdsAndStatus(ids, AccountStatus.ACTIVE).stream()
                .collect(Collectors.toMap(Profile::getAccountId,
                        p -> new UserCard(p.getAccountId(), p.getFullName(), p.getAvatarUrl())));
    }

    public <T> PageResponse<UserListItem> toPage(Page<T> page,
                                                 Function<T, Long> userId,
                                                 Function<T, LocalDateTime> since) {
        Map<Long, UserCard> cards = load(page.stream().map(userId).toList());
        List<UserListItem> items = page.stream()
                .filter(row -> cards.containsKey(userId.apply(row)))
                .map(row -> new UserListItem(cards.get(userId.apply(row)), since.apply(row)))
                .toList();
        return PageResponse.of(page, items);
    }
}