package vn.neu.edu.social.search.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.neu.edu.social.auth.security.AuthUser;
import vn.neu.edu.social.common.ApiResponse;
import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.post.dto.PostResponse;
import vn.neu.edu.social.search.dto.DocumentSearchItem;
import vn.neu.edu.social.search.dto.HistoryItem;
import vn.neu.edu.social.search.dto.SaveKeywordRequest;
import vn.neu.edu.social.search.dto.SearchOverview;
import vn.neu.edu.social.search.dto.SuggestResponse;
import vn.neu.edu.social.search.dto.UserSearchItem;
import vn.neu.edu.social.search.service.SearchHistoryService;
import vn.neu.edu.social.search.service.SearchService;

import java.util.List;

@RestController
@RequestMapping("/api/search")
@RequiredArgsConstructor
public class SearchController {

    private final SearchService searchService;
    private final SearchHistoryService historyService;

    @GetMapping("/suggest")
    public ApiResponse<SuggestResponse> suggest(@AuthenticationPrincipal AuthUser me, @RequestParam String q) {
        return ApiResponse.ok(searchService.suggest(me, q));
    }

    @GetMapping("/all")
    public ApiResponse<SearchOverview> all(@AuthenticationPrincipal AuthUser me, @RequestParam String q) {
        return ApiResponse.ok(searchService.overview(me, q));
    }

    @GetMapping("/users")
    public ApiResponse<PageResponse<UserSearchItem>> users(@AuthenticationPrincipal AuthUser me,
                                                           @RequestParam String q,
                                                           @RequestParam(required = false) Long majorId,
                                                           @RequestParam(required = false) Integer cohort,
                                                           @RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(searchService.users(me, q, majorId, cohort, page(page), cap(size)));
    }

    @GetMapping("/posts")
    public ApiResponse<PageResponse<PostResponse>> posts(@AuthenticationPrincipal AuthUser me,
                                                         @RequestParam String q,
                                                         @RequestParam(required = false) Long courseId,
                                                         @RequestParam(required = false) Long tagId,
                                                         @RequestParam(required = false) Integer days,
                                                         @RequestParam(defaultValue = "0") int page,
                                                         @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(searchService.posts(me, q, courseId, tagId, days, page(page), cap(size)));
    }

    @GetMapping("/documents")
    public ApiResponse<PageResponse<DocumentSearchItem>> documents(@AuthenticationPrincipal AuthUser me,
                                                                   @RequestParam String q,
                                                                   @RequestParam(required = false) Long courseId,
                                                                   @RequestParam(required = false) Integer days,
                                                                   @RequestParam(defaultValue = "0") int page,
                                                                   @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(searchService.documents(me, q, courseId, days, page(page), cap(size)));
    }

    @GetMapping("/groups")
    public ApiResponse<PageResponse<GroupResponse>> groups(@AuthenticationPrincipal AuthUser me,
                                                           @RequestParam String q,
                                                           @RequestParam(required = false) Long courseId,
                                                           @RequestParam(required = false) Long majorId,
                                                           @RequestParam(required = false) Integer cohort,
                                                           @RequestParam(defaultValue = "0") int page,
                                                           @RequestParam(defaultValue = "12") int size) {
        return ApiResponse.ok(searchService.groups(me, q, courseId, majorId, cohort, page(page), cap(size)));
    }

    // ---------- history ----------

    @GetMapping("/history")
    public ApiResponse<List<HistoryItem>> history(@AuthenticationPrincipal AuthUser me) {
        return ApiResponse.ok(historyService.recent(me.id()));
    }

    @PostMapping("/history")
    public ApiResponse<Void> save(@AuthenticationPrincipal AuthUser me,
                                  @Valid @RequestBody SaveKeywordRequest req) {
        historyService.save(me.id(), req.keyword());
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/history/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser me, @PathVariable Long id) {
        historyService.delete(me.id(), id);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/history")
    public ApiResponse<Void> clear(@AuthenticationPrincipal AuthUser me) {
        historyService.clear(me.id());
        return ApiResponse.ok(null);
    }

    private int cap(int size) {
        return Math.min(Math.max(size, 1), 30);
    }

    private int page(int page) {
        return Math.min(Math.max(page, 0), 100);
    }
}
