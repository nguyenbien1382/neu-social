package vn.neu.edu.social.post.dto;

import java.time.LocalDateTime;
import java.util.List;

/** totalVoters = different people who voted (in a multiple-choice poll one person may pick several). */
public record PollResponse(Long id, boolean multipleChoice, LocalDateTime closesAt, boolean closed,
                           long totalVoters, boolean votedByMe, List<Option> options) {

    public record Option(Long id, String text, long votes, boolean votedByMe) {}
}
