package vn.neu.edu.social.group.dto;

/** What a post card needs to say "in group X". */
public record GroupRef(Long id, String name, String privacy, String avatarUrl) {}
