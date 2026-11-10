package vn.neu.edu.social.chat.dto;

/** One emoji under a message: how many people chose it, and whether the viewer is one of them. */
public record ReactionItem(String emoji, long count, boolean mine) {}
