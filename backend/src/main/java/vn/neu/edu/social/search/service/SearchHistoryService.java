package vn.neu.edu.social.search.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.neu.edu.social.search.dto.HistoryItem;
import vn.neu.edu.social.search.dto.SearchTerm;
import vn.neu.edu.social.search.entity.SearchHistory;
import vn.neu.edu.social.search.repository.SearchHistoryRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SearchHistoryService {

    private static final int KEEP = 20;

    private final SearchHistoryRepository historyRepository;

    @Transactional(readOnly = true)
    public List<HistoryItem> recent(Long me) {
        return historyRepository.findByAccountIdOrderByIdDesc(me, PageRequest.of(0, 10)).stream()
                .map(h -> new HistoryItem(h.getId(), h.getKeyword()))
                .toList();
    }

    /** UC07: "hệ thống lưu từ khóa vào lịch sử tìm kiếm". The same keyword moves to the top. */
    @Transactional
    public void save(Long me, String raw) {
        String keyword = raw.trim().replaceAll("\\s+", " ");
        if (keyword.length() < SearchTerm.MIN_LENGTH) return;
        historyRepository.deleteKeyword(me, keyword);
        historyRepository.saveAndFlush(new SearchHistory(me, keyword));
        historyRepository.trim(me, KEEP);
    }

    @Transactional
    public void delete(Long me, Long id) {
        historyRepository.deleteByIdAndAccountId(id, me);     // someone else's id deletes nothing
    }

    @Transactional
    public void clear(Long me) {
        historyRepository.deleteByAccountId(me);
    }
}
