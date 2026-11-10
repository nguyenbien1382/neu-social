package vn.neu.edu.social.search.dto;

import vn.neu.edu.social.common.PageResponse;
import vn.neu.edu.social.group.dto.GroupResponse;
import vn.neu.edu.social.post.dto.PostResponse;

public record SearchOverview(PageResponse<UserSearchItem> users,
                             PageResponse<PostResponse> posts,
                             PageResponse<DocumentSearchItem> documents,
                             PageResponse<GroupResponse> groups) {}
