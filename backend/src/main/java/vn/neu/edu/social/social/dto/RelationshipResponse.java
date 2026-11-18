package vn.neu.edu.social.social.dto;

public record RelationshipResponse(
        RelationshipStatus status,
        boolean following,        // I follow them
        boolean followedBy,       // they follow me
        long friendCount,         // counts for the profile owner
        long followerCount,
        long followingCount,
        long mutualFriendCount) {}   // friends we have in common (0 on my own profile)
