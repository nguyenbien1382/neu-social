package vn.neu.edu.social.social.dto;

public record RelationshipResponse(
        RelationshipStatus status,
        boolean following,        // I follow them
        boolean followedBy,       // they follow me
        long friendCount,         // counts for the profile owner
        long followerCount,
        long followingCount) {}
